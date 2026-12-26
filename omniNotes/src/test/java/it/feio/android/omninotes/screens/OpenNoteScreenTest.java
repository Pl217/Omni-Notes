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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import it.feio.android.checklistview.models.CheckListView;
import it.feio.android.omninotes.R;
import java.io.IOException;
import org.junit.Ignore;
import org.junit.Test;

public class OpenNoteScreenTest extends BaseScreenTest {

  private static final long LONGER_THAN_ANY_ANIMATION = 2_000;

  @Test
  public void checklistOpensWithEveryItem() throws IOException {
    saveNote("Groceries", "[ ] Milk\n[x] Bread\n[ ] Čokolada", true);
    openApp();
    screenshot("list");

    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    screenshot("checklist");

    CheckListView checklist = activity.findViewById(R.id.detail_content);
    assertEquals("Three items and the new item row", 4, checklist.getChildCount());
    assertEquals("Čokolada", checklist.getChildAt(2).getText());
  }

  @Test
  public void backAfterNoteHasOpenedShowsList() throws IOException {
    saveNote("Small note", "Some text", false);
    openApp();
    View listScreen = activity.findViewById(R.id.list_root);
    tapFirstNote();
    advance(LONGER_THAN_ANY_ANIMATION);
    assertFalse("The list must have faded out", listScreen.isAttachedToWindow());

    pressBack();

    assertListIsUsable("back-after-opening");
  }

  @Ignore("Known bug, see FORK_PLAN.md section 2: remove this line when fixing it")
  @Test
  public void backWhileNoteIsOpeningShowsList() throws IOException {
    saveNote("Small note", "Some text", false);
    openApp();
    View listScreen = activity.findViewById(R.id.list_root);
    tapFirstNote();
    advance(100);
    assertTrue("The list must still be fading out", listScreen.isAttachedToWindow());

    pressBack();

    assertListIsUsable("back-while-opening");
  }

  private void assertListIsUsable(String screenshotName) throws IOException {
    advance(LONGER_THAN_ANY_ANIMATION);
    waitUntil("the list is loaded", this::isRowTextLoaded);
    advance(LONGER_THAN_ANY_ANIMATION);
    screenshot(screenshotName);

    assertNull("The note must be closed", activity.findViewById(R.id.detail_root));
    View overlay = activity.findViewById(R.id.expanded_image);
    assertNotNull(overlay);
    boolean covered = overlay.getVisibility() == View.VISIBLE && overlay.getBackground() != null;
    assertFalse("The zoom overlay must not cover the list", covered);
    assertEquals("The tapped row must be visible", 1f, listRow(0).getAlpha(), 0f);
  }
}
