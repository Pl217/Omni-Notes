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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class SearchMatcherTest {

  @Test
  public void ignoresTheCaseOfAllLetters() {
    assertTrue(SearchMatcher.matches("Čaj", "", false, "č"));
    assertTrue(SearchMatcher.matches("", "kupi čaj", false, "ČAJ"));
    assertTrue(SearchMatcher.matches("", "ЂОКОВИЋ", false, "ђоковић"));
    assertFalse(SearchMatcher.matches("", "caj", false, "č"));
  }

  @Test
  public void marksOfChecklistItemsAreNotSearched() {
    String items = "[x] milk\n[ ] bread";
    assertFalse(SearchMatcher.matches("", items, true, "x"));
    assertFalse(SearchMatcher.matches("", items, true, "[ ]"));
    assertTrue(SearchMatcher.matches("", items, true, "BREAD"));
    assertTrue(SearchMatcher.matches("", "[x] box", true, "x"));
    assertTrue("Plain text has no marks", SearchMatcher.matches("", items, false, "x"));
  }

  @Test
  public void missingTextsAreNotFound() {
    assertFalse(SearchMatcher.matches(null, null, false, "a"));
    assertFalse(SearchMatcher.matches(null, null, true, "a"));
    assertTrue(SearchMatcher.matches("a", null, true, "A"));
  }

  @Test
  public void findsAllMatchesWithoutOverlap() {
    assertEquals(List.of(0, 2), SearchMatcher.find("aAaAa", "aa"));
    assertEquals(List.of(), SearchMatcher.find("abc", ""));
    assertEquals(List.of(), SearchMatcher.find("ab", "abc"));
    assertEquals(List.of(2), SearchMatcher.find("%_.*", "."));
  }
}
