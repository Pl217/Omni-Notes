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
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import android.view.animation.Transformation;
import android.widget.ImageButton;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.ChecklistView;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.robolectric.Robolectric;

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

  @Test
  public void noteGrowsOutOfTheTappedCard() throws IOException {
    openAppWithSmallNote();
    View card = listRow(0);
    tapFirstNote();
    View note = (View) activity.findViewById(R.id.detail_root).getParent();
    float cardMiddle = card.getTop() + card.getHeight() / 2f;
    List<Float> heights = new ArrayList<>();
    for (int frame = 0; frame < 20; frame++) {
      if (frame % 2 == 0) {
        screenshot("opening-" + frame);
      }
      var shown = new Transformation();
      var animation = note.getAnimation();
      if (animation != null
          && animation.getTransformation(SystemClock.uptimeMillis(), shown)) {
        var place = new RectF(0, 0, note.getWidth(), note.getHeight());
        shown.getMatrix().mapRect(place);
        heights.add(place.height() / note.getHeight());
        assertEquals("The card's place must not move", cardMiddle,
            place.top + cardMiddle * place.height() / note.getHeight(), 2);
      }
      advance(16);
    }

    assertTrue("Frames: " + heights, heights.size() > 8);
    assertEquals(0.8f, heights.get(0), 0.05f);
    for (int i = 1; i < heights.size(); i++) {
      assertTrue("Must only grow: " + heights, heights.get(i) >= heights.get(i - 1));
    }
    assertNull("The animation must end", note.getAnimation());
  }

  @Test
  public void backAfterNoteHasOpenedShowsList() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    assertFalse("The list must have faded out", listScreen.isAttachedToWindow());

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
    assertListIsFading();

    tapToolbarButton();

    assertListLooksAsBefore("arrow-while-opening");
  }

  @Test
  public void backWhileNewNoteIsOpeningShowsList() throws IOException {
    openAppWithSmallNote();
    activity.findViewById(R.id.fab_expand_menu_button).performLongClick();
    waitUntil("the new note is created", () -> activity.findViewById(R.id.detail_root) != null);
    advance(50);
    assertListIsFading();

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
    assertListIsFading();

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
    assertListIsFading();

    pressBack();

    assertListLooksAsBefore("back-while-opening-" + millisAfterOpening);
  }

  private void openAppWithSmallNote() throws IOException {
    saveNote("Small note", "Some text", false);
    openApp();
    advance(LONGER_THAN_ANY_ANIMATION);
    listBefore = screenshot("list");
    listScreen = activity.findViewById(R.id.list_root);
  }

  /** Without this, a test could pass because the animation it is about had already finished. */
  private void assertListIsFading() {
    assertTrue("The list must still be fading out", listScreen.isAttachedToWindow());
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
