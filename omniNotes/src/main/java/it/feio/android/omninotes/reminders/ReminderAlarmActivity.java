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
import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_NOTE;

import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.Spanned;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SnoozeActivity;
import it.feio.android.omninotes.databinding.ActivityReminderAlarmBinding;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.helpers.IntentHelper;
import it.feio.android.omninotes.helpers.LanguageHelper;
import it.feio.android.omninotes.helpers.date.DateHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.receiver.AlarmReceiver;
import it.feio.android.omninotes.utils.TextHelper;

/**
 * A reminder that went off while the phone was locked or its screen off, shown the way Xiaomi
 * Notes does: the screen turns on with the note at the bottom, over the lock screen, and stays on
 * for {@link #SCREEN_ON_FOR}. Then the phone locks as usual, and the note is there when it wakes.
 */
public class ReminderAlarmActivity extends AppCompatActivity {

  static final long SCREEN_ON_FOR = 3 * 60 * 1000L;

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable letScreenTurnOff = () -> getWindow().clearFlags(
      WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

  private Note note;
  private long due;

  /** Opened by the alarm itself rather than by the notification */
  public static final String ACTION_FROM_ALARM = "action_reminder_from_alarm";

  static PendingIntent pendingIntent(Context context, Note note, long due) {
    Intent intent = ReminderNotification.noteIntent(context, ReminderAlarmActivity.class, null,
        note, due).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    return PendingIntent.getActivity(context, IntentHelper.getUniqueRequestCode(note), intent,
        IntentHelper.immutablePendingIntentFlag(PendingIntent.FLAG_UPDATE_CURRENT));
  }

  /**
   * The second alarm of a strong reminder, which opens this screen directly instead of going
   * through {@link AlarmReceiver}: a test of whether Xiaomi lets it through when it refuses to
   * start the app for the receiver. Null with {@code onlyExisting} when there is none.
   */
  public static PendingIntent alarm(Context context, Note note, int requestCode,
      boolean onlyExisting) {
    Intent intent = ReminderNotification.noteIntent(context, ReminderAlarmActivity.class,
        ACTION_FROM_ALARM, note, note.getAlarm() == null ? 0 : Long.parseLong(note.getAlarm()))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    int flags = IntentHelper.immutablePendingIntentFlag(
        onlyExisting ? PendingIntent.FLAG_NO_CREATE : PendingIntent.FLAG_UPDATE_CURRENT);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      // Lets the alarm open the screen while the app is in the background, where Android allows it
      Bundle options = ActivityOptions.makeBasic()
          .setPendingIntentCreatorBackgroundActivityStartMode(
              ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
          .toBundle();
      return PendingIntent.getActivity(context, requestCode, intent, flags, options);
    }
    return PendingIntent.getActivity(context, requestCode, intent, flags);
  }

  @Override
  protected void attachBaseContext(Context newBase) {
    super.attachBaseContext(LanguageHelper.withChosenLanguage(newBase));
  }

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    showOverLockScreen();

    Note intentNote = getIntent().getParcelableExtra(INTENT_NOTE);
    if (savedInstanceState == null && intentNote != null
        && ACTION_FROM_ALARM.equals(getIntent().getAction())) {
      // Shown already when the other alarm arrived first, which then opened its own screen.
      // Only on the first start: a rotated screen is the same reminder.
      if (!AlarmReceiver.deliver(this, intentNote, AlarmReceiver.VIA_SCREEN,
          ReminderLog.appJustStarted(), false)) {
        finish();
        return;
      }
    }
    note = intentNote == null ? null : DbHelper.getInstance().getNote(intentNote.get_id());
    if (note == null || Boolean.TRUE.equals(note.isTrashed())) {
      if (intentNote != null) {
        ReminderNotification.cancel(this, intentNote.get_id());
      }
      finish();
      return;
    }
    due = getIntent().getLongExtra(ReminderNotification.EXTRA_DUE, 0);
    // Tells whether the phone lets the reminder over the lock screen
    ReminderLog.add(this, "SCREEN " + ReminderLog.describe(note) + " shown full screen");

    ActivityReminderAlarmBinding binding = ActivityReminderAlarmBinding.inflate(
        getLayoutInflater());
    setContentView(binding.getRoot());
    getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
    getWindow().setGravity(Gravity.BOTTOM);
    setFinishOnTouchOutside(false);

    binding.reminderTime.setText(due > 0
        ? getString(R.string.reminder_at, DateHelper.getDateTimeShort(this, due))
        : TextHelper.capitalize(getString(R.string.reminder)));
    String late = ReminderNotification.lateText(this, due, System.currentTimeMillis());
    binding.reminderLate.setText(late);
    binding.reminderLate.setVisibility(late == null ? View.GONE : View.VISIBLE);

    Spanned[] titleAndContent = TextHelper.parseTitleAndContent(this, note);
    binding.reminderTitle.setText(
        TextHelper.getAlternativeTitle(this, note, titleAndContent[0]));
    binding.reminderText.setText(titleAndContent[1]);
    binding.reminderText.setVisibility(
        TextUtils.isEmpty(titleAndContent[1]) ? View.GONE : View.VISIBLE);

    binding.reminderSnooze.setText(ReminderNotification.snoozeLabel(this));
    binding.reminderLater.setText(TextHelper.capitalize(getString(R.string.add_reminder)));
    binding.reminderDone.setOnClickListener(v -> done());
    binding.reminderSnooze.setOnClickListener(v -> snooze());
    binding.reminderLater.setOnClickListener(v -> afterUnlock(ACTION_POSTPONE));
    binding.reminderOpen.setOnClickListener(v -> afterUnlock(null));

    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override
      public void handleOnBackPressed() {
        // Gone from the screen, still in the notifications
        finish();
      }
    });
  }

  private void showOverLockScreen() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true);
      setTurnScreenOn(true);
    } else {
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
          | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    }
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    handler.postDelayed(letScreenTurnOff, SCREEN_ON_FOR);
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacks(letScreenTurnOff);
    super.onDestroy();
  }

  void done() {
    ReminderNotification.cancel(this, note.get_id());
    finish();
  }

  void snooze() {
    SnoozeActivity.snoozeReminder(
        System.currentTimeMillis() + ReminderNotification.snoozeMinutes() * 60_000L, note);
    ReminderNotification.cancel(this, note.get_id());
    finish();
  }

  /** Picking a new time or opening the note needs the phone unlocked */
  private void afterUnlock(String action) {
    Runnable open = () -> {
      startActivity(IntentHelper.getNoteIntent(this, SnoozeActivity.class, action, note));
      finish();
    };
    KeyguardManager keyguard = getSystemService(KeyguardManager.class);
    if (keyguard == null || !keyguard.isKeyguardLocked()) {
      open.run();
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      keyguard.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
        @Override
        public void onDismissSucceeded() {
          open.run();
        }
      });
    } else {
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
      open.run();
    }
  }
}
