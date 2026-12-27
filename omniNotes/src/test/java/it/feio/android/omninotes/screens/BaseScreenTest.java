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

import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest.permission;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import org.junit.After;
import org.junit.Before;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowView;
import org.robolectric.util.ReflectionHelpers;

/**
 * Runs the real screens on the JVM, without an emulator. The clock only moves when a test moves it,
 * so a test can act in the middle of an animation. Screenshots go to build/screenshots.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 36, qualifiers = "en-rUS-w411dp-h891dp-420dpi")
public abstract class BaseScreenTest {

  private static final Duration FRAME = Duration.ofMillis(16);
  private static final long TIMEOUT_MILLIS = 20_000;

  protected ActivityController<MainActivity> controller;
  protected MainActivity activity;

  @Before
  public void resetState() {
    shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(permission.POST_NOTIFICATIONS);
    // Otherwise running animations move the clock to their end by themselves
    ShadowChoreographer.setPaused(true);
    ShadowChoreographer.setFrameDelay(FRAME);
    // The default simulation of view animations skips the frames in between
    ShadowView.setUseRealViewAnimations(true);
    ShadowView.setUseRealDrawTraversals(true);
    // The helper is a singleton bound to the previous test's application
    ReflectionHelpers.setStaticField(DbHelper.class, "instance", null);
  }

  @After
  public void closeApp() {
    if (controller != null) {
      controller.pause().stop().destroy();
    }
    DbHelper.getInstance().close();
  }

  protected void saveNote(String title, String content, boolean checklist) {
    Note note = new Note();
    note.setTitle(title);
    note.setContent(content);
    note.setChecklist(checklist);
    save(note);
  }

  protected static void save(Note note) {
    DbHelper.getInstance().updateNote(note, true);
    try {
      Thread.sleep(2); // Notes are identified by the millisecond they were saved in
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssertionError(e);
    }
  }

  protected void openApp() {
    controller = Robolectric.buildActivity(MainActivity.class).setup();
    activity = controller.get();
    waitUntil("the notes list is shown", () -> activity.findViewById(R.id.list).getAlpha() == 1f
        && isRowTextLoaded());
  }

  /** Row texts are filled in by a background task. */
  protected boolean isRowTextLoaded() {
    View row = listRow(0);
    return row != null && ((TextView) row.findViewById(R.id.note_title)).length() > 0;
  }

  protected View listRow(int position) {
    RecyclerView list = activity.findViewById(R.id.list);
    var holder = list == null ? null : list.findViewHolderForAdapterPosition(position);
    return holder == null ? null : holder.itemView;
  }

  /** Taps the first note and stops at the first frame in which its screen exists. */
  protected void tapFirstNote() {
    // The list's item click listener is attached to the row itself
    assertTrue("The row must be clickable", listRow(0).performClick());
    waitUntil("the note is created", () -> activity.findViewById(R.id.detail_root) != null);
  }

  protected void pressBack() {
    activity.getOnBackPressedDispatcher().onBackPressed();
  }

  /** Moves the clock frame by frame, since animations only progress when a frame is drawn. */
  protected void advance(long millis) {
    for (long elapsed = 0; elapsed < millis; elapsed += FRAME.toMillis()) {
      shadowOf(Looper.getMainLooper()).idleFor(FRAME);
    }
  }

  /** Background work runs in real time, so this gives it time while moving the clock. */
  protected void waitUntil(String what, BooleanSupplier condition) {
    long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
    while (!condition.getAsBoolean()) {
      assertTrue("Timed out waiting until " + what, System.currentTimeMillis() < deadline);
      shadowOf(Looper.getMainLooper()).idleFor(FRAME);
      try {
        Thread.sleep(2);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AssertionError(e);
      }
    }
  }

  protected Bitmap screenshot(String name) throws IOException {
    return screenshot(activity.getWindow().getDecorView(), name);
  }

  protected Bitmap screenshot(View screen, String name) throws IOException {
    waitUntil("the screen has its size", () -> screen.getWidth() > 0 && screen.getHeight() > 0);
    Bitmap bitmap = Bitmap.createBitmap(screen.getWidth(), screen.getHeight(),
        Bitmap.Config.ARGB_8888);
    screen.draw(new Canvas(bitmap));
    File folder = new File("build/screenshots");
    assertTrue(folder.isDirectory() || folder.mkdirs());
    try (var out = new FileOutputStream(new File(folder, name + ".png"))) {
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
    return bitmap;
  }
}
