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

package it.feio.android.omninotes;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.util.Arrays;
import java.util.TreeSet;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/** Reads the merged manifest, so it also covers what libraries add to it. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class AppPermissionsTest {

  private final Context context = RuntimeEnvironment.getApplication();

  /**
   * A new permission must be a deliberate choice. Internet and location must never be here. The
   * two storage permissions are missing because they only apply to older Android versions.
   */
  @Test
  public void onlyExpectedPermissionsAreRequested() throws Exception {
    var expected = new TreeSet<>(Arrays.asList(
        "android.permission.CAMERA",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.RECORD_AUDIO",
        "android.permission.SCHEDULE_EXACT_ALARM",
        "android.permission.USE_EXACT_ALARM",
        "android.permission.VIBRATE",
        "android.permission.WAKE_LOCK",
        "com.android.alarm.permission.SET_ALARM",
        "com.android.launcher.permission.INSTALL_SHORTCUT",
        "com.android.launcher.permission.UNINSTALL_SHORTCUT",
        context.getPackageName() + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"));

    var requested = context.getPackageManager()
        .getPackageInfo(context.getPackageName(), PackageManager.GET_PERMISSIONS)
        .requestedPermissions;

    assertEquals(expected, new TreeSet<>(Arrays.asList(requested)));
  }

  @Test
  public void androidBackupIsOff() {
    assertEquals(0, context.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP);
  }
}
