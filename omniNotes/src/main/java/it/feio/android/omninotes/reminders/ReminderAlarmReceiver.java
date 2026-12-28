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
package it.feio.android.omninotes.reminders;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.helpers.IntentHelper;
import it.feio.android.omninotes.helpers.LogDelegate;
import it.feio.android.omninotes.models.Note;

/** Stops a ringing reminder: "Done" pressed, or rung long enough. */
public class ReminderAlarmReceiver extends BroadcastReceiver {

  static final String ACTION_DONE = "it.feio.android.omninotes.action.REMINDER_DONE";
  static final String ACTION_QUIET = "it.feio.android.omninotes.action.REMINDER_QUIET";
  static final String EXTRA_NOTE_ID = "reminder_note_id";

  static PendingIntent pendingIntent(Context context, String action, Note note, long due) {
    Intent intent = new Intent(context, ReminderAlarmReceiver.class).setAction(action)
        .putExtra(EXTRA_NOTE_ID, note.get_id())
        .putExtra(ReminderNotification.EXTRA_DUE, due);
    return PendingIntent.getBroadcast(context, IntentHelper.getUniqueRequestCode(note), intent,
        IntentHelper.immutablePendingIntentFlag(PendingIntent.FLAG_UPDATE_CURRENT));
  }

  @Override
  public void onReceive(Context context, Intent intent) {
    long noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1);
    if (ACTION_DONE.equals(intent.getAction())) {
      ReminderNotification.cancel(context, noteId);
    } else if (ACTION_QUIET.equals(intent.getAction())
        && ReminderNotification.isRinging(context, noteId)) {
      Note note = DbHelper.getInstance().getNote(noteId);
      if (note == null) {
        ReminderNotification.cancel(context, noteId);
        return;
      }
      LogDelegate.d("Reminder not acted on, keeping it without sound");
      ReminderNotification.show(context, note,
          intent.getLongExtra(ReminderNotification.EXTRA_DUE, 0),
          ReminderNotification.Style.QUIET);
    }
  }
}
