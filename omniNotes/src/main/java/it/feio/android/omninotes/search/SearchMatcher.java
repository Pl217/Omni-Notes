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

import it.feio.android.omninotes.checklist.Checklist;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Decides what a search finds. Used for both the results and the highlights, so that a result
 * always has something to highlight.
 */
@UtilityClass
public class SearchMatcher {

  /**
   * @param content null if only the title may be searched
   * @param checklist whether the content has checkbox marks, which are not searched
   */
  public static boolean matches(String title, String content, boolean checklist, String term) {
    if (term.isEmpty() || indexOf(title, term, 0) >= 0) {
      return true;
    }
    if (!checklist) {
      return indexOf(content, term, 0) >= 0;
    }
    var items = new Checklist(content, Checklist.CHECKED_HOLD);
    for (int i = 0; i < items.size(); i++) {
      if (indexOf(items.get(i).getText(), term, 0) >= 0) {
        return true;
      }
    }
    return false;
  }

  /** @return where each match starts; matches are as long as the term and never overlap */
  static List<Integer> find(String text, String term) {
    List<Integer> starts = new ArrayList<>();
    if (term.isEmpty()) {
      return starts;
    }
    int start = indexOf(text, term, 0);
    while (start >= 0) {
      starts.add(start);
      start = indexOf(text, term, start + term.length());
    }
    return starts;
  }

  /** Ignores the case of all letters, unlike SQLite, and never changes the length of the text. */
  private static int indexOf(String text, String term, int from) {
    if (text == null) {
      return -1;
    }
    char lower = Character.toLowerCase(term.charAt(0));
    char upper = Character.toUpperCase(term.charAt(0));
    for (int i = from; i <= text.length() - term.length(); i++) {
      char c = text.charAt(i);
      if ((c == lower || c == upper || Character.toLowerCase(c) == lower)
          && text.regionMatches(true, i, term, 0, term.length())) {
        return i;
      }
    }
    return -1;
  }
}
