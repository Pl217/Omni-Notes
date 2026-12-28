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
package it.feio.android.omninotes.screens;

import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_NOTE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.AudioAttributes;
import android.view.View;
import android.widget.TextView;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.receiver.AlarmReceiver;
import it.feio.android.omninotes.receiver.BootCompleteReceiver;
import it.feio.android.omninotes.reminders.ReminderAlarmActivity;
import it.feio.android.omninotes.reminders.ReminderAlarmReceiver;
import it.feio.android.omninotes.reminders.ReminderNotification;
import it.feio.android.omninotes.utils.ParcelableUtil;
import it.feio.android.omninotes.utils.ReminderHelper;
import java.util.List;
import org.junit.After;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm;

/** A reminder must go off on time and be hard to miss, without the user allowing anything. */
public class ReminderScreenTest extends BaseScreenTest {

  private static final long MINUTE = 60_000L;

  private final Context context = RuntimeEnvironment.getApplication();
  private ActivityController<ReminderAlarmActivity> alarmScreen;

  @After
  public void resetPrefs() {
    if (alarmScreen != null) {
      alarmScreen.pause().stop().destroy();
    }
    Prefs.edit().remove(ReminderNotification.PREF_STRONG).apply();
  }

  @Test
  public void remindersGoOffWhileThePhoneIsIdle() {
    // Granted at installation from Android 13 on, through USE_EXACT_ALARM
    ShadowAlarmManager.setCanScheduleExactAlarms(true);
    Note note = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    ReminderHelper.addReminder(context, note);

    ScheduledAlarm alarm = shadowOf(alarmManager()).peekNextScheduledAlarm();
    assertNotNull(alarm);
    assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType());
    assertEquals(Long.parseLong(note.getAlarm()), alarm.getTriggerAtMs());
    assertTrue("Exact alarms that wait for the phone to wake up arrive late",
        alarm.isAllowWhileIdle());
  }

  @Test
  public void remindersAreSetAgainAfterUpdatesAndTimeChanges() {
    for (String action : List.of(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) {
      Intent intent = new Intent(action).setPackage(context.getPackageName());
      List<ResolveInfo> receivers = context.getPackageManager().queryBroadcastReceivers(intent, 0);
      assertTrue(action + " must reach the receiver", receivers.stream().anyMatch(
          r -> r.activityInfo.name.equals(BootCompleteReceiver.class.getName())));
    }
  }

  @Test
  public void reminderRingsLikeAnAlarm() {
    Note note = fire(5);

    Notification shown = shownNotification(note);
    assertNotNull(shown);
    assertTrue("Rings until acted on", (shown.flags & Notification.FLAG_INSISTENT) != 0);
    assertTrue((shown.flags & Notification.FLAG_ONGOING_EVENT) != 0);
    assertNotNull("Shows over the lock screen", shown.fullScreenIntent);
    assertEquals(Notification.CATEGORY_ALARM, shown.category);
    assertEquals("Late by 5 min", shown.extras.getString(Notification.EXTRA_SUB_TEXT));
    assertEquals(context.getString(R.string.reminder_done), shown.actions[0].title.toString());

    NotificationChannel channel = notificationManager().getNotificationChannel(
        shown.getChannelId());
    assertEquals("Pops up over the app in use", NotificationManager.IMPORTANCE_HIGH,
        channel.getImportance());
    assertEquals("Rings even with the ringer silenced", AudioAttributes.USAGE_ALARM,
        channel.getAudioAttributes().getUsage());
    assertTrue(channel.shouldVibrate());
  }

  @Test
  public void reminderOnTimeDoesNotSayLate() {
    Note note = fire(0);
    assertNull(shownNotification(note).extras.getString(Notification.EXTRA_SUB_TEXT));
  }

  @Test
  public void plainNotificationWithStrongRemindersOff() {
    Prefs.edit().putBoolean(ReminderNotification.PREF_STRONG, false).apply();
    Note note = fire(0);

    Notification shown = shownNotification(note);
    assertNotNull(shown);
    assertEquals(0, shown.flags & Notification.FLAG_INSISTENT);
    assertNull(shown.fullScreenIntent);
    assertEquals(NotificationManager.IMPORTANCE_DEFAULT, notificationManager()
        .getNotificationChannel(shown.getChannelId()).getImportance());
    assertNull("Nothing to quiet", shadowOf(alarmManager()).peekNextScheduledAlarm());
  }

  @Test
  public void ringingStopsAfterFiveMinutesButTheReminderStays() {
    Note note = fire(0);
    ScheduledAlarm quieting = shadowOf(alarmManager()).peekNextScheduledAlarm();
    assertNotNull(quieting);
    long ringFor = quieting.getTriggerAtMs() - System.currentTimeMillis();
    assertTrue("About 5 minutes: " + ringFor, ringFor > 4 * MINUTE && ringFor <= 5 * MINUTE);

    deliver(quieting.operation);

    Notification shown = shownNotification(note);
    assertNotNull("Still in the notifications", shown);
    assertEquals(0, shown.flags & Notification.FLAG_INSISTENT);
    assertNull(shown.fullScreenIntent);
    assertNotNull(shown.contentIntent);
  }

  @Test
  public void doneStopsTheReminderForGood() {
    Note note = fire(0);
    ScheduledAlarm quieting = shadowOf(alarmManager()).peekNextScheduledAlarm();

    deliver(shownNotification(note).actions[0].actionIntent);
    assertNull(shownNotification(note));

    deliver(quieting.operation);
    assertNull("Quieting must not bring it back", shownNotification(note));
  }

  @Test
  public void lockScreenAlarmShowsTheNote() throws Exception {
    Note note = fire(3);
    openAlarmScreen(note);
    ReminderAlarmActivity screen = alarmScreen.get();

    assertTrue(shadowOf(screen).getShowWhenLocked());
    assertTrue(shadowOf(screen).getTurnScreenOn());
    assertEquals("Doctor", text(screen, R.id.reminder_title));
    assertEquals("Bring the papers", text(screen, R.id.reminder_text));
    assertEquals("Late by 3 min", text(screen, R.id.reminder_late));
    assertEquals(View.VISIBLE, screen.findViewById(R.id.reminder_late).getVisibility());
    screenshot(screen.getWindow().getDecorView(), "reminder_alarm");

    screen.findViewById(R.id.reminder_done).performClick();
    assertTrue(screen.isFinishing());
    assertNull(shownNotification(note));
  }

  @Test
  public void snoozeFromTheLockScreen() {
    Note note = fire(0);
    openAlarmScreen(note);
    long before = System.currentTimeMillis();

    alarmScreen.get().findViewById(R.id.reminder_snooze).performClick();

    assertTrue(alarmScreen.get().isFinishing());
    assertNull(shownNotification(note));
    waitUntil("the snoozed reminder is saved", () -> {
      String alarm = DbHelper.getInstance().getNote(note.get_id()).getAlarm();
      return alarm != null && Long.parseLong(alarm) >= before + 10 * MINUTE;
    });
  }

  @Test
  public void backKeepsTheReminderWithoutSound() {
    Note note = fire(0);
    openAlarmScreen(note);

    alarmScreen.get().getOnBackPressedDispatcher().onBackPressed();

    assertTrue(alarmScreen.get().isFinishing());
    Notification shown = shownNotification(note);
    assertNotNull(shown);
    assertEquals(0, shown.flags & Notification.FLAG_INSISTENT);
  }

  private Note noteWithReminder(long due) {
    Note note = new Note();
    note.setTitle("Doctor");
    note.setContent("Bring the papers");
    note.setAlarm(due);
    save(note);
    return DbHelper.getInstance().getNote(note.get_id());
  }

  /** Lets the reminder of a new note go off, {@code minutesLate} after its time */
  private Note fire(int minutesLate) {
    Note note = noteWithReminder(System.currentTimeMillis() - minutesLate * MINUTE - 1000);
    Intent intent = new Intent(context, AlarmReceiver.class)
        .putExtra(INTENT_NOTE, ParcelableUtil.marshall(note));
    new AlarmReceiver().onReceive(context, intent);
    return note;
  }

  private void openAlarmScreen(Note note) {
    PendingIntent fullScreen = shownNotification(note).fullScreenIntent;
    Intent intent = shadowOf(fullScreen).getSavedIntent();
    assertEquals(ReminderAlarmActivity.class.getName(), intent.getComponent().getClassName());
    alarmScreen = Robolectric.buildActivity(ReminderAlarmActivity.class, intent).setup();
  }

  private void deliver(PendingIntent pendingIntent) {
    Intent intent = shadowOf(pendingIntent).getSavedIntent();
    assertEquals(ReminderAlarmReceiver.class.getName(), intent.getComponent().getClassName());
    new ReminderAlarmReceiver().onReceive(context, intent);
  }

  private Notification shownNotification(Note note) {
    return shadowOf(notificationManager()).getNotification(String.valueOf(note.get_id()), 0);
  }

  private static String text(ReminderAlarmActivity screen, int id) {
    return ((TextView) screen.findViewById(id)).getText().toString();
  }

  private NotificationManager notificationManager() {
    return context.getSystemService(NotificationManager.class);
  }

  private AlarmManager alarmManager() {
    return context.getSystemService(AlarmManager.class);
  }
}
