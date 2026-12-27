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

/** A note cut into rows (the lines of a text or the items of a checklist) and its matches. */
class SearchedNote {

  /** The row of matches in the title. */
  static final int TITLE = -1;

  static class Row {

    final String text;
    final boolean checked;

    private Row(String text, boolean checked) {
      this.text = text;
      this.checked = checked;
    }
  }

  static class Match {

    final int row;
    final int start;

    private Match(int row, int start) {
      this.row = row;
      this.start = start;
    }
  }

  private final List<Row> rows = new ArrayList<>();
  private final List<Match> matches = new ArrayList<>();
  private final boolean checklist;
  private int current;

  SearchedNote(String title, String content, boolean checklist, String term) {
    this.checklist = checklist;
    if (checklist) {
      var items = new Checklist(content, Checklist.CHECKED_HOLD);
      for (int i = 0; i < items.size(); i++) {
        if (!items.get(i).isNewItemLine()) {
          rows.add(new Row(items.get(i).getText(), items.get(i).isChecked()));
        }
      }
    } else if (content != null) {
      for (String line : content.split("\n", -1)) {
        rows.add(new Row(line, false));
      }
    }
    addMatches(TITLE, title, term);
    for (int i = 0; i < rows.size(); i++) {
      addMatches(i, rows.get(i).text, term);
    }
  }

  private void addMatches(int row, String text, String term) {
    for (int start : SearchMatcher.find(text, term)) {
      matches.add(new Match(row, start));
    }
  }

  boolean isChecklist() {
    return checklist;
  }

  int getRowCount() {
    return rows.size();
  }

  Row getRow(int index) {
    return rows.get(index);
  }

  int getMatchCount() {
    return matches.size();
  }

  int getCurrentIndex() {
    return current;
  }

  void setCurrentIndex(int index) {
    current = Math.max(0, Math.min(index, matches.size() - 1));
  }

  /** Goes to the next or previous match, and from the last one to the first or back. */
  void move(int step) {
    if (!matches.isEmpty()) {
      current = Math.floorMod(current + step, matches.size());
    }
  }

  /** @return null if there are no matches */
  Match getCurrent() {
    return matches.isEmpty() ? null : matches.get(current);
  }

  /** The item number in a checklist, or where the line starts in a text. */
  int getPlace(int row) {
    if (checklist) {
      return row;
    }
    int offset = 0;
    for (int i = 0; i < row; i++) {
      offset += rows.get(i).text.length() + 1;
    }
    return offset;
  }
}
