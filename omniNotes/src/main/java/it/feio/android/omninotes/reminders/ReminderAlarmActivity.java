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

import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.text.Spanned;
import android.view.View;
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
import it.feio.android.omninotes.utils.TextHelper;

/**
 * A reminder that went off while the phone was locked or its screen off: turns the screen on and
 * shows over the lock screen, like an alarm clock. The notification keeps ringing meanwhile.
 */
public class ReminderAlarmActivity extends AppCompatActivity {

  private Note note;
  private long due;

  static PendingIntent pendingIntent(Context context, Note note, long due) {
    Intent intent = ReminderNotification.noteIntent(context, ReminderAlarmActivity.class, null,
        note, due).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    return PendingIntent.getActivity(context, IntentHelper.getUniqueRequestCode(note), intent,
        IntentHelper.immutablePendingIntentFlag(PendingIntent.FLAG_UPDATE_CURRENT));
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
    note = intentNote == null ? null : DbHelper.getInstance().getNote(intentNote.get_id());
    if (note == null || Boolean.TRUE.equals(note.isTrashed())) {
      if (intentNote != null) {
        ReminderNotification.cancel(this, intentNote.get_id());
      }
      finish();
      return;
    }
    due = getIntent().getLongExtra(ReminderNotification.EXTRA_DUE, 0);

    ActivityReminderAlarmBinding binding = ActivityReminderAlarmBinding.inflate(
        getLayoutInflater());
    setContentView(binding.getRoot());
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
        quiet();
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

  /** Closed without a choice: stop ringing, keep the reminder in the notifications */
  void quiet() {
    ReminderNotification.show(this, note, due, ReminderNotification.Style.QUIET);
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
