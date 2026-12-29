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
package it.feio.android.omninotes.utils.date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import androidx.fragment.app.FragmentActivity;
import com.appeaser.sublimepickerlibrary.datepicker.SelectedDate;
import com.appeaser.sublimepickerlibrary.recurrencepicker.SublimeRecurrencePicker.RecurrenceOption;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.models.listeners.OnReminderPickedListener;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowToast;

/**
 * Every way of closing the reminder picker must reach the screen that opened it, since the one
 * behind "Add reminder" is invisible and covers the phone until it closes.
 * <p>
 * The picker itself can't be shown here: Robolectric reports a spinner selection at once, which
 * its recurrence options answer with another selection, without end.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class ReminderPickersTest {

  private final List<String> heard = new ArrayList<>();
  private final OnReminderPickedListener listener = new OnReminderPickedListener() {
    @Override
    public void onReminderPicked(long reminder) {
      heard.add("picked");
    }

    @Override
    public void onRecurrenceReminderPicked(String recurrenceRule) {
      heard.add("recurrence");
    }

    @Override
    public void onReminderPickerCancelled() {
      heard.add("cancelled");
    }
  };

  private final FragmentActivity activity = Robolectric.buildActivity(FragmentActivity.class)
      .setup().get();
  private final SublimePickerFragment.Callback callback =
      new ReminderPickers(activity, listener).callback();

  @Test
  public void cancelButton() {
    callback.onCancelled();
    assertEquals(List.of("cancelled"), heard);
  }

  @Test
  public void backOrATapOutside() {
    SublimePickerFragment picker = new SublimePickerFragment();
    picker.setCallback(callback);

    picker.onCancel(new Dialog(activity));

    assertEquals(List.of("cancelled"), heard);
  }

  @Test
  public void aTimeInThePast() {
    Calendar yesterday = Calendar.getInstance();
    yesterday.add(Calendar.DAY_OF_MONTH, -1);

    callback.onDateTimeRecurrenceSet(new SelectedDate(yesterday), 9, 0,
        RecurrenceOption.DOES_NOT_REPEAT, null);

    assertEquals(List.of("cancelled"), heard);
    assertEquals(activity.getString(R.string.past_reminder_set),
        ShadowToast.getTextOfLatestToast());
  }

  @Test
  public void aTimeAhead() {
    Calendar tomorrow = Calendar.getInstance();
    tomorrow.add(Calendar.DAY_OF_MONTH, 1);

    callback.onDateTimeRecurrenceSet(new SelectedDate(tomorrow), 9, 0,
        RecurrenceOption.DOES_NOT_REPEAT, null);

    assertEquals(List.of("picked", "recurrence"), heard);
    assertTrue(ShadowToast.shownToastCount() == 0);
  }
}
