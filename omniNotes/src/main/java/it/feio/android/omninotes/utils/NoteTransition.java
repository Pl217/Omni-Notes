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

package it.feio.android.omninotes.utils;

import android.content.Context;
import android.graphics.PointF;
import android.os.Bundle;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.AnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.ScaleAnimation;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentTransaction;
import it.feio.android.omninotes.R;

/**
 * Lets a note grow out of what was tapped to open it, and shrink back when it is closed. Only the
 * note's own view is animated, which disappears with the note: the list below must stay untouched,
 * because it is shown again as it is when going back before it has faded out.
 */
public final class NoteTransition {

  private static final String ORIGIN = "transition_origin";
  private static final float SMALL = 0.8f;
  private static final float SLIGHTLY_SMALLER = 0.92f;
  private static final int OPEN_MILLIS = 250;

  private NoteTransition() {
  }

  /** @return where the middle of the tapped view is, as parts of the size of the container */
  public static PointF originOf(@Nullable View tapped, View container) {
    if (tapped == null || container.getWidth() == 0 || container.getHeight() == 0) {
      return new PointF(0.5f, 0.5f);
    }
    int[] from = new int[2];
    int[] to = new int[2];
    tapped.getLocationInWindow(from);
    container.getLocationInWindow(to);
    return new PointF(
        part(from[0] + tapped.getWidth() / 2f - to[0], container.getWidth()),
        part(from[1] + tapped.getHeight() / 2f - to[1], container.getHeight()));
  }

  private static float part(float position, int size) {
    return Math.max(0, Math.min(1, position / size));
  }

  public static void addTo(FragmentTransaction transaction, Bundle noteArguments, PointF origin) {
    noteArguments.putParcelable(ORIGIN, origin);
    transaction.setCustomAnimations(R.anim.note_open, R.anim.fade_out_support,
        R.anim.fade_in_support, R.anim.note_close);
  }

  /** To be returned by onCreateAnimation() of the opened note; null stands for the default. */
  @Nullable
  public static Animation create(Context context, int animation, @Nullable Bundle noteArguments) {
    boolean opens = animation == R.anim.note_open;
    PointF origin = noteArguments == null ? null : noteArguments.getParcelable(ORIGIN);
    if (origin == null || !opens && animation != R.anim.note_close) {
      return null;
    }
    var set = (AnimationSet) AnimationUtils.loadAnimation(context, animation);
    var scale = new ScaleAnimation(opens ? SMALL : 1, opens ? 1 : SLIGHTLY_SMALLER,
        opens ? SMALL : 1, opens ? 1 : SLIGHTLY_SMALLER,
        Animation.RELATIVE_TO_SELF, origin.x, Animation.RELATIVE_TO_SELF, origin.y);
    scale.setInterpolator(new DecelerateInterpolator(2));
    scale.setDuration(opens ? OPEN_MILLIS : set.getDuration());
    set.addAnimation(scale);
    return set;
  }
}
