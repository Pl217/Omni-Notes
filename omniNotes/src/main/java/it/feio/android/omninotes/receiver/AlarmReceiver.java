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

  @Override
  public void onReceive(Context mContext, Intent intent) {
    // Before anything else, while it still tells what started the app
    boolean appJustStarted = ReminderLog.appJustStarted();
    // The alarm and ReminderHelper.restoreReminders() may arrive together
    synchronized (AlarmReceiver.class) {
      receive(mContext, intent, appJustStarted);
    }
  }

  private void receive(Context mContext, Intent intent, boolean appJustStarted) {
    try {
      if (intent.hasExtra(INTENT_NOTE)) {
        Note note = ParcelableUtil.unmarshall(intent.getExtras().getByteArray(INTENT_NOTE), Note
            .CREATOR);
        long due = note.getAlarm() == null ? 0 : Long.parseLong(note.getAlarm());
        String arrival = arrival(note, due, intent.getBooleanExtra(EXTRA_CATCH_UP, false),
            appJustStarted);
        Note currentNote = reloadNote(note);
        if (currentNote == null || Boolean.TRUE.equals(currentNote.isTrashed())) {
          ReminderLog.add(mContext, arrival + ": not shown, the note is deleted or trashed");
          return;
        }
        if (!Objects.equals(currentNote.getAlarm(), note.getAlarm())) {
          ReminderLog.add(mContext, arrival + ": not shown, the reminder was changed");
          return;
        }
        if (Boolean.TRUE.equals(currentNote.isReminderFired())) {
          ReminderLog.add(mContext, arrival + ": not shown, it was shown already");
          return;
        }
        ReminderNotification.fire(mContext, currentNote, due);
        ReminderLog.add(mContext, arrival + ": shown");
        if (persistFiredState(currentNote, note.getAlarm())) {
          SnoozeActivity.setNextRecurrentReminder(currentNote);
        }
      }
    } catch (Exception e) {
      LogDelegate.e("Error on receiving reminder", e);
    }
  }

  /** "ALARM #12 Doctor due 2026-12-30 19:30:00, 65 s late, app started for it" */
  private static String arrival(Note note, long due, boolean catchUp, boolean appJustStarted) {
    long seconds = (System.currentTimeMillis() - due) / 1000;
    return (catchUp ? "CATCH-UP " : "ALARM ") + ReminderLog.describe(note)
        + " due " + ReminderLog.time(due) + ", "
        + (seconds >= 0 ? seconds + " s late" : -seconds + " s early")
        + (catchUp ? "" : appJustStarted ? ", app started for it" : ", app was running");
  }

  boolean persistFiredState(Note currentNote, String expectedAlarm) {
    return DbHelper.getInstance()
        .updateFiredReminderState(currentNote.get_id(), expectedAlarm, false, true);
  }

  /**
   * Reloads the note the alarm was scheduled for, so that a still queued alarm can't overwrite it
   * with the copy stored when the reminder was set
   */
  private Note reloadNote(Note note) {
    if (note.getCreation() == null) {
      return note;
    }
    return DbHelper.getInstance().getNote(note.getCreation());
  }

}
