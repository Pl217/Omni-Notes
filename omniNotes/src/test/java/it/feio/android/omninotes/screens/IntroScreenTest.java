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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.Rect;
import android.os.Build;
import android.view.View;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager.widget.ViewPager;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.intro.IntroActivity;
import java.io.IOException;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

/** The intro must keep clear of the three system buttons, which the app draws behind. */
public class IntroScreenTest extends BaseScreenTest {

  private static final int SLIDES = 6;

  private IntroActivity intro;
  private Insets bars;

  @Test
  public void nothingIsBehindTheSystemButtons() throws IOException {
    checkEverySlide("intro");
    assertTrue("The system buttons must be simulated", bars.bottom > 0);
  }

  @Test
  @Config(qualifiers = "+land")
  public void nothingIsBehindTheSystemButtonsInLandscape() throws IOException {
    checkEverySlide("intro-land");
    assertTrue("The system buttons must be simulated", bars.bottom + bars.left + bars.right > 0);
  }

  /** Here Android itself keeps the app clear of the buttons, so there must be no second gap. */
  @Test
  @Config(sdk = Build.VERSION_CODES.TIRAMISU)
  public void noExtraGapOnOlderAndroid() throws IOException {
    checkEverySlide("intro-android-13");
    View bar = intro.findViewById(R.id.bottom);
    assertEquals(((View) bar.getParent()).getHeight(), bar.getBottom());
  }

  private void checkEverySlide(String screenshotName) throws IOException {
    showThreeSystemButtons();
    try (var controller = Robolectric.buildActivity(IntroActivity.class).setup()) {
      intro = controller.get();
      advance(500);
      View decor = intro.getWindow().getDecorView();
      for (int slide = 1; slide <= SLIDES; slide++) {
        bars = ViewCompat.getRootWindowInsets(decor).getInsets(WindowInsetsCompat.Type.systemBars());
        View button = intro.findViewById(slide < SLIDES ? R.id.next : R.id.done);
        assertTrue(button.isShown());
        assertClear("The button of slide " + slide, button, decor);
        assertClear("The dots of slide " + slide, intro.findViewById(R.id.dotLayout), decor);
        assertTextIsAboveTheButtons(slide);
        screenshot(decor, screenshotName + "-" + slide);
        button.performClick();
        advance(1_000);
      }
      assertTrue("The last button must finish the intro", intro.isFinishing());
    }
  }

  private void assertTextIsAboveTheButtons(int slide) {
    ViewPager pager = intro.findViewById(R.id.view_pager);
    int buttonsTop = place(intro.findViewById(R.id.dotLayout)).centerY();
    int checked = 0;
    for (int i = 0; i < pager.getChildCount(); i++) {
      TextView text = pager.getChildAt(i).findViewById(R.id.intro_description);
      if (text.getGlobalVisibleRect(new Rect()) && text.length() > 0) {
        int textBottom = place(text).bottom - text.getPaddingBottom();
        assertTrue("The text of slide " + slide + " ends at " + textBottom
            + ", the buttons are at " + buttonsTop, textBottom < buttonsTop);
        checked++;
      }
    }
    assertEquals("One slide must be shown", 1, checked);
  }

  /** Unlike the visible part, this includes what is covered or outside the screen. */
  private static Rect place(View view) {
    int[] corner = new int[2];
    view.getLocationInWindow(corner);
    return new Rect(corner[0], corner[1], corner[0] + view.getWidth(),
        corner[1] + view.getHeight());
  }

  private void assertClear(String what, View view, View decor) {
    Rect place = new Rect();
    assertTrue(view.getGlobalVisibleRect(place));
    assertTrue(what + " at " + place + " must not be behind the system bars " + bars,
        place.left >= bars.left && place.right <= decor.getWidth() - bars.right
            && place.bottom <= decor.getHeight() - bars.bottom);
  }

  /** Robolectric has this, but not as a public class. */
  private static void showThreeSystemButtons() {
    try {
      Class<?> systemUi = Class.forName("org.robolectric.shadows.SystemUi");
      Class<?> behavior = Class.forName("org.robolectric.shadows.SystemUi$NavigationBarBehavior");
      Object display = ReflectionHelpers.callStaticMethod(systemUi, "systemUiForDefaultDisplay");
      Object buttons = ReflectionHelpers.getStaticField(systemUi, "THREE_BUTTON_NAVIGATION");
      ReflectionHelpers.callInstanceMethod(display, "setNavigationBarBehavior",
          new ReflectionHelpers.ClassParameter<>(behavior, buttons));
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }
}
