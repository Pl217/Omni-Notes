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

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.appcompat.widget.Toolbar;
import androidx.preference.PreferenceFragmentCompat;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.SettingsActivity;
import it.feio.android.omninotes.SettingsFragment;
import it.feio.android.omninotes.StatsActivity;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.shadows.ShadowDialog;

/** Screens that lost an entry when Pushbullet, location and crash reporting were removed. */
public class RemovedFeaturesScreenTest extends BaseScreenTest {

  @Test
  public void attachmentMenuHasOnlyLocalEntries() throws IOException {
    saveNote("Title", "Text", false);
    openApp();
    tapFirstNote();
    advance(1_000);

    Toolbar toolbar = activity.findViewById(R.id.toolbar);
    toolbar.getMenu().performIdentifierAction(R.id.menu_attachment, 0);
    advance(1_000);

    var dialog = ShadowDialog.getLatestDialog();
    screenshot(dialog.getWindow().getDecorView(), "attachment-menu");
    ViewGroup entries = (ViewGroup) dialog.<ViewGroup>findViewById(R.id.attachment_dialog_root)
        .getChildAt(0);
    List<String> texts = new ArrayList<>();
    for (int i = 0; i < entries.getChildCount(); i++) {
      texts.add(((TextView) entries.getChildAt(i)).getText().toString());
    }
    assertEquals(Arrays.asList(
        activity.getString(R.string.camera), activity.getString(R.string.video),
        activity.getString(R.string.files), activity.getString(R.string.record),
        activity.getString(R.string.sketch), activity.getString(R.string.timestamp)), texts);
    dialog.dismiss();
  }

  @Test
  public void savedLocationSurvivesEditing() {
    Note note = new Note();
    note.setTitle("Trip");
    note.setContent("Before");
    note.setLatitude(43.799328);
    note.setLongitude(11.171552);
    note.setAddress("Via Roma 1, Florence");
    long id = DbHelper.getInstance().updateNote(note, true).get_id();
    openApp();
    tapFirstNote();
    advance(1_000);

    activity.<TextView>findViewById(R.id.detail_content).setText("After");
    pressBack();
    waitUntil("the edit is saved",
        () -> "After".equals(DbHelper.getInstance().getNote(id).getContent()));

    Note saved = DbHelper.getInstance().getNote(id);
    assertEquals(43.799328, saved.getLatitude(), 0);
    assertEquals(11.171552, saved.getLongitude(), 0);
    assertEquals("Via Roma 1, Florence", saved.getAddress());
  }

  @Test
  public void privacySettingsHaveOnlyFileLogging() throws IOException {
    var settings = openSettings("settings_privacy");
    assertEquals(1, settings.getPreferenceScreen().getPreferenceCount());
    assertEquals("settings_enable_file_logging",
        settings.getPreferenceScreen().getPreference(0).getKey());
  }

  @Test
  public void notificationSettingsHaveNoListener() throws Exception {
    var settings = openSettings("settings_notifications");
    assertEquals(null, settings.findPreference("settings_notification_service_listener"));
    assertEquals("settings_notification_snooze_delay",
        settings.findPreference("settings_notification_snooze_delay").getKey());
  }

  @Test
  public void behaviourSettingsOpenWithoutAutomaticLocation() throws IOException {
    var settings = openSettings("settings_behaviors");
    assertEquals(null, settings.findPreference("settings_auto_location"));
    assertEquals("settings_max_video_size",
        settings.findPreference("settings_max_video_size").getKey());
  }

  @Test
  public void statisticsOpen() throws IOException {
    saveNote("Title", "two words", false);
    try (var stats = Robolectric.buildActivity(StatsActivity.class).setup()) {
      TextView total = stats.get().findViewById(R.id.stat_notes_total);
      waitUntil("the statistics are shown", () -> "1".contentEquals(total.getText()));
      screenshot(stats.get().getWindow().getDecorView(), "statistics");
    }
  }

  private PreferenceFragmentCompat openSettings(String xmlName) throws IOException {
    var settings = Robolectric.buildActivity(SettingsActivity.class).setup().get();
    var fragment = new SettingsFragment();
    Bundle arguments = new Bundle();
    arguments.putString(SettingsFragment.XML_NAME, xmlName);
    fragment.setArguments(arguments);
    settings.getSupportFragmentManager().beginTransaction()
        .replace(R.id.content_frame, fragment).commitNow();
    advance(1_000);
    screenshot(settings.getWindow().getDecorView(), xmlName);
    return fragment;
  }
}
