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

import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_KEY;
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
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.helpers.notifications.NotificationsHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.receiver.AlarmReceiver;
import it.feio.android.omninotes.receiver.BootCompleteReceiver;
import it.feio.android.omninotes.reminders.ReminderAlarmActivity;
import it.feio.android.omninotes.reminders.ReminderNotification;
import it.feio.android.omninotes.utils.Constants;
import it.feio.android.omninotes.utils.ParcelableUtil;
import it.feio.android.omninotes.utils.ReminderHelper;
import java.time.Duration;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowAlarmManager.ScheduledAlarm;

/**
 * A reminder must go off on time and be hard to miss, without the user allowing anything: like
 * Xiaomi Notes, the screen lights up with the note, without a sound.
 */
public class ReminderScreenTest extends BaseScreenTest {

  private static final long MINUTE = 60_000L;
  /** A reminder this close goes by during the test, whose clock runs in real time */
  private static final long SOON = 1500L;

  private final Context context = RuntimeEnvironment.getApplication();
  private ActivityController<ReminderAlarmActivity> alarmScreen;

  @Before
  public void allowExactAlarms() {
    // Granted at installation from Android 13 on, through USE_EXACT_ALARM
    ShadowAlarmManager.setCanScheduleExactAlarms(true);
  }

  @After
  public void resetPrefs() {
    if (alarmScreen != null) {
      alarmScreen.pause().stop().destroy();
    }
    Prefs.edit().remove(ReminderNotification.PREF_STRONG).apply();
  }

  @Test
  public void strongRemindersAreAlarmClocks() {
    Note note = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    ReminderHelper.addReminder(context, note);

    AlarmManager.AlarmClockInfo clock = alarmManager().getNextAlarmClock();
    assertNotNull("Xiaomi holds other alarms back until the phone is unlocked", clock);
    assertEquals(Long.parseLong(note.getAlarm()), clock.getTriggerTime());
    Intent shown = shadowOf(clock.getShowIntent()).getSavedIntent();
    assertEquals(MainActivity.class.getName(), shown.getComponent().getClassName());
    assertEquals(note.get_id(), (Long) shown.getLongExtra(INTENT_KEY, 0));

    ScheduledAlarm alarm = shadowOf(alarmManager()).peekNextScheduledAlarm();
    assertEquals(AlarmReceiver.class.getName(),
        shadowOf(alarm.operation).getSavedIntent().getComponent().getClassName());

    ReminderHelper.removeReminder(context, note);
    assertNull(alarmManager().getNextAlarmClock());
  }

  @Test
  public void strongRemindersAlsoOpenTheScreenDirectly() {
    Note note = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    ReminderHelper.addReminder(context, note);

    List<ScheduledAlarm> alarms = shadowOf(alarmManager()).getScheduledAlarms();
    assertEquals(2, alarms.size());
    Intent toApp = shadowOf(alarms.get(0).operation).getSavedIntent();
    Intent toScreen = shadowOf(alarms.get(1).operation).getSavedIntent();
    if (!toApp.getComponent().getClassName().equals(AlarmReceiver.class.getName())) {
      Intent swap = toApp;
      toApp = toScreen;
      toScreen = swap;
    }
    assertEquals(AlarmReceiver.class.getName(), toApp.getComponent().getClassName());
    assertEquals(ReminderAlarmActivity.class.getName(), toScreen.getComponent().getClassName());
    assertEquals(ReminderAlarmActivity.ACTION_FROM_ALARM, toScreen.getAction());
    for (ScheduledAlarm alarm : alarms) {
      assertEquals(Long.parseLong(note.getAlarm()), alarm.getTriggerAtMs());
    }

    ReminderHelper.removeReminder(context, note);
    assertTrue("Both are cancelled", shadowOf(alarmManager()).getScheduledAlarms().isEmpty());

    ReminderHelper.addReminder(context, note);
    Prefs.edit().putBoolean(ReminderNotification.PREF_STRONG, false).commit();
    ReminderHelper.addReminder(context, note);
    alarms = shadowOf(alarmManager()).getScheduledAlarms();
    assertEquals("Turning strong reminders off cancels the screen alarm", 1, alarms.size());
    assertEquals(AlarmReceiver.class.getName(),
        shadowOf(alarms.get(0).operation).getSavedIntent().getComponent().getClassName());
  }

  @Test
  public void theScreenAlarmArrivingFirstShowsTheReminderOnce() {
    Note note = noteWithReminder(System.currentTimeMillis() + SOON);
    ReminderHelper.addReminder(context, note);
    Intent toScreen = screenAlarmIntent();
    waitPast(SOON);

    alarmScreen = Robolectric.buildActivity(ReminderAlarmActivity.class, toScreen).setup();
    ReminderAlarmActivity screen = alarmScreen.get();
    assertFalse(screen.isFinishing());
    assertEquals("Doctor", text(screen, R.id.reminder_title));
    Notification shown = shownNotification(note);
    assertNotNull("Still in the notifications", shown);
    assertNull("The screen is open already, so the notification doesn't open another",
        shown.fullScreenIntent);
    assertTrue(DbHelper.getInstance().getNote(note.get_id()).isReminderFired());
    // What turning the phone does: the screen starts again from its saved state
    ActivityController<ReminderAlarmActivity> turned = Robolectric.buildActivity(
        ReminderAlarmActivity.class, toScreen).setup(new Bundle());
    assertFalse("Turning the phone keeps the screen", turned.get().isFinishing());
    turned.pause().stop().destroy();

    notificationManager().cancelAll();
    deliverAlarm(note);
    assertNull("The other alarm doesn't show it again", shownNotification(note));
  }

  @Test
  public void theScreenAlarmArrivingSecondDoesNotOpenAnotherScreen() {
    Note note = noteWithReminder(System.currentTimeMillis() + SOON);
    ReminderHelper.addReminder(context, note);
    Intent toScreen = screenAlarmIntent();
    waitPast(SOON);
    deliverAlarm(note);
    assertNotNull(shownNotification(note).fullScreenIntent);

    alarmScreen = Robolectric.buildActivity(ReminderAlarmActivity.class, toScreen).setup();
    assertTrue(alarmScreen.get().isFinishing());
  }

  @Test
  public void plainRemindersAreExactAlarms() {
    Prefs.edit().putBoolean(ReminderNotification.PREF_STRONG, false).commit();
    Note note = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    ReminderHelper.addReminder(context, note);

    assertNull("No alarm clock for plain reminders", alarmManager().getNextAlarmClock());
    ScheduledAlarm alarm = shadowOf(alarmManager()).peekNextScheduledAlarm();
    assertNotNull(alarm);
    assertEquals(AlarmManager.RTC_WAKEUP, alarm.getType());
    assertEquals(Long.parseLong(note.getAlarm()), alarm.getTriggerAtMs());
    assertTrue(alarm.isAllowWhileIdle());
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
  public void strongReminderLightsTheScreenUpWithoutASound() {
    Note note = fire(5);

    Notification shown = shownNotification(note);
    assertNotNull(shown);
    assertNotNull("Shows over the lock screen", shown.fullScreenIntent);
    assertEquals(Notification.CATEGORY_REMINDER, shown.category);
    assertEquals(0, shown.flags & Notification.FLAG_INSISTENT);
    assertEquals("Can be swiped away", 0, shown.flags & Notification.FLAG_ONGOING_EVENT);
    assertEquals("Late by 5 min", shown.extras.getString(Notification.EXTRA_SUB_TEXT));

    NotificationChannel channel = notificationManager().getNotificationChannel(
        shown.getChannelId());
    assertEquals("Pops up over the app in use", NotificationManager.IMPORTANCE_HIGH,
        channel.getImportance());
    assertNull("No sound", channel.getSound());
    assertFalse(channel.shouldVibrate());
  }

  @Test
  public void theRingingChannelOf6_5_2_9IsRemoved() {
    String old = Constants.CHANNEL_REMINDERS_ID + "_alarms";
    notificationManager().createNotificationChannel(
        new NotificationChannel(old, "Strong reminders", NotificationManager.IMPORTANCE_HIGH));

    new NotificationsHelper(context).initNotificationChannels();

    assertNull(notificationManager().getNotificationChannel(old));
  }

  @Test
  public void reminderOnTimeDoesNotSayLate() {
    Note note = fire(0);
    assertNull(shownNotification(note).extras.getString(Notification.EXTRA_SUB_TEXT));
  }

  @Test
  public void plainNotificationWithStrongRemindersOff() {
    Prefs.edit().putBoolean(ReminderNotification.PREF_STRONG, false).commit();
    Note note = fire(0);

    Notification shown = shownNotification(note);
    assertNotNull(shown);
    assertNull(shown.fullScreenIntent);
    assertEquals(NotificationManager.IMPORTANCE_DEFAULT, notificationManager()
        .getNotificationChannel(shown.getChannelId()).getImportance());
  }

  @Test
  public void lockScreenShowsTheNoteAtTheBottom() throws Exception {
    Note note = fire(3);
    openAlarmScreen(note);
    ReminderAlarmActivity screen = alarmScreen.get();

    assertTrue(shadowOf(screen).getShowWhenLocked());
    assertTrue(shadowOf(screen).getTurnScreenOn());
    WindowManager.LayoutParams window = screen.getWindow().getAttributes();
    assertEquals(Gravity.BOTTOM, window.gravity & Gravity.VERTICAL_GRAVITY_MASK);
    assertEquals(WindowManager.LayoutParams.MATCH_PARENT, window.width);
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
  public void screenStaysOnForThreeMinutesThenLocksAsUsual() {
    Note note = fire(0);
    openAlarmScreen(note);

    assertTrue(keepsScreenOn());
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(170));
    assertTrue(keepsScreenOn());
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(20));
    assertFalse(keepsScreenOn());
    assertFalse("Still there when the phone wakes", alarmScreen.get().isFinishing());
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
  public void backKeepsTheReminderInTheNotifications() {
    Note note = fire(0);
    openAlarmScreen(note);

    alarmScreen.get().getOnBackPressedDispatcher().onBackPressed();

    assertTrue(alarmScreen.get().isFinishing());
    assertNotNull(shownNotification(note));
  }

  @Test
  public void openingTheAppShowsMissedRemindersAndSetsTheOthersAgain() {
    // The alarms of an app that was stopped are gone
    Note missed = noteWithReminder(System.currentTimeMillis() - 10 * MINUTE);
    Note tooOld = noteWithReminder(System.currentTimeMillis() - 25 * 60 * MINUTE);
    Note coming = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    assertNull(alarmManager().getNextAlarmClock());

    openApp();

    waitUntil("the missed reminder is shown", () -> shownNotification(missed) != null);
    assertEquals("Late by 10 min",
        shownNotification(missed).extras.getString(Notification.EXTRA_SUB_TEXT));
    assertNull("Too old to bring up", shownNotification(tooOld));
    assertNull(shownNotification(coming));
    waitUntil("the coming reminder is set", () -> alarmManager().getNextAlarmClock() != null);
    assertEquals(Long.parseLong(coming.getAlarm()),
        alarmManager().getNextAlarmClock().getTriggerTime());
  }

  @Test
  public void aMissedReminderIsShownOnce() {
    Note missed = noteWithReminder(System.currentTimeMillis() - 10 * MINUTE);
    ReminderHelper.restoreReminders(context, "the app opened");
    assertNotNull(shownNotification(missed));
    notificationManager().cancelAll();

    // The alarm arriving late, or the app opening again
    ReminderHelper.restoreReminders(context, "the app opened");
    deliverAlarm(missed);

    assertNull(shownNotification(missed));
  }

  private boolean keepsScreenOn() {
    return (alarmScreen.get().getWindow().getAttributes().flags
        & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
  }

  private static void waitPast(long ahead) {
    try {
      Thread.sleep(ahead + 200);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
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
    deliverAlarm(note);
    return note;
  }

  private void deliverAlarm(Note note) {
    Intent intent = new Intent(context, AlarmReceiver.class)
        .putExtra(INTENT_NOTE, ParcelableUtil.marshall(note));
    new AlarmReceiver().onReceive(context, intent);
  }

  /** What the second alarm of a strong reminder opens */
  private Intent screenAlarmIntent() {
    for (ScheduledAlarm alarm : shadowOf(alarmManager()).getScheduledAlarms()) {
      Intent intent = shadowOf(alarm.operation).getSavedIntent();
      if (ReminderAlarmActivity.ACTION_FROM_ALARM.equals(intent.getAction())) {
        return intent;
      }
    }
    throw new AssertionError("No alarm opens the reminder screen");
  }

  private void openAlarmScreen(Note note) {
    PendingIntent fullScreen = shownNotification(note).fullScreenIntent;
    Intent intent = shadowOf(fullScreen).getSavedIntent();
    assertEquals(ReminderAlarmActivity.class.getName(), intent.getComponent().getClassName());
    alarmScreen = Robolectric.buildActivity(ReminderAlarmActivity.class, intent).setup();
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
