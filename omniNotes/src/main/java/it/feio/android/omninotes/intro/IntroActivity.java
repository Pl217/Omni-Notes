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

package it.feio.android.omninotes.intro;

import static it.feio.android.omninotes.helpers.BuildHelper.isDebugBuild;
import static it.feio.android.omninotes.utils.ConstantsBase.PREF_TOUR_COMPLETE;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.github.paolorotolo.appintro.AppIntro2;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.helpers.LanguageHelper;


public class IntroActivity extends AppIntro2 {

  @Override
  protected void attachBaseContext(Context newBase) {
    super.attachBaseContext(LanguageHelper.withChosenLanguage(newBase));
  }

  @Override
  public void init(Bundle savedInstanceState) {
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override
      public void handleOnBackPressed() {
        // Does nothing, you HAVE TO SEE THE INTRO!
      }
    });
    addSlide(new IntroSlide1(), getApplicationContext());
    addSlide(new IntroSlide2(), getApplicationContext());
    addSlide(new IntroSlide3(), getApplicationContext());
    addSlide(new IntroSlide4(), getApplicationContext());
    addSlide(new IntroSlide5(), getApplicationContext());
    addSlide(new IntroSlide6(), getApplicationContext());
    keepButtonsClearOfSystemBars();
  }

  /**
   * Android draws the system buttons over the app, so the bar with the dots and the next button grows
   * by their size. The library's layout ignores a margin here.
   */
  private void keepButtonsClearOfSystemBars() {
    View bar = findViewById(R.id.bottom);
    int height = bar.getLayoutParams().height;
    ViewCompat.setOnApplyWindowInsetsListener(bar, (v, insets) -> {
      var bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
          | WindowInsetsCompat.Type.displayCutout());
      v.setPadding(bars.left, 0, bars.right, bars.bottom);
      v.getLayoutParams().height = height + bars.bottom;
      v.requestLayout();
      return insets;
    });
  }

  @Override
  public void onDonePressed() {
    Prefs.edit().putBoolean(PREF_TOUR_COMPLETE, true).apply();
    finish();
  }

  public static boolean mustRun() {
    return !isDebugBuild() && !Prefs.getBoolean(PREF_TOUR_COMPLETE, false);
  }

}
