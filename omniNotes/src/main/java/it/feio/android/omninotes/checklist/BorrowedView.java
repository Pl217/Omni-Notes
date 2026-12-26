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

import android.view.View;
import android.view.ViewGroup;

/** A view shown inside the list for a while. Remembers where it was taken from. */
class BorrowedView {

  private final View view;
  private final ViewGroup owner;
  private final int index;
  private final ViewGroup.LayoutParams layoutParams;

  BorrowedView(View view) {
    this.view = view;
    owner = (ViewGroup) view.getParent();
    index = owner.indexOfChild(view);
    layoutParams = view.getLayoutParams();
    owner.removeView(view);
  }

  ViewGroup getOwner() {
    return owner;
  }

  void moveTo(ViewGroup parent) {
    if (view.getParent() != parent) {
      detach();
      parent.addView(view);
    }
  }

  void giveBack() {
    detach();
    owner.addView(view, Math.min(index, owner.getChildCount()), layoutParams);
  }

  private void detach() {
    if (view.getParent() != null) {
      ((ViewGroup) view.getParent()).removeView(view);
    }
  }
}
