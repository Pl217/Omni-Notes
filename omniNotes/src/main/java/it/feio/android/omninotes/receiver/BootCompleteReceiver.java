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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import it.feio.android.omninotes.async.AlarmRestoreOnRebootService;
import it.feio.android.omninotes.helpers.LogDelegate;
import java.util.Set;


/**
 * Sets all reminders again when Android may have dropped or moved them: after a restart, after
 * this app is updated, and when the time or time zone is changed.
 */
public class BootCompleteReceiver extends BroadcastReceiver {

  static final Set<String> RESTORING_ACTIONS = Set.of(Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
      Intent.ACTION_TIMEZONE_CHANGED);

  @Override
  public void onReceive(Context ctx, Intent intent) {
    if (RESTORING_ACTIONS.contains(intent.getAction())) {
      LogDelegate.i("Refreshing reminders after " + intent.getAction());
      AlarmRestoreOnRebootService.enqueueWork(ctx, intent);
    }
  }

}
