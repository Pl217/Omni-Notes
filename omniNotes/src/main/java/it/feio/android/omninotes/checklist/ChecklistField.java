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
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import com.neopixl.pixlui.components.edittext.EditText;
import java.util.function.BooleanSupplier;

/** Text of a checklist item. Reports Enter and Backspace, which act on the list and not the text. */
public class ChecklistField extends EditText {

  private BooleanSupplier backspaceListener = () -> false;

  public ChecklistField(Context context, AttributeSet attributes) {
    super(context, attributes);
  }

  /** @param listener returns true if it handled the key, which then does nothing else */
  void setBackspaceListener(BooleanSupplier listener) {
    backspaceListener = listener;
  }

  @Override
  public InputConnection onCreateInputConnection(EditorInfo info) {
    var connection = super.onCreateInputConnection(info);
    // Multi-line fields get a line break key by default instead of the "next" action
    info.imeOptions &= ~EditorInfo.IME_FLAG_NO_ENTER_ACTION;
    return connection == null ? null : new BackspaceCatcher(connection);
  }

  @Override
  public boolean onKeyDown(int keyCode, KeyEvent event) {
    return keyCode == KeyEvent.KEYCODE_DEL && backspaceListener.getAsBoolean()
        || super.onKeyDown(keyCode, event);
  }

  private class BackspaceCatcher extends InputConnectionWrapper {

    private BackspaceCatcher(InputConnection target) {
      super(target, true);
    }

    @Override
    public boolean sendKeyEvent(KeyEvent event) {
      return event.getAction() == KeyEvent.ACTION_DOWN
          && event.getKeyCode() == KeyEvent.KEYCODE_DEL && backspaceListener.getAsBoolean()
          || super.sendKeyEvent(event);
    }

    @Override
    public boolean deleteSurroundingText(int before, int after) {
      return before > 0 && backspaceListener.getAsBoolean()
          || super.deleteSurroundingText(before, after);
    }
  }
}
