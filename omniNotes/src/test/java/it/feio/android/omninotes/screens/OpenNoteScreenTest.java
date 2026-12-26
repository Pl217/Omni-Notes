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
import android.view.View;
import androidx.appcompat.widget.Toolbar;
import it.feio.android.checklistview.models.CheckListView;
import it.feio.android.omninotes.R;
import java.io.IOException;
import org.junit.Test;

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

    CheckListView checklist = activity.findViewById(R.id.detail_content);
    assertEquals("Three items and the new item row", 4, checklist.getChildCount());
    assertEquals("Čokolada", checklist.getChildAt(2).getText());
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
    backWhileOpening(100);
  }

  @Test
  public void backLateInFadeShowsList() throws IOException {
    backWhileOpening(300);
  }

  @Test
  public void toolbarArrowWhileNoteIsOpeningShowsList() throws IOException {
    openAppWithSmallNote();
    tapFirstNote();
    advance(100);
    assertListIsFading();

    Toolbar toolbar = activity.findViewById(R.id.toolbar);
    for (int i = 0; i < toolbar.getChildCount(); i++) {
      View child = toolbar.getChildAt(i);
      if (child instanceof android.widget.ImageButton) {
        child.performClick();
      }
    }

    assertListLooksAsBefore("arrow-while-opening");
  }

  @Test
  public void backWhileNewNoteIsOpeningShowsList() throws IOException {
    openAppWithSmallNote();
    activity.findViewById(R.id.fab_expand_menu_button).performLongClick();
    waitUntil("the new note is created", () -> activity.findViewById(R.id.detail_root) != null);
    advance(100);
    assertListIsFading();

    pressBack();

    assertListLooksAsBefore("back-while-new-note-opening");
  }

  @Test
  public void noteOpensNormallyAfterGoingBackRepeatedly() throws IOException {
    openAppWithSmallNote();
    for (int i = 0; i < 5; i++) {
      tapFirstNote();
      advance(100);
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
  }
}
