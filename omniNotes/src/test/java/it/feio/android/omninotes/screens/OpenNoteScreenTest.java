/*
 * Copyright (C) 2013-2026 Federico Iosue (omninotes@iosue.it)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package it.feio.android.omninotes.screens;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.DetailFragment;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.ChecklistView;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Category;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.models.views.NoteSheetLayout;
import java.io.IOException;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.util.ReflectionHelpers;

public class OpenNoteScreenTest extends BaseScreenTest {

  /** Also outlasts the message shown when an empty note is discarded. */
  private static final long LONGER_THAN_ANY_ANIMATION = 6_000;

  private Bitmap listBefore;
  private View listScreen;

  @Test
  public void checklistOpensWithEveryItem() throws IOException {
    saveNote("Groceries", "[ ] Milk\n[x] Bread\n[ ] Čokolada", true);
    openApp();

    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    screenshot("checklist");

    ChecklistView checklist = activity.findViewById(R.id.checklist);
    assertTrue(checklist.isShown());
    assertEquals("[ ] Milk\n[x] Bread\n[ ] Čokolada", checklist.getText(true, true));
  }

  /** Like the original app: a sheet covers the screen from the card, then fades to the note. */
  @Test
  public void sheetGrowsFromTheTappedCardAndFades() throws IOException {
    openAppWithSmallNoteIn(new Category(1L, "Red", "", String.valueOf(Color.RED)));
    View card = listRow(0);
    float cardMiddle = card.getTop() + card.getHeight() / 2f;
    tapFirstNote();
    var note = noteScreen();
    RectF sheet = ReflectionHelpers.getField(note, "sheet");
    screenshot("opening-0");
    assertEquals("Starts at the card", cardMiddle, sheet.centerY(), 2);
    assertEquals(card.getWidth(), sheet.width(), 2);

    float top = sheet.top;
    for (int millis = 16; millis <= 128; millis += 16) {
      advance(16);
      screenshot("opening-" + millis);
      assertTrue("Must keep moving down", sheet.top >= top);
      top = sheet.top;
    }
    assertEquals("Covers everything", new RectF(0, 0, note.getWidth(), note.getHeight()), sheet);
    assertTrue("Has the category's colour", redness(note) > 240);

    advance(200);
    screenshot("opening-half-faded");
    assertTrue("Fading: " + redness(note), redness(note) > 100 && redness(note) < 240);
    advance(300);
    screenshot("opened");
    assertEquals("Only the note is left", 0, redness(note));
  }

  @Test
  public void goingBackLeavesTheSheetWhereItIs() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(30);
    var note = noteScreen();
    RectF sheet = ReflectionHelpers.getField(note, "sheet");
    pressBack();
    advance(16); // The next frame closes it
    screenshot("closing-early-0");
    var before = new RectF(sheet);
    assertTrue("Must not have reached its place yet", sheet.top < 0);

    for (int millis = 100; millis <= 300; millis += 100) {
      advance(100);
      screenshot("closing-early-" + millis);
      assertEquals(before, sheet);
    }
  }

  @Test
  public void closingFadesFromTheNoteToTheList() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    pressBack();
    for (int millis = 0; millis <= 400; millis += 80) {
      screenshot("closing-" + millis);
      advance(80);
    }
    assertListLooksAsBefore("closed");
  }

  private NoteSheetLayout noteScreen() {
    return (NoteSheetLayout) activity.findViewById(R.id.detail_root).getParent().getParent();
  }

  /** @return how much more red than blue there is near the bottom, where a note is empty */
  private static int redness(View note) {
    var picture = Bitmap.createBitmap(note.getWidth(), note.getHeight(), Bitmap.Config.ARGB_8888);
    note.draw(new Canvas(picture));
    int pixel = picture.getPixel(note.getWidth() / 2, note.getHeight() * 3 / 4);
    return Color.red(pixel) - Color.blue(pixel);
  }

  @Test
  public void newNoteWithReminderAppearsInTheList() throws IOException {
    assertNewNoteAppears(true);
  }

  @Test
  public void newNoteAppearsInTheList() throws IOException {
    assertNewNoteAppears(false);
  }

  private void assertNewNoteAppears(boolean reminder) throws IOException {
    openAppWithSmallNote();
    activity.findViewById(R.id.fab_expand_menu_button).performLongClick();
    waitUntil("the new note is created", () -> activity.findViewById(R.id.detail_root) != null);
    advance(LONGER_THAN_ANY_ANIMATION);
    ((android.widget.EditText) activity.findViewById(R.id.detail_title)).setText("New note");
    assertFalse("The list must be gone while the note is open", listScreen.isAttachedToWindow());
    if (reminder) {
      DetailFragment detail = (DetailFragment) activity.getSupportFragmentManager()
          .findFragmentByTag("fragment_detail");
      detail.onReminderPicked(System.currentTimeMillis() + 3_600_000);
    }

    pressBack();
    waitUntil("the note is closed", () -> activity.findViewById(R.id.detail_root) == null);
    advance(LONGER_THAN_ANY_ANIMATION);
    waitUntil("the list is loaded", this::isRowTextLoaded);
    advance(LONGER_THAN_ANY_ANIMATION);
    screenshot(reminder ? "new-note-with-reminder" : "new-note");

    assertEquals("Notes saved", 2, DbHelper.getInstance().getNotesActive().size());
    RecyclerView list = activity.findViewById(R.id.list);
    assertEquals("Notes in the list", 2, list.getAdapter().getItemCount());
    TextView newest = listRow(0).findViewById(R.id.note_title);
    assertEquals("Newest first", "New note", newest.getText().toString());
  }

  @Test
  public void backAfterNoteHasOpenedShowsList() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    assertFalse("The list must be gone", listScreen.isAttachedToWindow());

    pressBack();

    assertListLooksAsBefore("back-after-opening");
  }

  @Test
  public void backAtOnceShowsList() throws IOException {
    backWhileOpening(0);
  }

  @Test
  public void backEarlyInFadeShowsList() throws IOException {
    backWhileOpening(50);
  }

  @Test
  public void backLateInFadeShowsList() throws IOException {
    backWhileOpening(120);
  }

  @Test
  public void toolbarArrowWhileNoteIsOpeningShowsList() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(50);
    assertListIsStillThere();

    tapToolbarButton();

    assertListLooksAsBefore("arrow-while-opening");
  }

  @Test
  public void backWhileNewNoteIsOpeningShowsList() throws IOException {
    openAppWithSmallNote();
    activity.findViewById(R.id.fab_expand_menu_button).performLongClick();
    waitUntil("the new note is created", () -> activity.findViewById(R.id.detail_root) != null);
    advance(50);
    assertListIsStillThere();

    pressBack();

    assertListLooksAsBefore("back-while-new-note-opening");
  }

  /** As after a new installation: without notes. */
  @Test
  public void menuOpensAfterDiscardingTheFirstNoteAtOnce() {
    controller = Robolectric.buildActivity(MainActivity.class).setup();
    activity = controller.get();
    waitUntil("the empty list is shown",
        () -> activity.findViewById(R.id.empty_list) != null
            && activity.findViewById(R.id.empty_list).isShown());
    advance(LONGER_THAN_ANY_ANIMATION);
    listScreen = activity.findViewById(R.id.list_root);
    activity.findViewById(R.id.fab_expand_menu_button).performLongClick();
    waitUntil("the new note is created", () -> activity.findViewById(R.id.detail_root) != null);
    advance(50);
    assertListIsStillThere();

    tapToolbarButton();
    advance(LONGER_THAN_ANY_ANIMATION);

    assertNull("The note must be closed", activity.findViewById(R.id.detail_root));
    assertMenuOpens();
  }

  @Test
  public void noteOpensNormallyAfterGoingBackRepeatedly() throws IOException {
    openAppWithSmallNote();
    for (int i = 0; i < 5; i++) {
      tapFirstNote();
      advance(50);
      pressBack();
      waitUntil("the note is closed", () -> activity.findViewById(R.id.detail_root) == null);
      waitUntil("the list is loaded", this::isRowTextLoaded);
    }
    assertListLooksAsBefore("back-repeatedly");

    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);

    assertEquals("Some text",
        ((android.widget.EditText) activity.findViewById(R.id.detail_content)).getText()
            .toString());
  }

  private void backWhileOpening(long millisAfterOpening) throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(millisAfterOpening);
    assertListIsStillThere();

    pressBack();

    assertListLooksAsBefore("back-while-opening-" + millisAfterOpening);
  }

  private void openAppWithSmallNote() throws IOException {
    openAppWithSmallNoteIn(null);
  }

  private void openAppWithSmallNoteIn(Category category) throws IOException {
    var note = new Note();
    note.setTitle("Small note");
    note.setContent("Some text");
    if (category != null) {
      note.setCategory(DbHelper.getInstance().updateCategory(category));
    }
    save(note);
    openApp();
    advance(LONGER_THAN_ANY_ANIMATION);
    listBefore = screenshot("list");
    listScreen = activity.findViewById(R.id.list_root);
  }

  /** Without this, a test could pass because the animation it is about had already finished. */
  private void assertListIsStillThere() {
    assertTrue("The list must still be on screen", listScreen.isAttachedToWindow());
  }

  private void assertListLooksAsBefore(String screenshotName) throws IOException {
    advance(LONGER_THAN_ANY_ANIMATION);
    waitUntil("the list is loaded", this::isRowTextLoaded);
    advance(LONGER_THAN_ANY_ANIMATION);
    Bitmap listAfter = screenshot(screenshotName);

    assertNull("The note must be closed", activity.findViewById(R.id.detail_root));
    assertTrue("The list must look as it did before, see " + screenshotName + ".png",
        listAfter.sameAs(listBefore));
    assertMenuOpens();
  }

  /** The button at the top left has to lead to the menu again, and no longer to the note. */
  private void assertMenuOpens() {
    DrawerLayout drawer = activity.findViewById(R.id.drawer_layout);
    assertEquals("The menu must open by swiping", DrawerLayout.LOCK_MODE_UNLOCKED,
        drawer.getDrawerLockMode(GravityCompat.START));
    tapToolbarButton();
    advance(1_000);
    assertTrue("The menu must open", drawer.isDrawerOpen(GravityCompat.START));
  }

  private void tapToolbarButton() {
    Toolbar toolbar = activity.findViewById(R.id.toolbar);
    for (int i = 0; i < toolbar.getChildCount(); i++) {
      if (toolbar.getChildAt(i) instanceof ImageButton button) {
        button.performClick();
      }
    }
  }
}
