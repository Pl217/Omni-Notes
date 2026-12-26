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

package it.feio.android.omninotes.ui;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.pressImeActionButton;
import static androidx.test.espresso.action.ViewActions.pressKey;
import static androidx.test.espresso.action.ViewActions.swipeUp;
import static androidx.test.espresso.action.ViewActions.typeTextIntoFocusedView;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.hasFocus;
import static androidx.test.espresso.matcher.ViewMatchers.hasSibling;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isRoot;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;

import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import androidx.recyclerview.widget.RecyclerView;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.PerformException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.models.Note;
import java.util.ArrayList;
import java.util.List;
import org.hamcrest.Matcher;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Edits a long checklist by touch and keyboard, then checks that every item was saved. */
@RunWith(AndroidJUnit4.class)
public class ChecklistEditingTest extends BaseEspressoTest {

  private static final int ITEMS = 400;
  private static final int MAX_JUMP_ATTEMPTS = 3;
  private static final int KEYBOARD_SWITCH_MILLIS = 500;

  private final List<String> expected = new ArrayList<>();
  private Note note;

  /** The app must start after this, because it does not add new notes to a list already shown. */
  @Before
  @Override
  public void setUp() {
    for (int i = 0; i < ITEMS; i++) {
      expected.add("[ ] Item " + i);
    }
    note = new Note();
    note.setTitle("Long checklist");
    note.setContent(String.join("\n", expected));
    note.setChecklist(true);
    note = dbHelper.updateNote(note, true);
    super.setUp();
  }

  @Test
  public void longChecklistKeepsEveryItem() {
    onView(isRoot()).perform(waitVisible(R.id.list, 5000));
    selectNoteInList(0);
    onView(isRoot()).perform(waitVisible(R.id.checklist, 5000));

    onView(field("Item 1")).perform(click(), pressKey(KeyEvent.KEYCODE_MOVE_END));
    typeTextInFocusedItem(" edited");
    onView(field("Item 1 edited")).perform(pressImeActionButton());
    // On Android 8 and 10 a key pressed within milliseconds of the switch to the new item got lost
    SystemClock.sleep(KEYBOARD_SWITCH_MILLIS);
    typeTextInFocusedItem("Added");
    onView(field("Added")).check(matches(isDisplayed()));
    expected.set(1, "[ ] Item 1 edited");
    expected.add(2, "[ ] Added");
    closeSoftKeyboard();

    jumpToEnd();
    String last = "Item " + (ITEMS - 1);
    onView(field(last)).check(matches(isDisplayed()));
    onView(allOf(withId(R.id.checklist_item_checkbox), hasSibling(withText(last))))
        .perform(click());
    expected.set(ITEMS, "[x] " + last);

    navigateUp();
    onView(isRoot()).perform(waitVisible(R.id.list, 5000));
    String saved = String.join("\n", expected);
    onView(isRoot()).perform(waitForCondition("the note is saved",
        () -> saved.equals(dbHelper.getNote(note.get_id()).getContent())));
    assertEquals(saved, dbHelper.getNote(note.get_id()).getContent());
  }

  private static Matcher<View> field(String text) {
    return allOf(withId(R.id.checklist_item_text), withText(text));
  }

  private static void typeTextInFocusedItem(String text) {
    onView(allOf(withId(R.id.checklist_item_text), hasFocus()))
        .perform(typeTextIntoFocusedView(text));
  }

  /** The button hides soon after scrolling stops, which a slow emulator can miss. */
  private static void jumpToEnd() {
    for (int attempt = 1; ; attempt++) {
      onView(allOf(isAssignableFrom(RecyclerView.class), withParent(withId(R.id.checklist))))
          .perform(swipeUp());
      try {
        onView(withId(R.id.checklist_jump)).perform(click());
        return;
      } catch (NoMatchingViewException | PerformException e) {
        if (attempt == MAX_JUMP_ATTEMPTS) {
          throw e;
        }
      }
    }
  }
}
