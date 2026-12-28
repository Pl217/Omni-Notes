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

import static it.feio.android.omninotes.utils.ConstantsBase.PREF_COLORS_APP_DEFAULT;

import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.models.views.NoteSheetLayout;

/**
 * Opens and closes notes with the look of the original app. A note opened from the list comes out
 * of what was tapped, see {@link NoteSheetLayout}; others, and all that are closed, just fade.
 */
public final class NoteTransition {

  private static final String ORIGIN = "transition_origin";
  private static final String COLOR = "transition_color";

  private NoteTransition() {
  }

  /** @return the part of the tapped view on screen, relative to the container; null if none */
  @Nullable
  public static Rect originOf(View tapped, View container) {
    var origin = new Rect();
    int[] place = new int[2];
    container.getLocationInWindow(place);
    if (!tapped.getGlobalVisibleRect(origin)) {
      return null;
    }
    origin.offset(-place[0], -place[1]);
    return origin;
  }

  /** @param origin from {@link #originOf}, or null if the note was not opened from the list */
  public static void addTo(FragmentTransaction transaction, Bundle arguments, Note note,
      @Nullable Rect origin) {
    arguments.putParcelable(ORIGIN, origin);
    arguments.putInt(COLOR, colorOf(note));
    transaction.setCustomAnimations(R.anim.note_open, R.anim.list_stay,
        R.anim.list_return, R.anim.note_close);
  }

  private static int colorOf(Note note) {
    boolean coloured = !"disabled".equals(
        Prefs.getString("settings_colors_app", PREF_COLORS_APP_DEFAULT));
    return coloured && note.getCategory() != null && note.getCategory().getColor() != null
        ? Integer.parseInt(note.getCategory().getColor()) : Color.WHITE;
  }

  /**
   * To be returned by onCreateAnimation() of the note, whose view has to be a
   * {@link NoteSheetLayout}; null stands for the default.
   */
  @Nullable
  public static Animation create(Fragment noteScreen, boolean enter, int animation) {
    if (!(noteScreen.getView() instanceof NoteSheetLayout sheet)) {
      return null;
    }
    if (!enter) {
      sheet.stop();
      return null;
    }
    Rect origin = noteScreen.requireArguments().getParcelable(ORIGIN);
    if (animation != R.anim.note_open || origin == null) {
      return null;
    }
    sheet.open(origin, noteScreen.requireArguments().getInt(COLOR));
    // Replaces the fade, because the sheet has to be visible from the start
    var visible = new AlphaAnimation(1, 1);
    visible.setDuration(NoteSheetLayout.GROW_MILLIS);
    return visible;
  }
}
