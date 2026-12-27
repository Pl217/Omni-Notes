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

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.databinding.ChecklistItemBinding;
import it.feio.android.omninotes.databinding.SearchTextRowBinding;
import it.feio.android.omninotes.search.SearchAdapter.RowHolder;
import it.feio.android.omninotes.search.SearchedNote.Row;

/** Shows the rows of a note without any way to change them. */
class SearchAdapter extends RecyclerView.Adapter<RowHolder> {

  private static final float CHECKED_ALPHA = 0.4f;

  private final SearchedNote note;
  private final SearchHighlighter highlighter;

  SearchAdapter(SearchedNote note, SearchHighlighter highlighter) {
    this.note = note;
    this.highlighter = highlighter;
  }

  @Override
  public int getItemCount() {
    return note.getRowCount();
  }

  @NonNull
  @Override
  public RowHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    var inflater = LayoutInflater.from(parent.getContext());
    TextView style = SearchTextRowBinding.inflate(inflater, parent, false).searchText;
    SearchHighlighter.setFont(style, "RobotoSlab-Regular.ttf");
    if (!note.isChecklist()) {
      return new RowHolder((View) style.getParent(), style, null);
    }
    // The same row as in the normal note, so that both have everything at the same place
    var binding = ChecklistItemBinding.inflate(inflater, parent, false);
    TextView text = binding.checklistItemText;
    text.setKeyListener(null);
    text.setFocusable(false);
    text.setClickable(false);
    text.setLongClickable(false);
    text.setBackground(null);
    text.setTypeface(style.getTypeface());
    text.setTextSize(0, style.getTextSize());
    text.setTextColor(style.getTextColors());
    binding.checklistItemHandle.setVisibility(View.INVISIBLE);
    binding.checklistItemCheckbox.setClickable(false);
    return new RowHolder(binding.getRoot(), text, binding);
  }

  @Override
  public void onBindViewHolder(@NonNull RowHolder holder, int position) {
    Row row = note.getRow(position);
    holder.text.setText(highlighter.highlight(position, row.text));
    if (holder.item != null) {
      holder.item.checklistItemCheckbox.setChecked(row.checked);
      holder.item.checklistItemCheckbox.jumpDrawablesToCurrentState();
      int flags = holder.text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG;
      holder.text.setPaintFlags(row.checked ? flags | Paint.STRIKE_THRU_TEXT_FLAG : flags);
      holder.text.setTextColor(row.checked ? holder.checkedColor : holder.color);
    }
  }

  static class RowHolder extends RecyclerView.ViewHolder {

    final TextView text;
    private final ChecklistItemBinding item;
    private final int color;
    private final int checkedColor;

    private RowHolder(View row, TextView text, ChecklistItemBinding item) {
      super(row);
      this.text = text;
      this.item = item;
      color = text.getCurrentTextColor();
      checkedColor = ColorUtils.setAlphaComponent(color,
          Math.round((color >>> 24) * CHECKED_ALPHA));
    }
  }
}
