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

import android.annotation.SuppressLint;
import android.graphics.Paint;
import android.text.Editable;
import android.text.Html;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.Checklist.Item;
import it.feio.android.omninotes.databinding.ChecklistItemBinding;
import java.util.List;

/**
 * Shows the attachments, the items and the reminder as one scrolling list, so that only what is on
 * screen needs views. The first and last positions are the views around the items.
 */
class ChecklistAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

  static final int VIEWS_BEFORE_ITEMS = 1;

  private static final int TYPE_ITEM = 0;
  private static final int TYPE_AROUND_ITEMS = 1;
  private static final float CHECKED_ALPHA = 0.4f;

  private final ChecklistView view;
  private final Checklist checklist;
  private final List<BorrowedView> around;

  /** @param around the view above the items, followed by those below them */
  ChecklistAdapter(ChecklistView view, Checklist checklist, List<BorrowedView> around) {
    this.view = view;
    this.checklist = checklist;
    this.around = around;
  }

  @Override
  public int getItemCount() {
    return checklist.size() + around.size();
  }

  @Override
  public int getItemViewType(int position) {
    if (position == 0) {
      return TYPE_AROUND_ITEMS;
    }
    int belowItems = position - checklist.size();
    return belowItems <= 0 ? TYPE_ITEM : TYPE_AROUND_ITEMS + belowItems;
  }

  @NonNull
  @Override
  public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    if (type == TYPE_ITEM) {
      return new ItemHolder(ChecklistItemBinding.inflate(
          LayoutInflater.from(parent.getContext()), parent, false));
    }
    BorrowedView content = around.get(type - TYPE_AROUND_ITEMS);
    var frame = new FrameLayout(parent.getContext());
    frame.setLayoutParams(new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT));
    setPadding(frame, type);
    return new RecyclerView.ViewHolder(frame) {
    };
  }

  private void setPadding(FrameLayout frame, int type) {
    var owner = around.get(type - TYPE_AROUND_ITEMS).getOwner();
    int space = frame.getResources().getDimensionPixelSize(R.dimen.padding_half);
    frame.setPaddingRelative(owner.getPaddingStart(), type == TYPE_AROUND_ITEMS + 1 ? space : 0,
        owner.getPaddingEnd(), type == TYPE_AROUND_ITEMS ? space : 0);
  }

  /** @return the item at this position of the list, or null for the views around the items */
  @Nullable
  Item getItem(int position) {
    return getItemViewType(position) == TYPE_ITEM ? checklist.get(position - VIEWS_BEFORE_ITEMS)
        : null;
  }

  String getNewItemHint() {
    return view.getNewItemHint();
  }

  /** @return the height of a row around the items that has not been on screen yet */
  int measureAroundItems(int type, int width) {
    var frame = new FrameLayout(view.getContext());
    setPadding(frame, type);
    return frame.getPaddingTop() + frame.getPaddingBottom()
        + around.get(type - TYPE_AROUND_ITEMS)
        .measureHeight(width - frame.getPaddingLeft() - frame.getPaddingRight());
  }

  @Override
  public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
    if (holder instanceof ItemHolder) {
      ((ItemHolder) holder).bind(checklist.get(position - VIEWS_BEFORE_ITEMS));
      return;
    }
    around.get(getItemViewType(position) - TYPE_AROUND_ITEMS)
        .moveTo((FrameLayout) holder.itemView);
  }

  @Override
  public void onViewAttachedToWindow(@NonNull RecyclerView.ViewHolder holder) {
    if (holder instanceof ItemHolder) {
      // Text set while detached leaves the field without cursor handles and selection by long press
      EditText text = ((ItemHolder) holder).binding.checklistItemText;
      text.setEnabled(false);
      text.setEnabled(true);
    }
  }

  class ItemHolder extends RecyclerView.ViewHolder implements TextWatcher {

    final ChecklistItemBinding binding;
    private Item item;
    private boolean isBinding;

    @SuppressLint("ClickableViewAccessibility")
    ItemHolder(ChecklistItemBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
      view.applyTextStyle(binding.checklistItemText);
      binding.checklistItemText.addTextChangedListener(this);
      binding.checklistItemText.setOnFocusChangeListener((v, focused) -> updateDeleteIcon());
      binding.checklistItemText.setOnEditorActionListener((v, action, event) -> {
        boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
        if (action == EditorInfo.IME_ACTION_NEXT || enter) {
          view.onEnter(item, binding.checklistItemText);
        }
        return true;
      });
      binding.checklistItemText.setBackspaceListener(() -> {
        if (item.isNewItemLine() || !item.getText().isEmpty()) {
          return false;
        }
        view.onBackspaceInEmptyItem(item);
        return true;
      });
      binding.checklistItemDelete.setOnClickListener(v -> view.onDelete(item));
      binding.checklistItemHandle.setOnTouchListener((v, event) -> {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && !item.isNewItemLine()) {
          view.startDrag(this);
        }
        return false;
      });
    }

    Item getItem() {
      return item;
    }

    void bind(Item item) {
      this.item = item;
      isBinding = true;
      binding.checklistItemText.setText(item.getText());
      // Also for empty texts: without a list of links the next call fails
      binding.checklistItemText.gatherLinksForText();
      binding.checklistItemText.setOnTextLinkClickListener(view.getLinkListener());
      isBinding = false;
      updateState();
      binding.checklistItemCheckbox.jumpDrawablesToCurrentState();
    }

    private void updateState() {
      binding.checklistItemText.setHint(item.isNewItemLine()
          ? Html.fromHtml("<i>" + view.getNewItemHint() + "</i>") : "");
      binding.checklistItemCheckbox.setOnCheckedChangeListener(null);
      binding.checklistItemCheckbox.setEnabled(!item.isNewItemLine());
      binding.checklistItemCheckbox.setChecked(item.isChecked());
      binding.checklistItemCheckbox.setOnCheckedChangeListener((button, checked) -> {
        view.onChecked(item, checked);
        updateTextStyle();
      });
      updateTextStyle();
      updateDeleteIcon();
    }

    private void updateTextStyle() {
      EditText text = binding.checklistItemText;
      text.setPaintFlags(item.isChecked()
          ? text.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
          : text.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
      text.setAlpha(item.isChecked() ? CHECKED_ALPHA : 1);
    }

    private void updateDeleteIcon() {
      boolean show = binding.checklistItemText.hasFocus() && !item.isNewItemLine();
      binding.checklistItemDelete.setVisibility(show ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
      // Nothing to do
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
      // Nothing to do
    }

    @Override
    public void afterTextChanged(Editable text) {
      if (!isBinding && view.onTextEdited(item, text.toString())) {
        updateState();
      }
    }
  }
}
