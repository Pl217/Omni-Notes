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

import android.text.StaticLayout;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.checklist.Checklist.Item;
import it.feio.android.omninotes.checklist.ChecklistAdapter.ItemHolder;
import java.util.HashMap;
import java.util.Map;

/**
 * Heights of all rows, also of those without views. Without them a scrollbar can only guess where it
 * is, and the guess changes with every row of another height. The height of a row that has not been
 * on screen yet follows from its text and the measures of a row that is.
 */
class RowHeights {

  private final RecyclerView list;
  private final ChecklistAdapter adapter;
  private final Map<String, Integer> items = new HashMap<>();
  private final Map<Integer, Integer> aroundItems = new HashMap<>();
  private int listWidth;
  private EditText sampleField;
  private int textWidth;
  private int aroundText;
  private int minHeight;

  RowHeights(RecyclerView list, ChecklistAdapter adapter) {
    this.list = list;
    this.adapter = adapter;
  }

  /** Takes over the real heights of the rows on screen. To be called before {@link #get}. */
  void update() {
    if (list.getWidth() != listWidth) {
      listWidth = list.getWidth();
      items.clear();
      aroundItems.clear();
    }
    for (int i = 0; i < list.getChildCount(); i++) {
      View row = list.getChildAt(i);
      var holder = list.getChildViewHolder(row);
      int position = holder.getBindingAdapterPosition();
      if (position == RecyclerView.NO_POSITION || row.isLayoutRequested()) {
        continue; // Removed, or about to get another height
      }
      if (holder instanceof ItemHolder) {
        useAsSample((ItemHolder) holder);
        items.put(textOf(((ItemHolder) holder).getItem()), row.getHeight());
      } else {
        aroundItems.put(holder.getItemViewType(), row.getHeight());
      }
    }
  }

  int get(int position) {
    Item item = adapter.getItem(position);
    if (item == null) {
      return aroundItems.computeIfAbsent(adapter.getItemViewType(position),
          type -> adapter.measureAroundItems(type, listWidth));
    }
    return sampleField == null ? 0 : items.computeIfAbsent(textOf(item), this::calculate);
  }

  private String textOf(Item item) {
    return item.isNewItemLine() ? adapter.getNewItemHint() : item.getText();
  }

  private void useAsSample(ItemHolder holder) {
    EditText field = holder.binding.checklistItemText;
    if (field.getLayout() == null) {
      return;
    }
    sampleField = field;
    textWidth = field.getWidth() - field.getTotalPaddingLeft() - field.getTotalPaddingRight();
    ViewGroup row = holder.binding.getRoot();
    // The text can be lower than the top of the row, to be on one line with the checkbox
    aroundText = field.getTop() + field.getCompoundPaddingTop() + field.getCompoundPaddingBottom()
        + row.getPaddingBottom();
    minHeight = 0;
    for (int i = 0; i < row.getChildCount(); i++) {
      View child = row.getChildAt(i);
      if (child != field) {
        minHeight = Math.max(minHeight, child.getBottom() + row.getPaddingBottom());
      }
    }
  }

  private int calculate(String text) {
    var layout = StaticLayout.Builder
        .obtain(text, 0, text.length(), sampleField.getPaint(), Math.max(0, textWidth))
        .setBreakStrategy(sampleField.getBreakStrategy())
        .setHyphenationFrequency(sampleField.getHyphenationFrequency())
        .setIncludePad(sampleField.getIncludeFontPadding())
        .setLineSpacing(sampleField.getLineSpacingExtra(), sampleField.getLineSpacingMultiplier())
        .build();
    return Math.max(minHeight, aroundText + layout.getHeight());
  }
}
