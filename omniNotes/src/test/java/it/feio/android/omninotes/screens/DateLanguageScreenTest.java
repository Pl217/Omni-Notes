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

import static it.feio.android.omninotes.utils.ConstantsBase.PREF_DATE_LANG;
import static it.feio.android.omninotes.utils.ConstantsBase.PREF_LANG;
import static it.feio.android.omninotes.utils.ConstantsBase.PREF_PRETTIFIED_DATES;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.icu.text.DateFormat;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;
import androidx.preference.ListPreference;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SettingsActivity;
import it.feio.android.omninotes.SettingsFragment;
import it.feio.android.omninotes.helpers.LanguageHelper;
import it.feio.android.omninotes.helpers.date.DateHelper;
import java.util.Date;
import java.util.Locale;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * The phone is in Serbian and the app in English. Android's default language for formatting can be
 * either of them, so dates must not depend on it.
 */
@Config(qualifiers = "sr-rRS-w411dp-h891dp-420dpi")
public class DateLanguageScreenTest extends BaseScreenTest {

  /** A Wednesday in a past year, so that the year is shown too. */
  private static final long DATE = 1_700_000_000_000L;
  private static final Locale SERBIAN = new Locale("sr", "RS");

  private Locale defaultBefore;

  @Before
  public void phoneInSerbianAppInEnglish() {
    defaultBefore = Locale.getDefault();
    Locale.setDefault(SERBIAN);
    Prefs.putString(PREF_LANG, "en_US");
    Prefs.putBoolean(PREF_PRETTIFIED_DATES, false);
  }

  @After
  public void restoreDefault() {
    Locale.setDefault(defaultBefore);
  }

  @Test
  public void datesAreInTheAppsLanguageByDefault() {
    assertEquals(expected(Locale.US), DateHelper.getDateTimeShort(context(), DATE));
  }

  @Test
  public void datesCanFollowThePhone() {
    Prefs.putString(PREF_DATE_LANG, LanguageHelper.DATES_LIKE_PHONE);
    assertEquals("sr", LanguageHelper.getPhoneLocale().getLanguage());
    assertEquals(expected(LanguageHelper.getPhoneLocale()),
        DateHelper.getDateTimeShort(context(), DATE));
  }

  @Test
  public void datesCanBeInAnyOfTheAppsLanguages() {
    Prefs.putString(PREF_DATE_LANG, "de_DE");
    assertEquals(expected(Locale.GERMANY), DateHelper.getDateTimeShort(context(), DATE));
  }

  @Test
  public void datesFollowThePhoneIfTheAppHasNoLanguageChosen() {
    Prefs.remove(PREF_LANG);
    Locale.setDefault(Locale.US);
    assertEquals(expected(LanguageHelper.getPhoneLocale()),
        DateHelper.getDateTimeShort(context(), DATE));
  }

  @Test
  public void listShowsDatesInTheChosenLanguage() throws Exception {
    Prefs.putString(PREF_DATE_LANG, "de_DE");
    saveNote("Note", "Text", false);
    openApp();
    TextView date = listRow(0).findViewById(R.id.note_date);
    String today = DateFormat.getInstanceForSkeleton("EEEMMMd", Locale.GERMANY)
        .format(new Date());
    assertEquals(activity.getString(R.string.last_update) + " " + today,
        date.getText().toString().substring(0, date.getText().toString().lastIndexOf(' ')));
    assertEquals("Updated:", activity.getString(R.string.last_update));
  }

  @Test
  public void settingOffersTheAppThePhoneAndEveryLanguage() {
    var settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
    var fragment = new SettingsFragment();
    var arguments = new Bundle();
    arguments.putString(SettingsFragment.XML_NAME, "settings_interface");
    fragment.setArguments(arguments);
    settings.getSupportFragmentManager().beginTransaction()
        .replace(R.id.content_frame, fragment).commitNow();
    org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();

    ListPreference setting = fragment.findPreference(PREF_DATE_LANG);
    assertNotNull(setting);
    CharSequence[] languages = settings.getResources().getTextArray(R.array.languages_codes);
    assertEquals(languages.length + 2, setting.getEntryValues().length);
    assertEquals(LanguageHelper.DATES_LIKE_APP, setting.getEntryValues()[0]);
    assertEquals(LanguageHelper.DATES_LIKE_PHONE, setting.getEntryValues()[1]);
    assertEquals("Same as the app", setting.getSummary());
    CharSequence[] rest = new CharSequence[languages.length];
    System.arraycopy(setting.getEntryValues(), 2, rest, 0, languages.length);
    assertArrayEquals(languages, rest);
  }

  private static android.content.Context context() {
    return LanguageHelper.withChosenLanguage(RuntimeEnvironment.getApplication());
  }

  private static String expected(Locale locale) {
    var date = new Date(DATE);
    return DateFormat.getInstanceForSkeleton("EEEyMMMd", locale).format(date) + " "
        + DateFormat.getInstanceForSkeleton(
        android.text.format.DateFormat.is24HourFormat(context()) ? "Hm" : "hm", locale)
        .format(date);
  }
}
