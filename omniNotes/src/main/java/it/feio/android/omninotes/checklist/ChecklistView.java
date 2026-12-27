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

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.Checklist.Item;
import it.feio.android.omninotes.checklist.ChecklistAdapter.ItemHolder;
import it.feio.android.omninotes.utils.KeyboardUtils;
import it.feio.android.pixlui.links.TextLinkClickListener;
import java.util.ArrayList;
import java.util.List;

/** Edits a {@link Checklist}, creating views only for the items on screen. */
public class ChecklistView extends FrameLayout {

  private final RecyclerView list;
  private final LinearLayoutManager layoutManager;
  private final ChecklistScroller scroller;
  private final ItemTouchHelper dragHelper = new ItemTouchHelper(new DragCallback());
  private Checklist checklist;
  private ChecklistAdapter adapter;
  private EditText styleSource;
  private String newItemHint = "";
  private TextLinkClickListener linkListener;
  private Snackbar undoBar;
  private List<BorrowedView> around = new ArrayList<>();

  public ChecklistView(Context context, @Nullable AttributeSet attributes) {
    super(context, attributes);
    list = new RecyclerView(context);
    layoutManager = new LinearLayoutManager(context);
    list.setLayoutManager(layoutManager);
    list.setHasFixedSize(true);
    var animator = new DefaultItemAnimator();
    animator.setSupportsChangeAnimations(false);
    list.setItemAnimator(animator);
    dragHelper.attachToRecyclerView(list);
    addView(list, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    scroller = new ChecklistScroller(context);
    addView(scroller, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    scroller.attachTo(list, layoutManager);
  }

  /** @param styleSource field whose font, size and colors the items use */
  public void setUp(EditText styleSource, String newItemHint, TextLinkClickListener linkListener) {
    this.styleSource = styleSource;
    this.newItemHint = newItemHint;
    this.linkListener = linkListener;
  }

  /** Shows the items. The other views are taken from where they are until {@link #hide}. */
  public void show(Checklist checklist, View aboveItems, View... belowItems) {
    hide();
    this.checklist = checklist;
    around.add(new BorrowedView(aboveItems));
    for (View view : belowItems) {
      around.add(new BorrowedView(view));
    }
    adapter = new ChecklistAdapter(this, checklist, around);
    list.setAdapter(adapter);
    scroller.setRows(new RowHeights(list, adapter));
    setVisibility(VISIBLE);
  }

  /** Gives the views around the items back. */
  public void hide() {
    if (undoBar != null) {
      undoBar.dismiss();
      undoBar = null;
    }
    checklist = null;
    adapter = null;
    list.setAdapter(null);
    scroller.setRows(null);
    around.forEach(BorrowedView::giveBack);
    around = new ArrayList<>();
    setVisibility(GONE);
  }

  /**
   * @param number of the item, not counting the "new item" line
   * @param top where the item should be, in pixels below the top of this view
   */
  public void scrollToItem(int number, int top) {
    int index = number;
    for (int i = 0; i <= index && i < checklist.size(); i++) {
      if (checklist.get(i).isNewItemLine()) {
        index++;
        break;
      }
    }
    layoutManager.scrollToPositionWithOffset(index + ChecklistAdapter.VIEWS_BEFORE_ITEMS, top);
  }

  public String getText(boolean keepChecked, boolean showChecks) {
    return checklist == null ? "" : checklist.getText(keepChecked, showChecks);
  }

  public int getCheckedCount() {
    return checklist == null ? 0 : checklist.getCheckedCount();
  }

  /** Adds an item after the existing ones and puts the cursor in it. */
  public void addItem(String text) {
    Item item = checklist.add(text);
    adapter.notifyItemInserted(positionOf(item));
    focus(item, text.length());
  }

  public void moveCheckedToBottom() {
    checklist.moveCheckedToBottom();
    adapter.notifyDataSetChanged();
  }

  @Nullable
  public EditText getFocusedField() {
    View focused = list.findFocus();
    View row = focused == null ? null : list.findContainingItemView(focused);
    return row != null && list.getChildViewHolder(row) instanceof ItemHolder
        ? (EditText) focused : null;
  }

  String getNewItemHint() {
    return newItemHint;
  }

  TextLinkClickListener getLinkListener() {
    return linkListener;
  }

  void applyTextStyle(EditText field) {
    field.setBackground(null);
    field.setTypeface(styleSource.getTypeface());
    field.setTextSize(0, styleSource.getTextSize());
    field.setTextColor(styleSource.getTextColors());
    field.setLinkTextColor(styleSource.getLinkTextColors());
  }

  /** @return true if this was the "new item" line, which has now become an item */
  boolean onTextEdited(Item item, String text) {
    int newLineIndex = checklist.setText(item, text);
    if (newLineIndex < 0) {
      return false;
    }
    adapter.notifyItemInserted(newLineIndex + ChecklistAdapter.VIEWS_BEFORE_ITEMS);
    return true;
  }

  void onChecked(Item item, boolean checked) {
    int from = positionOf(item);
    checklist.setChecked(item, checked);
    int to = positionOf(item);
    if (from == to) {
      return;
    }
    // Stays at the same place, otherwise the list follows the first visible item to its new position
    int first = layoutManager.findFirstVisibleItemPosition();
    View firstView = layoutManager.findViewByPosition(first);
    adapter.notifyItemMoved(from, to);
    if (firstView != null) {
      layoutManager.scrollToPositionWithOffset(first, layoutManager.getDecoratedTop(firstView));
    }
  }

  /** Splits the item at the cursor, or moves on to the next one if there is nothing to split. */
  void onEnter(Item item, EditText field) {
    int index = checklist.indexOf(item);
    if (item.isNewItemLine() || index == checklist.size() - 1) {
      KeyboardUtils.hideKeyboard(field);
      return;
    }
    String text = item.getText();
    int start = Math.min(field.getSelectionStart(), field.getSelectionEnd());
    int end = Math.max(field.getSelectionStart(), field.getSelectionEnd());
    boolean movesText = start != end || (start > 0 && start < text.length());
    Item next = checklist.get(index + 1);
    if (!movesText && (start <= 0 || next.getText().isEmpty())) {
      focus(next, 0);
      return;
    }
    String kept = start == end ? text.substring(0, start)
        : text.substring(0, start) + text.substring(end);
    String moved = start == end ? text.substring(start) : text.substring(start, end);
    field.setText(kept);
    Item added = checklist.add(moved, item.isChecked(), index + 1);
    adapter.notifyItemInserted(positionOf(added));
    focus(added, 0);
  }

  void onBackspaceInEmptyItem(Item item) {
    int index = checklist.indexOf(item);
    focusNeighbour(index > 0 ? index - 1 : index + 1);
    remove(item);
  }

  void onDelete(Item item) {
    int index = checklist.indexOf(item);
    focusNeighbour(index < checklist.size() - 1 ? index + 1 : index - 1);
    remove(item);
    Checklist current = checklist;
    undoBar = Snackbar.make(this, it.feio.android.checklistview.R.string.item_deleted,
            Snackbar.LENGTH_LONG)
        .setAction(R.string.undo, v -> {
          if (checklist == current) {
            checklist.restore(item, index);
            adapter.notifyItemInserted(positionOf(item));
          }
        });
    undoBar.show();
  }

  void startDrag(ItemHolder holder) {
    dragHelper.startDrag(holder);
  }

  private void remove(Item item) {
    int position = positionOf(item);
    checklist.remove(item);
    adapter.notifyItemRemoved(position);
  }

  private int positionOf(Item item) {
    return checklist.indexOf(item) + ChecklistAdapter.VIEWS_BEFORE_ITEMS;
  }

  private void focusNeighbour(int index) {
    Item item = checklist.get(index);
    focus(item, item.getText().length());
  }

  /** Moves the cursor at once, so that text typed right after this goes to the right item. */
  private void focus(Item item, int selection) {
    int position = positionOf(item);
    layOutNow();
    if (list.findViewHolderForAdapterPosition(position) == null) {
      layoutManager.scrollToPosition(position);
      layOutNow();
    }
    var holder = list.findViewHolderForAdapterPosition(position);
    if (holder instanceof ItemHolder) {
      EditText field = ((ItemHolder) holder).binding.checklistItemText;
      field.requestFocus();
      field.setSelection(selection);
    }
  }

  private void layOutNow() {
    if (!list.isLaidOut() || list.isComputingLayout()) {
      return;
    }
    list.requestLayout();
    list.measure(MeasureSpec.makeMeasureSpec(list.getWidth(), MeasureSpec.EXACTLY),
        MeasureSpec.makeMeasureSpec(list.getHeight(), MeasureSpec.EXACTLY));
    list.layout(list.getLeft(), list.getTop(), list.getRight(), list.getBottom());
  }

  private class DragCallback extends ItemTouchHelper.SimpleCallback {

    private DragCallback() {
      super(ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0);
    }

    @Override
    public boolean isLongPressDragEnabled() {
      return false;
    }

    @Override
    public boolean canDropOver(@NonNull RecyclerView recyclerView,
        @NonNull RecyclerView.ViewHolder dragged, @NonNull RecyclerView.ViewHolder target) {
      return target instanceof ItemHolder && checklist.canMoveOver(
          ((ItemHolder) dragged).getItem(), ((ItemHolder) target).getItem());
    }

    @Override
    public boolean onMove(@NonNull RecyclerView recyclerView,
        @NonNull RecyclerView.ViewHolder dragged, @NonNull RecyclerView.ViewHolder target) {
      int from = dragged.getBindingAdapterPosition();
      int to = target.getBindingAdapterPosition();
      checklist.move(from - ChecklistAdapter.VIEWS_BEFORE_ITEMS,
          to - ChecklistAdapter.VIEWS_BEFORE_ITEMS);
      adapter.notifyItemMoved(from, to);
      return true;
    }

    @Override
    public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
      // Swiping is not enabled
    }
  }
}
