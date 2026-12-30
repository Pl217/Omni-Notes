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

import static android.app.PendingIntent.FLAG_CANCEL_CURRENT;
import static android.app.PendingIntent.FLAG_NO_CREATE;
import static android.widget.Toast.LENGTH_LONG;
import static it.feio.android.omninotes.helpers.IntentHelper.immutablePendingIntentFlag;
import static it.feio.android.omninotes.utils.ConstantsBase.ACTION_NOTIFICATION_CLICK;
import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_KEY;
import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_NOTE;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.Toast;
import androidx.core.app.AlarmManagerCompat;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.OmniNotes;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.helpers.date.DateHelper;
import it.feio.android.omninotes.helpers.notifications.NotificationsHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.receiver.AlarmReceiver;
import it.feio.android.omninotes.reminders.ReminderAlarmActivity;
import it.feio.android.omninotes.reminders.ReminderLog;
import it.feio.android.omninotes.reminders.ReminderNotification;
import it.feio.android.omninotes.utils.date.DateUtils;
import java.util.Calendar;
import java.util.List;


public class ReminderHelper {

  /** Older missed reminders aren't worth bringing up any more */
  static final long CATCH_UP_WITHIN = 24 * 60 * 60 * 1000L;

  private ReminderHelper() {
    // hides public constructor
  }

  public static void addReminder(Context context, Note note) {
    if (note.getAlarm() != null) {
      addReminder(context, note, Long.parseLong(note.getAlarm()));
    }
  }

  public static void addReminder(Context context, Note note, long reminder) {
    if (DateUtils.isFuture(reminder)) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) { // Android 12 (API 31) and above
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (!alarmManager.canScheduleExactAlarms()) {
          ReminderLog.add(context, "NOT SET " + ReminderLog.describe(note)
              + ", alarms and reminders are not allowed");
          // Only possible on Android 12, where this can still be switched off
          new Handler(context.getMainLooper()).post(() -> Toast.makeText(context,
              R.string.reminders_need_alarms_allowed, LENGTH_LONG).show());
          Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
          intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          context.startActivity(intent);
          return;
        }
      }

      Intent intent = new Intent(context, AlarmReceiver.class);
      intent.putExtra(INTENT_NOTE, ParcelableUtil.marshall(note));
      PendingIntent sender = PendingIntent.getBroadcast(
          context,
          getRequestCode(note),
          intent,
          immutablePendingIntentFlag(PendingIntent.FLAG_CANCEL_CURRENT)
      );

      AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
      boolean strong = ReminderNotification.isStrong();
      if (strong) {
        // The only alarm that Xiaomi's battery saver doesn't hold back until the phone is
        // unlocked, and the one Xiaomi Notes uses
        AlarmManagerCompat.setAlarmClock(am, reminder, openNote(context, note), sender);
        // A second one opening the reminder screen directly, in case Xiaomi refuses to start the
        // app for the first. Whichever arrives first shows the reminder.
        AlarmManagerCompat.setAlarmClock(am, reminder, openNote(context, note),
            ReminderAlarmActivity.alarm(context, note, getRequestCode(note), false));
      } else {
        // Goes off while the phone lies idle (Doze), but some phones hold it back
        AlarmManagerCompat.setExactAndAllowWhileIdle(am, AlarmManager.RTC_WAKEUP, reminder,
            sender);
        cancelScreenAlarm(context, note);
      }
      ReminderLog.add(context, "SET " + ReminderLog.describe(note) + " for "
          + ReminderLog.time(reminder)
          + (strong ? " as two alarm clocks, to the app and to the screen" : " as an exact alarm"));
    }
  }

  /** Where the system's next alarm entry leads */
  private static PendingIntent openNote(Context context, Note note) {
    Intent intent = new Intent(context, MainActivity.class)
        .setAction(ACTION_NOTIFICATION_CLICK)
        .putExtra(INTENT_KEY, note.get_id())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    return PendingIntent.getActivity(context, getRequestCode(note), intent,
        immutablePendingIntentFlag(PendingIntent.FLAG_UPDATE_CURRENT));
  }


  /**
   * Checks if exists any reminder for given note
   */
  public static boolean checkReminder(Context context, Note note) {
    return
        PendingIntent.getBroadcast(context, getRequestCode(note), new Intent(context, AlarmReceiver
            .class), immutablePendingIntentFlag(FLAG_NO_CREATE)) != null;
  }

  static int getRequestCode(Note note) {
    long longCode = note.getCreation() != null ? note.getCreation()
        : Calendar.getInstance().getTimeInMillis() / 1000L;
    return (int) longCode;
  }

  public static void removeReminder(Context context, Note note) {
    if (!TextUtils.isEmpty(note.getAlarm())) {
      AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
      Intent intent = new Intent(context, AlarmReceiver.class);
      PendingIntent p = PendingIntent.getBroadcast(context, getRequestCode(note), intent,
          immutablePendingIntentFlag(0));
      am.cancel(p);
      p.cancel();
      cancelScreenAlarm(context, note);
    }
  }

  /** The second alarm of a strong reminder, see {@link ReminderAlarmActivity#alarm} */
  private static void cancelScreenAlarm(Context context, Note note) {
    PendingIntent screen = ReminderAlarmActivity.alarm(context, note, getRequestCode(note), true);
    if (screen != null) {
      context.getSystemService(AlarmManager.class).cancel(screen);
      screen.cancel();
    }
  }

  /**
   * "next alarm clock: ours, for 2026-12-30 18:30:00, overdue". Android lists alarm clocks until
   * they go off, so an overdue one of ours was held back, while ours gone without the reminder
   * arriving means the app was refused the start.
   */
  static String nextAlarmClock(Context context, long now) {
    AlarmManager.AlarmClockInfo next = context.getSystemService(AlarmManager.class)
        .getNextAlarmClock();
    if (next == null) {
      return "no alarm clock is waiting";
    }
    PendingIntent show = next.getShowIntent();
    boolean ours = show != null && context.getPackageName().equals(show.getCreatorPackage());
    return "next alarm clock: " + (ours ? "ours" : "another app's") + ", for "
        + ReminderLog.time(next.getTriggerTime())
        + (next.getTriggerTime() <= now ? ", overdue" : "");
  }

  /**
   * Removes all pending reminders and clears notifications already shown
   */
  public static void removeAllReminders(Context context) {
    cancelAllReminders(context);
    new NotificationsHelper(context).cancelAll();
  }

  /**
   * Cancels every pending reminder without dismissing notifications already shown
   */
  public static void cancelAllReminders(Context context) {
    for (Note note : DbHelper.getInstance().getAllNotesWithReminder()) {
      removeReminder(context, note);
    }
  }

  /**
   * Schedules a reminder for every note that has one that hasn't been fired yet
   */
  public static void scheduleAllReminders(Context context) {
    for (Note note : DbHelper.getInstance().getNotesWithReminderNotFired()) {
      addReminder(context, note);
    }
  }

  /**
   * Sets every reminder again, and shows those that went by without being shown during the last
   * {@link #CATCH_UP_WITHIN}. Run when the app opens and after the phone starts: stopping the app
   * (as Xiaomi phones do to save battery) or turning the phone off deletes its alarms.
   */
  public static synchronized void restoreReminders(Context context, String after) {
    long now = System.currentTimeMillis();
    // Without the permission (Android 12 only) setting a reminder asks for it, not on every start
    boolean canSchedule = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    List<Note> notes = DbHelper.getInstance().getNotesWithReminderNotFired();
    ReminderLog.add(context, "CHECK after " + after + ", " + notes.size()
        + " reminders not shown yet" + (ReminderLog.appJustStarted() ? ", app started for it"
        : "") + ", " + nextAlarmClock(context, now));
    for (Note note : notes) {
      long due = Long.parseLong(note.getAlarm());
      // Stopping an app (not just swiping it away) deletes its alarms
      String alarm = checkReminder(context, note) ? "the app was not stopped"
          : "the app was stopped, its alarms were gone";
      String reminder = "  " + ReminderLog.describe(note) + " due " + ReminderLog.time(due);
      if (due > now) {
        ReminderLog.add(context, reminder + ": " + alarm);
        if (canSchedule) {
          addReminder(context, note, due);
        }
      } else if (now - due <= CATCH_UP_WITHIN) {
        ReminderLog.add(context, reminder + ": missed, " + alarm);
        new AlarmReceiver().onReceive(context, new Intent(context, AlarmReceiver.class)
            .putExtra(INTENT_NOTE, ParcelableUtil.marshall(note))
            .putExtra(AlarmReceiver.EXTRA_CATCH_UP, true));
      } else {
        ReminderLog.add(context, reminder + ": missed long ago, not shown");
      }
    }
  }

  public static void showReminderMessage(String reminderString) {
    if (reminderString != null) {
      var context = OmniNotes.getAppContext();
      long reminder = Long.parseLong(reminderString);
      if (reminder > Calendar.getInstance().getTimeInMillis()) {
        new Handler(OmniNotes.getAppContext().getMainLooper()).post(() ->
            Toast.makeText(context,
                context.getString(R.string.alarm_set_on) + " " + DateHelper
                    .getDateTimeShort(context, reminder), LENGTH_LONG).show());

        if (!new NotificationsHelper(context).checkNotificationsEnabled(context)) {
          Toast.makeText(context, context.getString(R.string.denied_notifications_permission), LENGTH_LONG).show();
        }
      }
    }
  }

}
