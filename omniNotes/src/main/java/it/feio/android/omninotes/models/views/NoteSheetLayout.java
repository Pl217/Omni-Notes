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

package it.feio.android.omninotes.models.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;

/**
 * Holds the screen of a note and can open it like the original app: a sheet grows from the tapped
 * card over the whole screen, and then fades to show the note. It is only ever drawn here and
 * never in the list, which is shown again as it is when going back early.
 */
public class NoteSheetLayout extends FrameLayout {

  public static final int GROW_MILLIS = 110;
  public static final int FADE_MILLIS = 400;

  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF sheet = new RectF();
  private Rect from;
  private int color;
  private int elapsed;
  private ValueAnimator animator;

  public NoteSheetLayout(View note) {
    this(note.getContext());
    addView(note, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
  }

  private NoteSheetLayout(Context context) {
    super(context);
  }

  /** @param from place of the tapped view, relative to this one */
  public void open(Rect from, int color) {
    this.from = from;
    this.color = color;
    elapsed = 0;
    animator = ValueAnimator.ofInt(0, GROW_MILLIS + FADE_MILLIS);
    animator.setDuration(GROW_MILLIS + FADE_MILLIS);
    animator.setInterpolator(new LinearInterpolator());
    animator.addUpdateListener(animation -> {
      elapsed = (int) animation.getAnimatedValue();
      invalidate();
    });
    animator.start();
    invalidate();
  }

  /** Leaves the sheet as it is, for a note that is closed before it has fully opened. */
  public void stop() {
    if (animator != null) {
      animator.cancel();
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    stop();
  }

  @Override
  protected void dispatchDraw(@NonNull Canvas canvas) {
    if (from == null || elapsed >= GROW_MILLIS) {
      super.dispatchDraw(canvas);
    }
    if (from != null && elapsed < GROW_MILLIS + FADE_MILLIS) {
      placeSheet();
      paint.setColor(color);
      paint.setAlpha(Math.round(255 * sheetAlpha()));
      canvas.drawRect(sheet, paint);
    }
  }

  private void placeSheet() {
    float left = 1 - Math.min(1, elapsed / (float) GROW_MILLIS);
    float grown = 1 - left * left;
    // Has the shape of the screen from the start, so it can be higher than the card
    float smallest = Math.max(from.width() / (float) getWidth(),
        from.height() / (float) getHeight());
    float scale = smallest + (1 - smallest) * grown;
    float x = from.exactCenterX() + (getWidth() / 2f - from.exactCenterX()) * grown;
    float y = from.exactCenterY() + (getHeight() / 2f - from.exactCenterY()) * grown;
    float halfWidth = getWidth() * scale / 2;
    float halfHeight = getHeight() * scale / 2;
    sheet.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight);
  }

  private float sheetAlpha() {
    float faded = Math.max(0, elapsed - GROW_MILLIS) / (float) FADE_MILLIS;
    return 1 - faded * faded;
  }
}
