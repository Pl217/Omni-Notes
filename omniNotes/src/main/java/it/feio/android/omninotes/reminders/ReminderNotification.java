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

import static it.feio.android.omninotes.utils.ConstantsBase.ACTION_POSTPONE;
import static it.feio.android.omninotes.utils.ConstantsBase.ACTION_SNOOZE;
import static it.feio.android.omninotes.utils.ConstantsBase.MIME_TYPE_FILES;
import static it.feio.android.omninotes.utils.ConstantsBase.PREF_SNOOZE_DEFAULT;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.service.notification.StatusBarNotification;
import android.text.Spanned;
import androidx.annotation.Nullable;
import androidx.core.app.AlarmManagerCompat;
import androidx.core.app.NotificationCompat;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SnoozeActivity;
import it.feio.android.omninotes.helpers.IntentHelper;
import it.feio.android.omninotes.helpers.LogDelegate;
import it.feio.android.omninotes.helpers.notifications.NotificationChannels.NotificationChannelNames;
import it.feio.android.omninotes.helpers.notifications.NotificationsHelper;
import it.feio.android.omninotes.models.Attachment;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.utils.BitmapHelper;
import it.feio.android.omninotes.utils.TextHelper;
import java.util.List;

/**
 * Shows a reminder that went off.
 * <p>
 * With strong reminders (the default) it rings like an alarm: on the alarm volume, again and
 * again until acted on, as a banner over the app in use, or as {@link ReminderAlarmActivity}
 * over the lock screen. After {@link #RING_FOR} it turns into a silent notification.
 */
public final class ReminderNotification {

  public static final String PREF_STRONG = "settings_strong_reminders";
  public static final String EXTRA_DUE = "reminder_due";
  public static final long RING_FOR = 5 * 60 * 1000L;

  public enum Style {
    /** Strong reminders turned off: the notification as before */
    PLAIN,
    /** Rings and pops up */
    RINGING,
    /** Stays in the notifications without a sound */
    QUIET
  }

  private ReminderNotification() {
  }

  public static boolean isStrong() {
    return Prefs.getBoolean(PREF_STRONG, true);
  }

  /** Shows a reminder that has just gone off, {@code due} being the time it was set for */
  public static void fire(Context context, Note note, long due) {
    if (isStrong()) {
      show(context, note, due, Style.RINGING);
      scheduleQuieting(context, note, due);
    } else {
      show(context, note, due, Style.PLAIN);
    }
  }

  public static void show(Context context, Note note, long due, Style style) {
    PendingIntent piSnooze = IntentHelper
        .getNotePendingIntent(context, SnoozeActivity.class, ACTION_SNOOZE, note);
    PendingIntent piPostpone = IntentHelper
        .getNotePendingIntent(context, SnoozeActivity.class, ACTION_POSTPONE, note);
    PendingIntent notifyIntent = IntentHelper
        .getNotePendingIntent(context, SnoozeActivity.class, null, note);

    Spanned[] titleAndContent = TextHelper.parseTitleAndContent(context, note);
    String title = TextHelper.getAlternativeTitle(context, note, titleAndContent[0]);
    String text = titleAndContent[1].toString();

    boolean ringing = style == Style.RINGING;
    NotificationsHelper helper = new NotificationsHelper(context);
    helper.createNotification(
            ringing ? NotificationChannelNames.REMINDER_ALARMS : NotificationChannelNames.REMINDERS,
            R.drawable.ic_stat_notification, title, notifyIntent, ringing)
        .setLedActive().setMessage(text);

    List<Attachment> attachments = note.getAttachmentsList();
    if (!attachments.isEmpty() && !attachments.get(0).getMime_type().equals(MIME_TYPE_FILES)) {
      Bitmap icon = BitmapHelper.getBitmapFromAttachment(context, attachments.get(0), 128, 128);
      helper.setLargeIcon(icon);
    }

    NotificationCompat.Builder builder = helper.getBuilder();
    if (ringing) {
      builder.addAction(0, context.getString(R.string.reminder_done),
          ReminderAlarmReceiver.pendingIntent(context, ReminderAlarmReceiver.ACTION_DONE, note,
              due));
    }
    builder.addAction(R.drawable.ic_material_reminder_time_light, snoozeLabel(context), piSnooze)
        .addAction(R.drawable.ic_remind_later_light,
            TextHelper.capitalize(context.getString(R.string.add_reminder)), piPostpone);

    String late = lateText(context, due, System.currentTimeMillis());
    if (late != null) {
      builder.setSubText(late);
    }

    int flags = 0;
    switch (style) {
      case RINGING:
        builder.setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(ReminderAlarmActivity.pendingIntent(context, note, due), true)
            // Used before Android 8 only, later the channel decides
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioManager.STREAM_ALARM)
            .setVibrate(NotificationsHelper.ALARM_VIBRATION);
        flags = Notification.FLAG_INSISTENT;
        break;
      case QUIET:
        builder.setSilent(true);
        break;
      default:
        helper.setRingtone(Prefs.getString("settings_notification_ringtone", null));
        if (Prefs.getBoolean("settings_notification_vibration", true)) {
          helper.setVibration();
        }
    }

    helper.show(note.get_id(), flags);
  }

  public static String snoozeLabel(Context context) {
    return TextHelper.capitalize(context.getString(R.string.snooze)) + ": " + snoozeMinutes() + " "
        + context.getString(R.string.minutes);
  }

  public static int snoozeMinutes() {
    try {
      return Integer.parseInt(
          Prefs.getString("settings_notification_snooze_delay", PREF_SNOOZE_DEFAULT));
    } catch (NumberFormatException e) {
      return Integer.parseInt(PREF_SNOOZE_DEFAULT);
    }
  }

  /** "Late by N min" when the reminder went off a minute or more after its time */
  @Nullable
  public static String lateText(Context context, long due, long now) {
    long minutes = (now - due) / 60_000L;
    return due > 0 && minutes >= 1 ? context.getString(R.string.reminder_late, minutes) : null;
  }

  /** Whether the reminder of this note is still ringing */
  public static boolean isRinging(Context context, long noteId) {
    NotificationManager manager = context.getSystemService(NotificationManager.class);
    String tag = String.valueOf(noteId);
    for (StatusBarNotification shown : manager.getActiveNotifications()) {
      if (tag.equals(shown.getTag()) && shown.getId() == 0
          && (shown.getNotification().flags & Notification.FLAG_INSISTENT) != 0) {
        return true;
      }
    }
    return false;
  }

  public static void cancel(Context context, long noteId) {
    context.getSystemService(NotificationManager.class).cancel(String.valueOf(noteId), 0);
  }

  private static void scheduleQuieting(Context context, Note note, long due) {
    AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
    PendingIntent quiet = ReminderAlarmReceiver.pendingIntent(context,
        ReminderAlarmReceiver.ACTION_QUIET, note, due);
    long at = System.currentTimeMillis() + RING_FOR;
    try {
      AlarmManagerCompat.setExactAndAllowWhileIdle(alarmManager, AlarmManager.RTC_WAKEUP, at,
          quiet);
    } catch (SecurityException e) {
      LogDelegate.w("Exact alarms not allowed, quieting the reminder later");
      AlarmManagerCompat.setAndAllowWhileIdle(alarmManager, AlarmManager.RTC_WAKEUP, at, quiet);
    }
  }

  static Intent noteIntent(Context context, Class<?> target, String action, Note note, long due) {
    return IntentHelper.getNoteIntent(context, target, action, note).putExtra(EXTRA_DUE, due);
  }
}
