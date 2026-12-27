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

package it.feio.android.omninotes.search;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SearchedNoteTest {

  @Test
  public void matchesAreInReadingOrderAndGoRound() {
    var note = new SearchedNote("Tea", "[x] milk\n[ ] tea, TEA", true, "tea");
    assertEquals(3, note.getMatchCount());
    assertEquals(SearchedNote.TITLE, note.getCurrent().row);
    note.move(1);
    assertEquals(1, note.getCurrent().row);
    assertEquals(0, note.getCurrent().start);
    note.move(1);
    assertEquals(5, note.getCurrent().start);
    note.move(1);
    assertEquals(0, note.getCurrentIndex());
    note.move(-1);
    assertEquals(2, note.getCurrentIndex());
  }

  @Test
  public void noteWithoutMatches() {
    var note = new SearchedNote(null, null, false, "tea");
    note.move(1);
    note.setCurrentIndex(3);
    assertEquals(0, note.getCurrentIndex());
    assertNull(note.getCurrent());
    assertEquals(0, note.getRowCount());
  }

  @Test
  public void placeIsAnItemOrAnOffset() {
    assertEquals(2, new SearchedNote("", "[ ] a\n[ ] b\n[ ] c", true, "a").getPlace(2));
    assertEquals(6, new SearchedNote("", "ab\n\nc\nd", false, "a").getPlace(3));
  }
}
