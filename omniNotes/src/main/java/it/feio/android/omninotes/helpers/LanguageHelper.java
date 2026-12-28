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

package it.feio.android.omninotes.helpers;

import static it.feio.android.omninotes.utils.ConstantsBase.PREF_DATE_LANG;
import static it.feio.android.omninotes.utils.ConstantsBase.PREF_LANG;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Build.VERSION_CODES;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import com.pixplicity.easyprefs.library.Prefs;
import java.util.Locale;
import lombok.experimental.UtilityClass;


@UtilityClass
public class LanguageHelper {

  /**
   * Gives a screen the language chosen in the app. Every screen must pass its base context through
   * here in attachBaseContext(). The language becomes part of the screen's own settings, so Android
   * keeps it when it changes the other ones, for example the size of the window in split view.
   */
  public static Context withChosenLanguage(Context base) {
    String language = Prefs.getString(PREF_LANG, "");
    if (TextUtils.isEmpty(language)) {
      return base;
    }
    Configuration onlyLanguage = new Configuration();
    onlyLanguage.fontScale = 0; // Not set, otherwise it would replace the chosen text size
    onlyLanguage.setLocale(getLocale(language));
    return base.createConfigurationContext(onlyLanguage);
  }

  /**
   * Sets the given language, or the already chosen one if there is none given, for texts outside of
   * the screens. Android undoes this whenever its settings change.
   */
  @SuppressLint("ApplySharedPref")
  public static Context updateLanguage(Context ctx, String lang) {
    if (lang != null) {
      Prefs.edit().putString(PREF_LANG, lang).commit();
    }
    String language = Prefs.getString(PREF_LANG, "");
    return TextUtils.isEmpty(language) ? ctx : setLocale(ctx, getLocale(language));
  }

  public static Context resetSystemLanguage(Context ctx) {
    Prefs.edit().remove(PREF_LANG).apply();

    return setLocale(ctx, Locale.getDefault());
  }

  private static Context setLocale(Context context, Locale locale) {
    Configuration configuration = new Configuration(context.getResources().getConfiguration());
    configuration.setLocale(locale);
    context.getResources().updateConfiguration(configuration, null);
    return context;
  }

  /** Choices for the language of dates besides the languages themselves. */
  public static final String DATES_LIKE_APP = "app";
  public static final String DATES_LIKE_PHONE = "phone";

  /**
   * @return the language that dates and times are written in: by default the app's own, so that
   * they match the words around them
   */
  public static Locale getDateLocale() {
    String choice = Prefs.getString(PREF_DATE_LANG, DATES_LIKE_APP);
    String language = DATES_LIKE_APP.equals(choice) ? Prefs.getString(PREF_LANG, "") : choice;
    return TextUtils.isEmpty(language) || DATES_LIKE_PHONE.equals(language) ? getPhoneLocale()
        : getLocale(language);
  }

  /** The phone's own language, which the app's choice does not change. */
  public static Locale getPhoneLocale() {
    return Resources.getSystem().getConfiguration().getLocales().get(0);
  }

  /**
   * Checks country AND region
   */
  private static Locale getLocale(String lang) {
    if (lang.contains("_")) {
      return new Locale(lang.split("_")[0], lang.split("_")[1]);
    } else {
      return new Locale(lang);
    }
  }

  @TargetApi(Build.VERSION_CODES.JELLY_BEAN_MR1)
  @NonNull
  static String getLocalizedString(Context context, String desiredLocale, int resourceId) {
    if (desiredLocale.equals(getCurrentLocaleAsString(context))) {
      return context.getResources().getString(resourceId);
    }
    Configuration conf = context.getResources().getConfiguration();
    conf = new Configuration(conf);
    conf.setLocale(getLocale(desiredLocale));
    Context localizedContext = context.createConfigurationContext(conf);
    return localizedContext.getResources().getString(resourceId);
  }

  public static String getCurrentLocaleAsString(Context context) {
    return getCurrentLocale(context).toString();
  }

  public static Locale getCurrentLocale(Context context) {
    if (BuildHelper.isAboveOrEqual(VERSION_CODES.N)) {
      return context.getResources().getConfiguration().getLocales().get(0);
    } else {
      return context.getResources().getConfiguration().locale;
    }
  }

}
