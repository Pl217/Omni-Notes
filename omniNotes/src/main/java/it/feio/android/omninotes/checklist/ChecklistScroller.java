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
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.R;

/**
 * Appears while scrolling a list: a scrollbar that can be dragged and, if the list is long, a
 * button that jumps to the end, or back to the start after scrolling up for a while.
 */
public class ChecklistScroller extends FrameLayout {

  private static final int HIDE_DELAY_MILLIS = 1500;
  private static final int FADE_MILLIS = 150;
  private static final int TURN_MILLIS = 250;
  private static final int HALF_TURN = 180;
  /** Shorter lists are quicker to scroll by hand. */
  private static final int MIN_SCREENS_FOR_BUTTON = 5;
  /** Part of the screen to scroll the other way before the button turns around. */
  private static final float SCREENS_BEFORE_TURNING = 1 / 3f;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int touchWidth = dimension(R.dimen.checklist_scrollbar_touch_width);
  private final int thumbWidth = dimension(R.dimen.checklist_scrollbar_width);
  private final int minThumbHeight = dimension(R.dimen.checklist_scrollbar_min_height);
  private final ImageView jumpButton;
  private final Runnable hide = this::hide;
  private RecyclerView list;
  private LinearLayoutManager layoutManager;
  private RowHeights rows;
  private int contentHeight;
  private int scrolled;
  private boolean active;
  private boolean dragging;
  private boolean jumpsToEnd = true;
  /** Distance scrolled in the direction the button does not lead to. */
  private int scrolledAway;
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
    describeButton();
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
        if (rows == null) {
          return;
        }
        if (dy != 0) {
          measureContent();
          show(dy);
        } else if (active) {
          measureContent();
          invalidate();
        }
      }
    });
  }

  /** @param rows heights of what the list shows now, or null if it shows nothing */
  void setRows(@Nullable RowHeights rows) {
    this.rows = rows;
    contentHeight = 0;
    scrolled = 0;
  }

  private void measureContent() {
    rows.update();
    int first = layoutManager.findFirstVisibleItemPosition();
    View firstView = layoutManager.findViewByPosition(first);
    contentHeight = 0;
    for (int i = 0; i < layoutManager.getItemCount(); i++) {
      if (i == first && firstView != null) {
        scrolled = contentHeight - firstView.getTop();
      }
      contentHeight += rows.get(i);
    }
  }

  private void show(int distance) {
    if (scrollableHeight() <= 0) {
      return;
    }
    turnButton(distance);
    if (!active) {
      active = true;
      jumpButton.setVisibility(
          contentHeight < MIN_SCREENS_FOR_BUTTON * list.getHeight() ? GONE : VISIBLE);
      animate().alpha(1).setDuration(FADE_MILLIS).withEndAction(null);
    }
    invalidate();
    hideLater();
  }

  /** Scrolling back a little, for example to read a line again, leaves the button as it is. */
  private void turnButton(int distance) {
    boolean down = distance > 0;
    scrolledAway = down == jumpsToEnd ? 0 : scrolledAway + Math.abs(distance);
    if (isAtEnd()) {
      setJumpsToEnd(false);
    } else if (isAtStart()) {
      setJumpsToEnd(true);
    } else if (!active || scrolledAway > SCREENS_BEFORE_TURNING * list.getHeight()) {
      setJumpsToEnd(down);
    }
  }

  private void setJumpsToEnd(boolean toEnd) {
    if (toEnd == jumpsToEnd) {
      return;
    }
    jumpsToEnd = toEnd;
    scrolledAway = 0;
    describeButton();
    int rotation = toEnd ? 0 : HALF_TURN;
    jumpButton.animate().cancel();
    if (active) {
      jumpButton.animate().rotation(rotation).setDuration(TURN_MILLIS);
    } else {
      jumpButton.setRotation(rotation);
    }
  }

  private void describeButton() {
    jumpButton.setContentDescription(getContext().getString(
        jumpsToEnd ? R.string.checklist_jump_to_end : R.string.checklist_jump_to_start));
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
    int scrollable = scrollableHeight();
    return scrollable <= 0 ? 0 : Math.max(0, Math.min(1, scrolled / (float) scrollable));
  }

  private int scrollableHeight() {
    return contentHeight - list.getHeight();
  }

  private void scrollTo(float progress) {
    list.stopScroll();
    if (progress >= 1) {
      layoutManager.scrollToPosition(layoutManager.getItemCount() - 1);
      return;
    }
    int row = 0;
    int hidden = Math.round(progress * scrollableHeight());
    while (row < layoutManager.getItemCount() - 1 && hidden >= rows.get(row)) {
      hidden -= rows.get(row);
      row++;
    }
    layoutManager.scrollToPositionWithOffset(row, -hidden);
  }

  /** Shows which part of the list is on screen, but stays long enough to grab. */
  private float thumbHeight() {
    if (contentHeight <= 0) {
      return minThumbHeight;
    }
    return Math.max(minThumbHeight, getHeight() * (list.getHeight() / (float) contentHeight));
  }

  private float thumbTop() {
    return (dragging ? draggedTo : getProgress()) * (getHeight() - thumbHeight());
  }

  @Override
  protected void dispatchDraw(@NonNull Canvas canvas) {
    if (rows != null && scrollableHeight() > 0) {
      float top = thumbTop();
      float left = getWidth() - thumbWidth;
      canvas.drawRoundRect(left, top, getWidth(), top + thumbHeight(), thumbWidth / 2f,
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
            || event.getY() > top + thumbHeight()) {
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
            (event.getY() - grabbedAt) / (getHeight() - thumbHeight())));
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
