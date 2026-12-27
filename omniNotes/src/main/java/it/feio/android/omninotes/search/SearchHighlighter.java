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

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;
import androidx.core.content.ContextCompat;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.search.SearchedNote.Match;

/** Marks the matches in a text, the current one more strongly. */
class SearchHighlighter {

  private final SearchedNote note;
  private final String term;
  private final int matchColor;
  private final int currentColor;
  private final int textColor;

  SearchHighlighter(Context context, SearchedNote note, String term) {
    this.note = note;
    this.term = term;
    matchColor = ContextCompat.getColor(context, R.color.search_match);
    currentColor = ContextCompat.getColor(context, R.color.search_current_match);
    textColor = ContextCompat.getColor(context, R.color.text_color);
  }

  /** The app's own text views lose highlights, so plain ones get its fonts here. */
  static void setFont(TextView view, String font) {
    view.setTypeface(Typeface.createFromAsset(view.getContext().getAssets(), "fonts/" + font));
  }

  CharSequence highlight(int row, String text) {
    var highlighted = new SpannableString(text == null ? "" : text);
    Match current = note.getCurrent();
    for (int start : SearchMatcher.find(text, term)) {
      boolean isCurrent = current != null && current.row == row && current.start == start;
      int end = start + term.length();
      highlighted.setSpan(new BackgroundColorSpan(isCurrent ? currentColor : matchColor), start,
          end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      // The text of checked items is pale
      highlighted.setSpan(new ForegroundColorSpan(textColor), start, end,
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
    return highlighted;
  }
}
