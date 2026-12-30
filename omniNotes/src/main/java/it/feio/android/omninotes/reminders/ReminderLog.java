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
package it.feio.android.omninotes.reminders;

import android.content.Context;
import android.os.Process;
import android.os.SystemClock;
import android.text.TextUtils;
import it.feio.android.omninotes.helpers.LogDelegate;
import it.feio.android.omninotes.models.Note;
import java.io.File;
import java.io.IOException;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * What happened to each reminder, kept in a file on the phone only, to find out how a phone's
 * battery saving treats them: when a reminder was set, whether its alarm arrived and how late,
 * and whether the alarms were still there when the app opened. Android deletes an app's alarms
 * only when the app is stopped.
 */
public final class ReminderLog {

  static final String FILE = "reminder-log.txt";
  /** Lines kept, the oldest go first */
  static final int KEEP = 300;
  /** An alarm this soon after the app's process started is what started it */
  private static final long STARTED_FOR_IT = 10_000L;

  private ReminderLog() {
  }

  public static synchronized void add(Context context, String event) {
    String line = time(System.currentTimeMillis()) + "  " + event;
    LogDelegate.i("Reminder log: " + event);
    try {
      File file = file(context);
      List<String> lines = readLines(file);
      lines.add(line);
      if (lines.size() > KEEP) {
        lines = lines.subList(lines.size() - KEEP, lines.size());
      }
      try (Writer out = new OutputStreamWriter(new FileOutputStream(file),
          StandardCharsets.UTF_8)) {
        for (String kept : lines) {
          out.write(kept);
          out.write('\n');
        }
      }
    } catch (IOException e) {
      LogDelegate.w("Reminder log not written", e);
    }
  }

  public static synchronized String read(Context context) {
    try {
      File file = file(context);
      return TextUtils.join("\n", readLines(file));
    } catch (IOException e) {
      LogDelegate.w("Reminder log not read", e);
      return "";
    }
  }

  public static synchronized void clear(Context context) {
    if (!file(context).delete()) {
      LogDelegate.d("Reminder log already empty");
    }
  }

  /** "#12 Doctor", enough to tell reminders apart */
  public static String describe(Note note) {
    String title = note.getTitle() == null ? "" : note.getTitle().trim();
    if (title.length() > 20) {
      title = title.substring(0, 20) + "…";
    }
    return "#" + note.get_id() + (TextUtils.isEmpty(title) ? "" : " " + title);
  }

  /** Date and time to the second, in the same format whatever the phone's language */
  public static String time(long millis) {
    return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(millis));
  }

  /** Whether the app's process was started a moment ago, so by what is happening now */
  public static boolean appJustStarted() {
    return SystemClock.uptimeMillis() - Process.getStartUptimeMillis() < STARTED_FOR_IT;
  }

  private static List<String> readLines(File file) throws IOException {
    List<String> lines = new ArrayList<>();
    if (file.exists()) {
      try (BufferedReader in = new BufferedReader(new InputStreamReader(
          new FileInputStream(file), StandardCharsets.UTF_8))) {
        for (String line = in.readLine(); line != null; line = in.readLine()) {
          lines.add(line);
        }
      }
    }
    return lines;
  }

  private static File file(Context context) {
    return new File(context.getFilesDir(), FILE);
  }
}
