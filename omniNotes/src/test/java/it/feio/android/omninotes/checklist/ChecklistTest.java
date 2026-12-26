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

package it.feio.android.omninotes.checklist;

import static it.feio.android.omninotes.checklist.Checklist.CHECKED_HOLD;
import static it.feio.android.omninotes.checklist.Checklist.CHECKED_ON_BOTTOM;
import static it.feio.android.omninotes.checklist.Checklist.CHECKED_ON_TOP_OF_CHECKED;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChecklistTest {

  private static final String CONTENT = "[ ] a\n[x] b\n[ ] c\n[x] d";

  @Test
  public void contentStaysTheSame() {
    for (String content : new String[]{"", CONTENT, "[ ] ", "[x] \n[ ] a", "[ ] costs [x] or [ ] y",
        "[ ]  indented", "[ ] Čokolada \uD83C\uDF6B"}) {
      assertEquals(content, text(new Checklist(content, CHECKED_HOLD)));
    }
  }

  @Test
  public void plainTextBecomesUncheckedItemsWithoutEmptyLines() {
    assertEquals("[ ] a\n[ ] b", text(new Checklist("a\n\nb\n", CHECKED_HOLD)));
    assertEquals("", text(new Checklist(null, CHECKED_HOLD)));
  }

  @Test
  public void textCanLeaveOutMarksAndCheckedItems() {
    var checklist = new Checklist(CONTENT, CHECKED_HOLD);
    assertEquals("a\nb\nc\nd", checklist.getText(true, false));
    assertEquals("[ ] a\n[ ] c", checklist.getText(false, true));
    assertEquals("b", new Checklist("[x] a\n[ ] b", CHECKED_HOLD).getText(false, false));
  }

  @Test
  public void newItemLineIsLastOrBeforeCheckedItems() {
    assertEquals(4, newItemLine(new Checklist(CONTENT, CHECKED_HOLD)));
    assertEquals(1, newItemLine(new Checklist(CONTENT, CHECKED_ON_BOTTOM)));
  }

  @Test
  public void typingInNewItemLineAddsAnother() {
    var checklist = new Checklist("[ ] a", CHECKED_HOLD);
    assertEquals(2, checklist.setText(checklist.get(1), "b"));
    assertEquals(-1, checklist.setText(checklist.get(1), "bc"));
    assertEquals("[ ] a\n[ ] bc", text(checklist));
    assertEquals(2, newItemLine(checklist));
  }

  @Test
  public void checkedItemKeepsItsPlace() {
    assertEquals("[x] a\n[x] b\n[ ] c\n[x] d", textAfterChecking(CHECKED_HOLD, "a"));
  }

  @Test
  public void checkedItemGoesToTheEnd() {
    assertEquals("[ ] c\n[x] d\n[x] a", textAfterChecking(CHECKED_ON_BOTTOM, "a"));
  }

  @Test
  public void checkedItemGoesAboveOtherCheckedItems() {
    assertEquals("[ ] c\n[x] a\n[x] d", textAfterChecking(CHECKED_ON_TOP_OF_CHECKED, "a"));
  }

  @Test
  public void uncheckedItemGoesBelowOtherUncheckedItems() {
    var checklist = new Checklist("[ ] a\n[x] b\n[x] c", CHECKED_ON_BOTTOM);
    checklist.setChecked(find(checklist, "c"), false);
    assertEquals("[ ] a\n[ ] c\n[x] b", text(checklist));
    checklist.setChecked(find(checklist, "b"), false);
    assertEquals("[ ] a\n[ ] c\n[ ] b", text(checklist));
  }

  @Test
  public void movingCheckedToBottomKeepsTheirOrder() {
    var checklist = new Checklist(CONTENT, CHECKED_HOLD);
    checklist.moveCheckedToBottom();
    assertEquals("[ ] a\n[ ] c\n[x] b\n[x] d", text(checklist));
    assertEquals(2, checklist.getCheckedCount());
  }

  @Test
  public void draggingStaysWithinTheSameKindUnlessCheckedItemsKeepTheirPlace() {
    var hold = new Checklist(CONTENT, CHECKED_HOLD);
    assertTrue(hold.canMoveOver(hold.get(0), hold.get(1)));
    assertFalse(hold.canMoveOver(hold.get(0), hold.get(4)));
    hold.move(0, 2);
    assertEquals("[x] b\n[ ] c\n[ ] a\n[x] d", text(hold));

    var apart = new Checklist("[ ] a\n[ ] b\n[x] c", CHECKED_ON_BOTTOM);
    assertTrue(apart.canMoveOver(apart.get(0), apart.get(1)));
    assertFalse(apart.canMoveOver(apart.get(0), find(apart, "c")));
  }

  private static String textAfterChecking(int behavior, String item) {
    var checklist = new Checklist(
        behavior == CHECKED_HOLD ? CONTENT : "[ ] a\n[ ] c\n[x] d", behavior);
    checklist.setChecked(find(checklist, item), true);
    return text(checklist);
  }

  private static Checklist.Item find(Checklist checklist, String text) {
    for (int i = 0; i < checklist.size(); i++) {
      if (checklist.get(i).getText().equals(text)) {
        return checklist.get(i);
      }
    }
    throw new AssertionError("No item " + text);
  }

  private static int newItemLine(Checklist checklist) {
    for (int i = 0; i < checklist.size(); i++) {
      if (checklist.get(i).isNewItemLine()) {
        return i;
      }
    }
    return -1;
  }

  private static String text(Checklist checklist) {
    return checklist.getText(true, true);
  }
}
