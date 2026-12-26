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

import static it.feio.android.checklistview.interfaces.Constants.CHECKED_SYM;
import static it.feio.android.checklistview.interfaces.Constants.UNCHECKED_SYM;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The items of a checklist note. This, and not the rows on screen, is what gets saved. One entry is
 * always the empty "new item" line, which is never part of the text.
 */
public class Checklist {

  /** Values of the "settings_checked_items_behavior" preference. */
  public static final int CHECKED_HOLD = 0;
  public static final int CHECKED_ON_BOTTOM = 1;
  public static final int CHECKED_ON_TOP_OF_CHECKED = 2;

  public static class Item {

    private String text;
    private boolean checked;
    private boolean newItemLine;

    private Item(String text, boolean checked, boolean newItemLine) {
      this.text = text;
      this.checked = checked;
      this.newItemLine = newItemLine;
    }

    public String getText() {
      return text;
    }

    public boolean isChecked() {
      return checked;
    }

    public boolean isNewItemLine() {
      return newItemLine;
    }
  }

  private final List<Item> items = new ArrayList<>();
  private final int checkedBehavior;

  public Checklist(String content, int checkedBehavior) {
    this.checkedBehavior = checkedBehavior;
    if (content != null) {
      for (String line : content.split("\n")) {
        if (!line.isEmpty()) {
          items.add(parse(line));
        }
      }
    }
    addNewItemLine();
  }

  private static Item parse(String line) {
    boolean checked = line.startsWith(CHECKED_SYM);
    String text = line;
    while (text.startsWith(CHECKED_SYM) || text.startsWith(UNCHECKED_SYM)) {
      text = text.substring(CHECKED_SYM.length());
    }
    return new Item(text, checked, false);
  }

  public String getText(boolean keepChecked, boolean showChecks) {
    var content = new StringBuilder();
    boolean first = true;
    for (Item item : items) {
      if (item.newItemLine || (item.checked && !keepChecked)) {
        continue;
      }
      if (!first) {
        content.append('\n');
      }
      first = false;
      if (showChecks) {
        content.append(item.checked ? CHECKED_SYM : UNCHECKED_SYM);
      }
      content.append(item.text);
    }
    return content.toString();
  }

  /** Number of entries, including the "new item" line. */
  public int size() {
    return items.size();
  }

  public Item get(int index) {
    return items.get(index);
  }

  public int indexOf(Item item) {
    return items.indexOf(item);
  }

  public int getCheckedCount() {
    int count = 0;
    for (Item item : items) {
      if (item.checked) {
        count++;
      }
    }
    return count;
  }

  /**
   * @return the index of the "new item" line that had to be added because this one just got its
   * first text, or -1
   */
  public int setText(Item item, String text) {
    item.text = text;
    if (!item.newItemLine || text.isEmpty()) {
      return -1;
    }
    item.newItemLine = false;
    return addNewItemLine();
  }

  /** Checks or unchecks an item and moves it if the settings say so. */
  public void setChecked(Item item, boolean checked) {
    item.checked = checked;
    if (checkedBehavior == CHECKED_HOLD) {
      return;
    }
    items.remove(item);
    int index;
    if (!checked) {
      index = firstCheckedOrNewItemLine();
    } else if (checkedBehavior == CHECKED_ON_BOTTOM) {
      index = items.size();
    } else {
      index = afterLastUnchecked();
    }
    items.add(index, item);
  }

  /** Adds an item right before the "new item" line. */
  public Item add(String text) {
    int index = 0;
    while (!items.get(index).newItemLine) {
      index++;
    }
    return add(text, false, index);
  }

  public Item add(String text, boolean checked, int index) {
    var item = new Item(text, checked, false);
    items.add(index, item);
    return item;
  }

  /** Puts a removed item back. */
  public void restore(Item item, int index) {
    items.add(Math.min(index, items.size()), item);
  }

  public void remove(Item item) {
    items.remove(item);
  }

  /** With checked items kept apart, an item can only be dragged among those of its own kind. */
  public boolean canMoveOver(Item item, Item target) {
    return !target.newItemLine
        && (checkedBehavior == CHECKED_HOLD || item.checked == target.checked);
  }

  public void move(int from, int to) {
    items.add(to, items.remove(from));
  }

  /** Moves all checked items below the others, keeping their order. */
  public void moveCheckedToBottom() {
    Collections.sort(items, (a, b) -> Boolean.compare(a.checked, b.checked));
  }

  private int addNewItemLine() {
    int index = items.size();
    if (checkedBehavior != CHECKED_HOLD) {
      for (int i = 0; i < items.size(); i++) {
        if (items.get(i).checked) {
          index = i;
          break;
        }
      }
    }
    items.add(index, new Item("", false, true));
    return index;
  }

  private int firstCheckedOrNewItemLine() {
    int index = 0;
    while (index < items.size() && !items.get(index).checked && !items.get(index).newItemLine) {
      index++;
    }
    return index;
  }

  private int afterLastUnchecked() {
    int index = items.size();
    while (index > 0 && items.get(index - 1).checked) {
      index--;
    }
    return index;
  }
}
