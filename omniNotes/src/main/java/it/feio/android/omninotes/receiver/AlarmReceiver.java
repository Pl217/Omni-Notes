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
import it.feio.android.omninotes.reminders.ReminderNotification;
import it.feio.android.omninotes.utils.ParcelableUtil;
import java.util.Objects;


public class AlarmReceiver extends BroadcastReceiver {

  @Override
  public void onReceive(Context mContext, Intent intent) {
    // The alarm and ReminderHelper.restoreReminders() may arrive together
    synchronized (AlarmReceiver.class) {
      receive(mContext, intent);
    }
  }

  private void receive(Context mContext, Intent intent) {
    try {
      if (intent.hasExtra(INTENT_NOTE)) {
        Note note = ParcelableUtil.unmarshall(intent.getExtras().getByteArray(INTENT_NOTE), Note
            .CREATOR);
        Note currentNote = reloadNote(note);
        if (currentNote == null || Boolean.TRUE.equals(currentNote.isTrashed())) {
          LogDelegate.d("Reminder fired for a trashed or deleted note, skipping");
          return;
        }
        if (!Objects.equals(currentNote.getAlarm(), note.getAlarm())) {
          LogDelegate.d("Reminder fired for a reminder that was changed or removed, skipping");
          return;
        }
        if (Boolean.TRUE.equals(currentNote.isReminderFired())) {
          LogDelegate.d("Reminder already shown, skipping");
          return;
        }
        ReminderNotification.fire(mContext, currentNote, note.getAlarm() == null ? 0 : Long.parseLong(note.getAlarm()));
        if (persistFiredState(currentNote, note.getAlarm())) {
          SnoozeActivity.setNextRecurrentReminder(currentNote);
        }
      }
    } catch (Exception e) {
      LogDelegate.e("Error on receiving reminder", e);
    }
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
