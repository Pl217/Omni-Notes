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

import static it.feio.android.omninotes.utils.ConstantsBase.PREF_LANG;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Binder;
import android.os.Build;
import android.os.IBinder;
import android.view.Display;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.OmniNotes;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SettingsActivity;
import it.feio.android.omninotes.StatsActivity;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

/** The phone is in Serbian, while English may be chosen in the app. */
@Config(qualifiers = "sr-rRS-w411dp-h891dp-420dpi")
public class LanguageScreenTest extends BaseScreenTest {

  private static final String ENGLISH = "Add Note";
  private static final String SERBIAN = "Додај белешку";
  private static final Class<?> RESOURCES_MANAGER = classFor("android.app.ResourcesManager");

  @Test
  public void everyScreenIsInTheChosenLanguage() throws Exception {
    chooseEnglish();
    assertEveryScreenIsIn(ENGLISH);
  }

  @Test
  @Config(sdk = Build.VERSION_CODES.TIRAMISU)
  public void everyScreenIsInTheChosenLanguageOnAndroid13() throws Exception {
    chooseEnglish();
    assertEveryScreenIsIn(ENGLISH);
  }

  @Test
  public void everyScreenFollowsThePhoneWithoutAChoice() throws Exception {
    assertEveryScreenIsIn(SERBIAN);
    assertFalse("No choice must be stored", Prefs.contains(PREF_LANG));
  }

  @Test
  public void appWideTextsStayInTheChosenLanguage() {
    chooseEnglish();
    assertEquals(ENGLISH, OmniNotes.getAppContext().getString(R.string.add_note));
    changePhoneSettings();
    assertEquals(ENGLISH, OmniNotes.getAppContext().getString(R.string.add_note));
  }

  @Test
  public void appWideTextsFollowThePhoneWithoutAChoice() {
    assertEquals(SERBIAN, OmniNotes.getAppContext().getString(R.string.add_note));
    changePhoneSettings();
    assertEquals(SERBIAN, OmniNotes.getAppContext().getString(R.string.add_note));
  }

  @Test
  public void screensStillFollowTheSizeOfTheWindowAndText() {
    chooseEnglish();
    IBinder window = new Binder();
    Activity screen = startScreen(StatsActivity.class, window);
    int density = screen.getResources().getConfiguration().densityDpi;

    changePhoneSettings();
    resizeWindow(window, screen);

    Configuration resized = screen.getResources().getConfiguration();
    assertEquals(300, resized.screenWidthDp);
    assertEquals(1.3f, resized.fontScale, 0.001f);
    assertEquals(density, resized.densityDpi);
    assertEquals("en", resized.getLocales().get(0).getLanguage());
  }

  @Test
  public void openedScreensLookRight() throws Exception {
    chooseEnglish();
    for (Class<? extends Activity> type : List.of(SettingsActivity.class, StatsActivity.class)) {
      try (var opened = Robolectric.buildActivity(type).setup()) {
        advance(500);
        screenshot(opened.get().getWindow().getDecorView(), "language-" + type.getSimpleName());
      }
    }
  }

  /** The app starts again after the choice, so it is already stored when the app starts. */
  private static void chooseEnglish() {
    Prefs.putString(PREF_LANG, "en_US");
    RuntimeEnvironment.getApplication().onCreate();
  }

  private static void assertEveryScreenIsIn(String expected) throws Exception {
    Context app = RuntimeEnvironment.getApplication();
    ActivityInfo[] screens = app.getPackageManager()
        .getPackageInfo(app.getPackageName(), PackageManager.GET_ACTIVITIES).activities;
    List<String> wrong = new ArrayList<>();
    int checked = 0;
    for (ActivityInfo info : screens) {
      if (!info.name.startsWith("it.feio.android.omninotes.") || info.targetActivity != null) {
        continue; // From a library, or another name for a screen
      }
      checked++;
      IBinder window = new Binder();
      Activity screen = startScreen(classFor(info.name).asSubclass(Activity.class), window);
      String opened = screen.getString(R.string.add_note);
      resizeWindow(window, screen);
      String resized = screen.getString(R.string.add_note);
      changePhoneSettings();
      String changed = screen.getString(R.string.add_note);
      if (!List.of(opened, resized, changed).equals(List.of(expected, expected, expected))) {
        wrong.add("\n" + info.name + ": opened " + opened + ", resized " + resized
            + ", settings changed " + changed);
      }
    }
    assertEquals(List.of(), wrong);
    assertTrue("Only " + checked + " screens were checked", checked >= 12);
  }

  /**
   * Starts a screen up to where it gets its texts. Robolectric would give it the settings of the
   * whole app, while Android gives every screen its own.
   */
  private static <T extends Activity> T startScreen(Class<T> type, IBinder window) {
    Object app = ReflectionHelpers.getField(RuntimeEnvironment.getApplication(), "mLoadedApk");
    Context context = ReflectionHelpers.callStaticMethod(classFor("android.app.ContextImpl"),
        "createActivityContext",
        parameter("android.app.ActivityThread", RuntimeEnvironment.getActivityThread()),
        parameter("android.app.LoadedApk", app),
        new ClassParameter<>(ActivityInfo.class, new ActivityInfo()),
        new ClassParameter<>(IBinder.class, window),
        new ClassParameter<>(int.class, Display.DEFAULT_DISPLAY),
        new ClassParameter<>(Configuration.class, null));
    T screen = ReflectionHelpers.callConstructor(type);
    ReflectionHelpers.callInstanceMethod(ContextWrapper.class, screen, "attachBaseContext",
        new ClassParameter<>(Context.class, context));
    return screen;
  }

  /** What Android does for split view: the screen gets settings that differ from the phone's. */
  private static void resizeWindow(IBinder window, Activity screen) {
    Configuration size = new Configuration();
    size.fontScale = 0; // Not set
    size.screenWidthDp = 300;
    ReflectionHelpers.callInstanceMethod(RESOURCES_MANAGER, resourcesManager(),
        "updateResourcesForActivity",
        new ClassParameter<>(IBinder.class, window),
        new ClassParameter<>(Configuration.class, size),
        new ClassParameter<>(int.class, Display.DEFAULT_DISPLAY));
    assertEquals("The screen must be resized", 300,
        screen.getResources().getConfiguration().screenWidthDp);
  }

  /** What Android does when, for example, the text size is changed. */
  private static void changePhoneSettings() {
    Configuration phone = new Configuration(Resources.getSystem().getConfiguration());
    assertEquals("sr", phone.getLocales().get(0).getLanguage());
    phone.fontScale = 1.3f;
    ReflectionHelpers.setField(phone, "seq", 0); // Otherwise it is taken for an old one
    ReflectionHelpers.callInstanceMethod(RESOURCES_MANAGER, resourcesManager(),
        "applyConfigurationToResources",
        new ClassParameter<>(Configuration.class, phone),
        parameter("android.content.res.CompatibilityInfo", null));
    RuntimeEnvironment.getApplication().onConfigurationChanged(phone);
  }

  private static Object resourcesManager() {
    return ReflectionHelpers.callStaticMethod(RESOURCES_MANAGER, "getInstance");
  }

  @SuppressWarnings({"unchecked", "rawtypes"})
  private static ClassParameter<?> parameter(String type, Object value) {
    return new ClassParameter(classFor(type), value);
  }

  private static Class<?> classFor(String name) {
    try {
      return Class.forName(name);
    } catch (ClassNotFoundException e) {
      throw new AssertionError(e);
    }
  }
}
