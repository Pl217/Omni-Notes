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
package it.feio.android.omninotes.receiver;

import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_NOTE;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import it.feio.android.omninotes.SnoozeActivity;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.helpers.LogDelegate;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.reminders.ReminderLog;
import it.feio.android.omninotes.reminders.ReminderNotification;
import it.feio.android.omninotes.utils.ParcelableUtil;
import java.util.Objects;


public class AlarmReceiver extends BroadcastReceiver {

  /** Set by ReminderHelper.restoreReminders() for a reminder whose alarm never arrived */
  public static final String EXTRA_CATCH_UP = "reminder_catch_up";

  /** The ways a reminder arrives, as the reminder log names them */
  public static final String VIA_RECEIVER = "ALARM";
  public static final String VIA_SCREEN = "ALARM TO SCREEN";
  static final String VIA_CATCH_UP = "CATCH-UP";

  @Override
  public void onReceive(Context mContext, Intent intent) {
    // Before anything else, while it still tells what started the app
    boolean appJustStarted = ReminderLog.appJustStarted();
    try {
      if (intent.hasExtra(INTENT_NOTE)) {
        Note note = ParcelableUtil.unmarshall(intent.getExtras().getByteArray(INTENT_NOTE), Note
            .CREATOR);
        boolean catchUp = intent.getBooleanExtra(EXTRA_CATCH_UP, false);
        deliver(mContext, note, catchUp ? VIA_CATCH_UP : VIA_RECEIVER, appJustStarted, true);
      }
    } catch (Exception e) {
      LogDelegate.e("Error on receiving reminder", e);
    }
  }

  /**
   * Shows the reminder of {@code note} (the copy stored when it was set) unless the note is gone,
   * its reminder changed or it was shown already, as when both alarms of a strong reminder arrive.
   *
   * @param via how it arrived: {@link #VIA_RECEIVER}, {@link #VIA_SCREEN} or catch-up
   * @param fullScreen whether the notification opens the reminder screen
   * @return whether it was shown now
   */
  public static boolean deliver(Context context, Note note, String via, boolean appJustStarted,
      boolean fullScreen) {
    // The alarms and ReminderHelper.restoreReminders() may arrive together
    synchronized (AlarmReceiver.class) {
      long due = note.getAlarm() == null ? 0 : Long.parseLong(note.getAlarm());
      String arrival = arrival(note, due, via, appJustStarted);
      Note currentNote = reloadNote(note);
      if (currentNote == null || Boolean.TRUE.equals(currentNote.isTrashed())) {
        ReminderLog.add(context, arrival + ": not shown, the note is deleted or trashed");
        return false;
      }
      if (!Objects.equals(currentNote.getAlarm(), note.getAlarm())) {
        ReminderLog.add(context, arrival + ": not shown, the reminder was changed");
        return false;
      }
      if (Boolean.TRUE.equals(currentNote.isReminderFired())) {
        ReminderLog.add(context, arrival + ": not shown, it was shown already");
        return false;
      }
      ReminderNotification.fire(context, currentNote, due, fullScreen);
      ReminderLog.add(context, arrival + ": shown");
      if (persistFiredState(currentNote, note.getAlarm())) {
        SnoozeActivity.setNextRecurrentReminder(currentNote);
      }
      return true;
    }
  }

  /** "ALARM #12 Doctor due 2026-12-30 19:30:00, 65 s late, app started for it" */
  private static String arrival(Note note, long due, String via, boolean appJustStarted) {
    long seconds = (System.currentTimeMillis() - due) / 1000;
    return via + " " + ReminderLog.describe(note)
        + " due " + ReminderLog.time(due) + ", "
        + (seconds >= 0 ? seconds + " s late" : -seconds + " s early")
        + (VIA_CATCH_UP.equals(via) ? ""
        : appJustStarted ? ", app started for it" : ", app was running");
  }

  static boolean persistFiredState(Note currentNote, String expectedAlarm) {
    return DbHelper.getInstance()
        .updateFiredReminderState(currentNote.get_id(), expectedAlarm, false, true);
  }

  /**
   * Reloads the note the alarm was scheduled for, so that a still queued alarm can't overwrite it
   * with the copy stored when the reminder was set
   */
  private static Note reloadNote(Note note) {
    if (note.getCreation() == null) {
      return note;
    }
    return DbHelper.getInstance().getNote(note.getCreation());
  }

}
