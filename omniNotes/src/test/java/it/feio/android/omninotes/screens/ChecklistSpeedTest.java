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

import it.feio.android.omninotes.db.DbHelper;
import java.util.Arrays;
import org.junit.Test;

/** The times are those of a computer, not of a phone: only compare them with each other. */
public class ChecklistSpeedTest extends BaseScreenTest {

  @Test
  public void openingTimeDoesNotDependOnLength() {
    measure(20); // The first time also loads classes
    long shortList = 0;
    long longList = 0;
    for (int size : new int[]{20, 100, 400, 1000}) {
      long[] times = {measure(size), measure(size), measure(size)};
      Arrays.sort(times);
      System.out.println("OPENING " + size + " items: " + times[1] + " ms");
      shortList = size == 20 ? times[1] : shortList;
      longList = times[1];
    }
    // It was more than 5 times slower when every item had its own views
    assertTrue(longList + " ms instead of " + shortList, longList < 3 * shortList);
  }

  private long measure(int size) {
    if (controller != null) {
      controller.pause().stop().destroy();
    }
    var database = DbHelper.getInstance();
    database.getAllNotes(false).forEach(database::deleteNote);
    saveNote("List", ChecklistScreenTest.items(size), true);
    openApp();
    long start = System.nanoTime();
    tapFirstNote();
    advance(50);
    return (System.nanoTime() - start) / 1_000_000;
  }
}
