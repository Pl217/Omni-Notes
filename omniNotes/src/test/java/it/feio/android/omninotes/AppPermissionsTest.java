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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.Manifest.permission;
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
   * two storage permissions and SCHEDULE_EXACT_ALARM are missing because they only apply to older
   * Android versions. USE_FULL_SCREEN_INTENT lets a reminder show over the lock screen.
   */
  @Test
  public void onlyExpectedPermissionsAreRequested() throws Exception {
    var expected = new TreeSet<>(Arrays.asList(
        "android.permission.CAMERA",
        "android.permission.POST_NOTIFICATIONS",
        "android.permission.RECEIVE_BOOT_COMPLETED",
        "android.permission.RECORD_AUDIO",
        "android.permission.USE_EXACT_ALARM",
        "android.permission.USE_FULL_SCREEN_INTENT",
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

  /** Otherwise Play Protect refuses to install the app from a browser or file manager. */
  @Test
  public void nothingThatPlayProtectBlocks() throws Exception {
    var services = context.getPackageManager()
        .getPackageInfo(context.getPackageName(), PackageManager.GET_SERVICES).services;
    assertTrue(services.length > 0);
    for (var service : services) {
      assertNotEquals(service.name, permission.BIND_NOTIFICATION_LISTENER_SERVICE,
          service.permission);
      assertNotEquals(service.name, permission.BIND_ACCESSIBILITY_SERVICE, service.permission);
    }
  }

  @Test
  public void androidBackupIsOff() {
    assertEquals(0, context.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP);
  }
}
