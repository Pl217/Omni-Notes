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
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.R;

/**
 * Appears while scrolling a long list: a scrollbar that can be dragged and a button that jumps to
 * the end, or back to the start when scrolling up. Both work on positions rather than pixels, so
 * they never need the rows in between.
 */
public class ChecklistScroller extends FrameLayout {

  private static final int HIDE_DELAY_MILLIS = 1500;
  private static final int FADE_MILLIS = 150;
  /** Shorter lists are quicker to scroll by hand. */
  private static final int MIN_SCREENS = 2;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int touchWidth = dimension(R.dimen.checklist_scrollbar_touch_width);
  private final int thumbWidth = dimension(R.dimen.checklist_scrollbar_width);
  private final int thumbHeight = dimension(R.dimen.checklist_scrollbar_height);
  private final ImageView jumpButton;
  private final Runnable hide = this::hide;
  private RecyclerView list;
  private LinearLayoutManager layoutManager;
  private boolean active;
  private boolean dragging;
  private boolean jumpsToEnd = true;
  private float grabbedAt;
  private float draggedTo;

  public ChecklistScroller(Context context) {
    super(context);
    paint.setColor(ContextCompat.getColor(context, R.color.colorPrimary));
    setAlpha(0);
    jumpButton = new ImageView(context);
    jumpButton.setId(R.id.checklist_jump);
    jumpButton.setImageResource(R.drawable.ic_checklist_jump);
    jumpButton.setBackgroundResource(R.drawable.checklist_jump_background);
    jumpButton.setScaleType(ImageView.ScaleType.CENTER);
    jumpButton.setVisibility(GONE);
    jumpButton.setOnClickListener(v -> jump());
    int size = dimension(R.dimen.checklist_jump_size);
    int margin = dimension(R.dimen.checklist_jump_margin);
    var layoutParams = new LayoutParams(size, size, Gravity.BOTTOM
        | Gravity.END);
    layoutParams.setMargins(margin, margin, margin, margin);
    addView(jumpButton, layoutParams);
  }

  private int dimension(int id) {
    return getResources().getDimensionPixelSize(id);
  }

  public void attachTo(RecyclerView list, LinearLayoutManager layoutManager) {
    this.list = list;
    this.layoutManager = layoutManager;
    list.addOnScrollListener(new RecyclerView.OnScrollListener() {
      @Override
      public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
        if (dy != 0) {
          show(dy > 0);
        } else if (active) {
          invalidate();
        }
      }
    });
  }

  private void show(boolean scrollingDown) {
    if (layoutManager.getItemCount() < MIN_SCREENS * layoutManager.getChildCount()) {
      return;
    }
    setJumpsToEnd(!isAtEnd() && (scrollingDown || isAtStart()));
    if (!active) {
      active = true;
      jumpButton.setVisibility(VISIBLE);
      animate().alpha(1).setDuration(FADE_MILLIS).withEndAction(null);
    }
    invalidate();
    hideLater();
  }

  private void setJumpsToEnd(boolean toEnd) {
    jumpsToEnd = toEnd;
    jumpButton.setRotation(toEnd ? 0 : 180);
    jumpButton.setContentDescription(getContext().getString(
        toEnd ? R.string.checklist_jump_to_end : R.string.checklist_jump_to_start));
  }

  private void hideLater() {
    removeCallbacks(hide);
    if (!dragging) {
      postDelayed(hide, HIDE_DELAY_MILLIS);
    }
  }

  private void hide() {
    active = false;
    animate().alpha(0).setDuration(FADE_MILLIS)
        .withEndAction(() -> jumpButton.setVisibility(GONE));
  }

  @Override
  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    removeCallbacks(hide);
  }

  private void jump() {
    list.stopScroll();
    if (jumpsToEnd) {
      layoutManager.scrollToPosition(layoutManager.getItemCount() - 1);
    } else {
      layoutManager.scrollToPositionWithOffset(0, 0);
    }
    setJumpsToEnd(!jumpsToEnd);
    hideLater();
  }

  // The list's own canScrollVertically() only estimates this when row heights differ
  private boolean isAtEnd() {
    int last = layoutManager.getItemCount() - 1;
    View view = layoutManager.findViewByPosition(last);
    return view != null && view.getBottom() <= list.getHeight();
  }

  private boolean isAtStart() {
    View view = layoutManager.findViewByPosition(0);
    return view != null && view.getTop() >= 0;
  }

  /** @return 0 at the start of the list, 1 at the end */
  private float getProgress() {
    if (isAtEnd()) {
      return 1;
    }
    View first = layoutManager.getChildAt(0);
    int scrollable = scrollableRows();
    if (first == null || scrollable <= 0) {
      return 0;
    }
    float hidden = first.getHeight() == 0 ? 0 : -first.getTop() / (float) first.getHeight();
    return Math.min(1, (layoutManager.getPosition(first) + hidden) / scrollable);
  }

  private int scrollableRows() {
    return layoutManager.getItemCount() - layoutManager.getChildCount();
  }

  private void scrollTo(float progress) {
    list.stopScroll();
    if (progress >= 1) {
      layoutManager.scrollToPosition(layoutManager.getItemCount() - 1);
      return;
    }
    float row = progress * scrollableRows();
    View sample = layoutManager.getChildAt(layoutManager.getChildCount() / 2);
    int rowHeight = sample == null ? 0 : sample.getHeight();
    layoutManager.scrollToPositionWithOffset((int) row, -(int) ((row - (int) row) * rowHeight));
  }

  private float thumbTop() {
    return (dragging ? draggedTo : getProgress()) * (getHeight() - thumbHeight);
  }

  @Override
  protected void dispatchDraw(@NonNull Canvas canvas) {
    if (list != null && scrollableRows() > 0) {
      float top = thumbTop();
      float left = getWidth() - thumbWidth;
      canvas.drawRoundRect(left, top, getWidth(), top + thumbHeight, thumbWidth / 2f,
          thumbWidth / 2f, paint);
    }
    super.dispatchDraw(canvas);
  }

  @SuppressLint("ClickableViewAccessibility")
  @Override
  public boolean onTouchEvent(MotionEvent event) {
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        float top = thumbTop();
        if (!active || event.getX() < getWidth() - touchWidth || event.getY() < top
            || event.getY() > top + thumbHeight) {
          return false;
        }
        grabbedAt = event.getY() - top;
        draggedTo = getProgress();
        dragging = true;
        getParent().requestDisallowInterceptTouchEvent(true);
        hideLater();
        return true;
      case MotionEvent.ACTION_MOVE:
        draggedTo = Math.max(0, Math.min(1,
            (event.getY() - grabbedAt) / (getHeight() - thumbHeight)));
        scrollTo(draggedTo);
        invalidate();
        return true;
      default:
        dragging = false;
        hideLater();
        return true;
    }
  }
}
