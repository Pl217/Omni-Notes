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
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SettingsActivity;
import it.feio.android.omninotes.SettingsFragment;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.receiver.AlarmReceiver;
import it.feio.android.omninotes.reminders.ReminderLog;
import it.feio.android.omninotes.utils.ParcelableUtil;
import it.feio.android.omninotes.utils.ReminderHelper;
import java.time.Duration;
import java.util.regex.Pattern;
import org.junit.Before;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlarmManager;
import org.robolectric.shadows.ShadowDialog;
import org.robolectric.shadows.ShadowToast;

/**
 * The reminder log must tell what the phone did with each reminder: whether its alarm came, how
 * late, and whether the alarms were still there when the app opened.
 */
public class ReminderLogScreenTest extends BaseScreenTest {

  private static final long MINUTE = 60_000L;
  /** A reminder this close goes by during the test, whose clock runs in real time */
  private static final long SOON = 1500L;

  private final Context context = RuntimeEnvironment.getApplication();

  @Before
  public void emptyLog() {
    ShadowAlarmManager.setCanScheduleExactAlarms(true);
    ReminderLog.clear(context);
  }

  @Test
  public void settingAReminderAndItsAlarmArriving() {
    Note coming = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    ReminderHelper.addReminder(context, coming);
    assertLogged("SET #" + coming.get_id() + " Doctor for "
        + ReminderLog.time(Long.parseLong(coming.getAlarm())) + " as two alarm clocks, to the app and to the screen");

    // Robolectric starts its clock with the test, as if the alarm had started the app
    Note first = noteWithReminder(System.currentTimeMillis() - 1000);
    deliverAlarm(first, false);
    assertLogged("ALARM #" + first.get_id() + " .*, app started for it: shown");

    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(11));
    Note due = noteWithReminder(System.currentTimeMillis() - 5 * MINUTE - 1000);
    deliverAlarm(due, false);
    assertLogged("ALARM #" + due.get_id() + " Doctor due "
        + ReminderLog.time(Long.parseLong(due.getAlarm())) + ", 30\\d s late, app was running: shown");

    deliverAlarm(due, false);
    assertLogged("ALARM #" + due.get_id() + " .*: not shown, it was shown already");
  }

  @Test
  public void openingTheAppTellsWhetherTheAlarmsWereStillThere() {
    Note kept = noteWithReminder(System.currentTimeMillis() + 60 * MINUTE);
    Note lost = noteWithReminder(System.currentTimeMillis() + 90 * MINUTE);
    ReminderHelper.addReminder(context, kept);
    ReminderHelper.addReminder(context, lost);
    // What stopping the app does to its alarms
    ReminderHelper.removeReminder(context, lost);

    ReminderHelper.restoreReminders(context, "the app opened");

    assertLogged("CHECK after the app opened, 2 reminders not shown yet(, app started for it)?, "
        + "next alarm clock: ours, for " + ReminderLog.time(Long.parseLong(kept.getAlarm())));
    assertLogged("  #" + kept.get_id() + " Doctor due .*: the app was not stopped");
    assertLogged("  #" + lost.get_id() + " Doctor due .*: the app was stopped, its alarms were gone");
  }

  @Test
  public void anAlarmStillWaitingAfterItsTimeWasHeldBack() {
    Note held = noteWithReminder(System.currentTimeMillis() + SOON);
    ReminderHelper.addReminder(context, held);
    // The phone doesn't let the alarm go off
    waitPast(SOON);

    ReminderHelper.restoreReminders(context, "the app opened");

    assertLogged("CHECK after the app opened, 1 reminders not shown yet(, app started for it)?, "
        + "next alarm clock: ours, "
        + "for " + ReminderLog.time(Long.parseLong(held.getAlarm())) + ", overdue");
    assertLogged("CATCH-UP #" + held.get_id() + " .*: shown");
  }

  @Test
  public void anAlarmGoneWithoutItsReminderLeavesNoOverdueAlarm() {
    Note refused = noteWithReminder(System.currentTimeMillis() + SOON);
    ReminderHelper.addReminder(context, refused);
    waitPast(SOON);
    // The alarms went off, but the phone didn't start the app for them
    ShadowAlarmManager alarms = shadowOf(context.getSystemService(android.app.AlarmManager.class));
    while (alarms.getNextScheduledAlarm() != null) {
      // Taken off the list without being delivered
    }

    ReminderHelper.restoreReminders(context, "the app opened");

    assertLogged("CHECK after the app opened, 1 reminders not shown yet(, app started for it)?, "
        + "no alarm clock is waiting");
    assertLogged("  #" + refused.get_id() + " Doctor due .*: missed, the app was not stopped");
  }

  @Test
  public void missedRemindersAreCaughtUp() {
    Note missed = noteWithReminder(System.currentTimeMillis() - 10 * MINUTE);
    Note old = noteWithReminder(System.currentTimeMillis() - 25 * 60 * MINUTE);

    ReminderHelper.restoreReminders(context, "the phone started");

    assertLogged("  #" + missed.get_id() + " Doctor due .*: missed, the app was stopped, its alarms were gone");
    assertLogged("CATCH-UP #" + missed.get_id() + " Doctor due .*, 60\\d s late: shown");
    assertLogged("  #" + old.get_id() + " Doctor due .*: missed long ago, not shown");
  }

  @Test
  public void onlyTheNewestLinesAreKept() {
    for (int i = 0; i < 310; i++) {
      ReminderLog.add(context, "line " + i);
    }
    String[] lines = ReminderLog.read(context).split("\n");
    assertEquals(300, lines.length);
    assertTrue(lines[0], lines[0].endsWith("  line 10"));
    assertTrue(lines[299].endsWith("  line 309"));
  }

  @Test
  public void settingsShowCopyAndClearTheLog() {
    ReminderLog.add(context, "ALARM #1 Doctor due 2026-12-30 19:30:00, 4 s late: shown");
    SettingsFragment settings = openNotificationSettings();

    Preference entry = settings.findPreference("settings_reminder_log");
    assertEquals(context.getString(R.string.reminder_log), entry.getTitle());
    AlertDialog dialog = openLog(entry);
    shadowOf(Looper.getMainLooper()).idle();
    TextView text = findText(dialog);
    assertTrue(text.getText().toString().endsWith("ALARM #1 Doctor due 2026-12-30 19:30:00, "
        + "4 s late: shown"));
    assertTrue("Can be selected and copied by hand", text.isTextSelectable());

    tap(dialog, DialogInterface.BUTTON_POSITIVE);
    assertEquals(context.getString(R.string.reminder_log_copied),
        ShadowToast.getTextOfLatestToast());
    ClipboardManager clipboard = settings.requireContext()
        .getSystemService(ClipboardManager.class);
    assertEquals(ReminderLog.read(context),
        clipboard.getPrimaryClip().getItemAt(0).getText().toString());

    dialog = openLog(entry);
    tap(dialog, DialogInterface.BUTTON_NEUTRAL);
    assertEquals("", ReminderLog.read(context));

    dialog = openLog(entry);
    assertEquals(context.getString(R.string.reminder_log_empty), findText(dialog).getText().toString());
  }

  private void tap(AlertDialog dialog, int button) {
    dialog.getButton(button).performClick();
    waitUntil("the dialog closes", () -> !dialog.isShowing());
  }

  /** Taps the entry in the settings */
  private static AlertDialog openLog(Preference entry) {
    entry.performClick();
    shadowOf(Looper.getMainLooper()).idle();
    return (AlertDialog) ShadowDialog.getLatestDialog();
  }

  private SettingsFragment openNotificationSettings() {
    SettingsActivity activity = Robolectric.buildActivity(SettingsActivity.class).setup().get();
    SettingsFragment fragment = new SettingsFragment();
    Bundle arguments = new Bundle();
    arguments.putString(SettingsFragment.XML_NAME, "settings_notifications");
    fragment.setArguments(arguments);
    activity.getSupportFragmentManager().beginTransaction()
        .replace(R.id.content_frame, fragment).commitNow();
    shadowOf(Looper.getMainLooper()).idle();
    return fragment;
  }

  private static TextView findText(AlertDialog dialog) {
    return findTextView(dialog.getWindow().getDecorView());
  }

  private static TextView findTextView(android.view.View view) {
    if (view instanceof android.widget.ScrollView) {
      return (TextView) ((android.widget.ScrollView) view).getChildAt(0);
    }
    if (view instanceof android.view.ViewGroup) {
      android.view.ViewGroup group = (android.view.ViewGroup) view;
      for (int i = 0; i < group.getChildCount(); i++) {
        TextView found = findTextView(group.getChildAt(i));
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private void assertLogged(String regex) {
    String log = ReminderLog.read(context);
    Pattern line = Pattern.compile("^\\d{4}-\\d\\d-\\d\\d \\d\\d:\\d\\d:\\d\\d  " + regex + "$",
        Pattern.MULTILINE);
    assertTrue("Expected a line matching\n" + regex + "\nin\n" + log, line.matcher(log).find());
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

  private void deliverAlarm(Note note, boolean catchUp) {
    new AlarmReceiver().onReceive(context, new Intent(context, AlarmReceiver.class)
        .putExtra(INTENT_NOTE, ParcelableUtil.marshall(note))
        .putExtra(AlarmReceiver.EXTRA_CATCH_UP, catchUp));
  }
}
