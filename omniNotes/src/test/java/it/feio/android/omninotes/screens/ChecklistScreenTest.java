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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.ChecklistView;
import it.feio.android.omninotes.db.DbHelper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.util.ReflectionHelpers;

public class ChecklistScreenTest extends BaseScreenTest {

  private ChecklistView checklist;
  private RecyclerView list;

  @Test
  public void onlyVisibleRowsAreCreated() throws IOException {
    open(items(1000));
    screenshot("checklist-long");
    int rows = list.getChildCount();
    assertTrue("Created " + rows + " rows", rows > 5 && rows < 40);
    assertEquals(items(1000), checklist.getText(true, true));
  }

  @Test
  public void everyItemSurvivesRandomEditing() {
    var random = new Random(1);
    open(items(400));
    List<String> expected = new ArrayList<>(List.of(items(400).split("\n")));
    for (int step = 0; step < 300; step++) {
      list.scrollBy(0, random.nextInt(6000) - 2500);
      advance(16);
      int position = visibleItem(random);
      int index = position - 1;
      String item = expected.get(index);
      View row = row(position);
      EditText field = row.findViewById(R.id.checklist_item_text);
      assertEquals("Shown at " + index, item.substring(4), field.getText().toString());
      // Too short to split
      switch (item.length() < 7 ? 0 : random.nextInt(5)) {
        case 0:
          field.append(" edited");
          expected.set(index, item + " edited");
          break;
        case 1:
          ((CheckBox) row.findViewById(R.id.checklist_item_checkbox)).performClick();
          expected.set(index, (item.startsWith("[x]") ? "[ ]" : "[x]") + item.substring(3));
          break;
        case 2:
          field.requestFocus();
          field.setSelection(2);
          field.onEditorAction(EditorInfo.IME_ACTION_NEXT);
          expected.set(index, item.substring(0, 6));
          expected.add(index + 1, item.substring(0, 4) + item.substring(6));
          break;
        case 3:
          field.requestFocus();
          row.findViewById(R.id.checklist_item_delete).performClick();
          expected.remove(index);
          break;
        default:
          field.requestFocus();
          row.findViewById(R.id.checklist_item_delete).performClick();
          advance(300);
          activity.findViewById(com.google.android.material.R.id.snackbar_action).performClick();
      }
      advance(300);
      assertEquals("Step " + step, String.join("\n", expected), checklist.getText(true, true));
    }
    assertSaved(String.join("\n", expected));
  }

  @Test
  public void enterSplitsItemAndMovesCursor() {
    open("[ ] HelloWorld\n[ ] Next");
    EditText field = focus(1, 5);
    field.onEditorAction(EditorInfo.IME_ACTION_NEXT);

    assertEquals("[ ] Hello\n[ ] World\n[ ] Next", checklist.getText(true, true));
    assertCursor("World", 0);
  }

  @Test
  public void enterAtEndAddsItemAndTypingGoesThere() {
    open(items(400));
    EditText field = focus(1, "Item 0".length());
    field.onEditorAction(EditorInfo.IME_ACTION_NEXT);
    checklist.getFocusedField().append("New");

    assertTrue(checklist.getText(true, true).startsWith("[x] Item 0\n[x] New\n[ ] Item 1\n"));
  }

  @Test
  public void newItemLineAddsItems() {
    open("[ ] One");
    EditText field = focus(2, 0);
    field.append("Two");
    field.onEditorAction(EditorInfo.IME_ACTION_NEXT);
    advance(300);
    checklist.getFocusedField().append("Three");
    advance(300);

    assertEquals("[ ] One\n[ ] Two\n[ ] Three", checklist.getText(true, true));
    assertSaved("[ ] One\n[ ] Two\n[ ] Three");
  }

  @Test
  public void backspaceInEmptyItemRemovesItAndKeepsTheOneAbove() {
    open("[ ] One\n[ ] \n[ ] Three");
    EditText field = focus(2, 0);
    var connection = field.onCreateInputConnection(new EditorInfo());
    connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
    advance(300);

    assertEquals("[ ] One\n[ ] Three", checklist.getText(true, true));
    assertCursor("One", 3);
  }

  @Test
  public void checkedItemMovesDownWithoutScrollingTheList() {
    Prefs.putString("settings_checked_items_behavior", "1");
    open(items(400).replace("[x]", "[ ]"));
    list.scrollBy(0, 3000);
    advance(100);
    int position = visibleItem(new Random(0));
    int first = firstVisible();
    // The first visible row is the one the list would follow
    ((CheckBox) row(first).findViewById(R.id.checklist_item_checkbox)).performClick();
    advance(1000);

    assertEquals(first, firstVisible());
    assertTrue(checklist.getText(true, true).endsWith("\n[x] Item " + (first - 1)));
    assertTrue(position >= first);
  }

  @Test
  public void draggingTheHandleMovesAnItem() {
    open(items(10));
    View handle = row(2).findViewById(R.id.checklist_item_handle);
    int[] place = new int[2];
    handle.getLocationInWindow(place);
    float x = place[0] + handle.getWidth() / 2f;
    float y = place[1] + handle.getHeight() / 2f;
    float distance = row(5).getTop() - row(2).getTop() + 5;
    drag(x, y, y + distance);
    advance(1000);

    assertEquals("Item 0,Item 2,Item 3,Item 4,Item 1,Item 5",
        String.join(",", checklist.getText(true, false).split("\n")).substring(0, 41));
  }

  @Test
  public void jumpButtonGoesToTheEndAndBack() throws IOException {
    open(items(400));
    View jump = activity.findViewById(R.id.checklist_jump);
    assertFalse("Hidden until scrolling", jump.isShown());

    list.scrollBy(0, 200);
    advance(300);
    assertTrue(jump.isShown());
    screenshot("checklist-scrolling");
    jump.performClick();
    advance(100);
    assertEquals("End of the last row", list.getHeight(),
        row(list.getAdapter().getItemCount() - 1).getBottom());
    screenshot("checklist-end");

    jump.performClick();
    advance(100);
    assertEquals("Start of the first row", 0, row(0).getTop());

    advance(3000);
    assertFalse("Hidden again", jump.isShown());
  }

  @Test
  public void listLittleTallerThanTheScreenHasOnlyTheScrollbar() {
    open(items(18));
    list.scrollBy(0, 5000);
    advance(300);
    int hidden = list.getChildAdapterPosition(list.getChildAt(0));
    assertTrue("Must scroll, but less than a screen: " + hidden, hidden > 0 && hidden < 9);
    assertEquals("The scrollbar is shown", 1, checklist.getChildAt(1).getAlpha(), 0);
    assertFalse(activity.findViewById(R.id.checklist_jump).isShown());
  }

  @Test
  public void listThatFitsHasNoScrollbar() {
    open(items(3));
    list.scrollBy(0, 100);
    advance(300);
    assertEquals(0, checklist.getChildAt(1).getAlpha(), 0);
  }

  @Test
  public void listOfAFewScreensHasOnlyTheScrollbar() {
    open(items(50));
    list.scrollBy(0, 100);
    advance(300);
    assertEquals("The scrollbar is shown", 1, checklist.getChildAt(1).getAlpha(), 0);
    assertFalse(activity.findViewById(R.id.checklist_jump).isShown());
  }

  @Test
  public void jumpButtonTurnsSlowlyAndOnlyAfterScrollingBackForAWhile() {
    open(items(400));
    View jump = activity.findViewById(R.id.checklist_jump);
    list.scrollBy(0, 3000);
    advance(300);
    assertEquals(0, jump.getRotation(), 0);

    list.scrollBy(0, -list.getHeight() / 4);
    advance(300);
    assertEquals("Scrolled back a little", 0, jump.getRotation(), 0);
    list.scrollBy(0, 50);
    list.scrollBy(0, -list.getHeight() / 4);
    advance(300);
    assertEquals("Starts counting again", 0, jump.getRotation(), 0);

    list.scrollBy(0, -list.getHeight() / 4);
    advance(100);
    assertTrue("Turning: " + jump.getRotation(),
        jump.getRotation() > 10 && jump.getRotation() < 170);
    advance(300);
    assertEquals(180, jump.getRotation(), 0);
    assertEquals("Go to start", jump.getContentDescription());
  }

  @Test
  public void scrollbarCanBeDragged() throws IOException {
    open(items(400));
    list.scrollBy(0, 50);
    advance(300);
    int[] place = new int[2];
    list.getLocationInWindow(place);
    float x = place[0] + list.getWidth() - 5;
    float grab = place[1] + 20;

    drag(x, grab, grab + list.getHeight() / 2f);
    advance(50);
    screenshot("checklist-scrollbar");
    assertTrue("At " + firstVisible(), firstVisible() > 170 && firstVisible() < 250);

    drag(x, grab + list.getHeight() / 2f, grab + list.getHeight() * 2f);
    advance(50);
    assertEquals("End of the last row", list.getHeight(),
        row(list.getAdapter().getItemCount() - 1).getBottom());
  }

  @Test
  public void scrollbarIsAsLongAsThePartOfTheListOnScreen() throws IOException {
    open(items(18));
    int[] scrolled = {0};
    list.addOnScrollListener(new RecyclerView.OnScrollListener() {
      @Override
      public void onScrolled(RecyclerView recyclerView, int dx, int dy) {
        scrolled[0] += dy;
      }
    });
    list.scrollBy(0, 5000);
    advance(300);
    screenshot("checklist-scrollbar-short");
    float height = list.getHeight();
    assertEquals(height * height / (height + scrolled[0]), thumbHeight(), 2);
    assertEquals("Ends with the list", height, thumbTop() + thumbHeight(), 1);

    int[] place = new int[2];
    list.getLocationInWindow(place);
    float grab = place[1] + height - 5;
    drag(place[0] + list.getWidth() - 5, grab, grab - height);
    advance(50);
    assertEquals("Dragged by its lower end", 0, row(0).getTop());
  }

  @Test
  public void scrollbarOfALongListStaysLongEnoughToGrab() {
    open(items(400));
    list.scrollBy(0, 100);
    advance(300);
    assertEquals(activity.getResources().getDimension(R.dimen.checklist_scrollbar_min_height),
        thumbHeight(), 0);
  }

  @Test
  public void scrollbarMovesEvenlyPastRowsOfDifferentHeights() {
    openUnevenList();
    assertThumbMovesEvenly(25);
  }

  /** Nothing above has been on screen yet when scrolling up from the end. */
  @Test
  public void scrollbarMovesEvenlyBackFromTheEnd() {
    openUnevenList();
    list.scrollBy(0, 200);
    advance(300);
    activity.findViewById(R.id.checklist_jump).performClick();
    advance(300);
    assertThumbMovesEvenly(-25);
  }

  private void openUnevenList() {
    var random = new Random(3);
    var content = new StringBuilder();
    for (int i = 0; i < 90; i++) {
      content.append(i == 0 ? "[ ] " : "\n[ ] ").append("Item ").append(i)
          .append(" with more text".repeat(random.nextInt(4) == 0 ? random.nextInt(20) : 0));
    }
    open(content.toString());
  }

  private void assertThumbMovesEvenly(int step) {
    list.scrollBy(0, step);
    advance(16);
    List<Float> places = new ArrayList<>();
    while (!isAtEdge(step > 0)) {
      assertTrue("The list must reach its edge", places.size() < 2_000);
      places.add(thumbTop());
      list.scrollBy(0, step);
      advance(16);
    }
    int steps = places.size() - 1;
    float average = (places.get(steps) - places.get(0)) / steps;
    assertTrue("The thumb must cross the screen: " + places.get(0) + " to " + places.get(steps),
        Math.abs(places.get(steps) - places.get(0)) > 0.9f * (list.getHeight() - thumbHeight()));
    for (int i = 1; i <= steps; i++) {
      assertEquals("Step " + i + " of " + steps + ", from " + places.get(i - 1), average,
          places.get(i) - places.get(i - 1), 1);
    }
  }

  private boolean isAtEdge(boolean end) {
    var holder = list.findViewHolderForAdapterPosition(
        end ? list.getAdapter().getItemCount() - 1 : 0);
    return holder != null && (end ? holder.itemView.getBottom() <= list.getHeight()
        : holder.itemView.getTop() >= 0);
  }

  private float thumbTop() {
    return ReflectionHelpers.callInstanceMethod(checklist.getChildAt(1), "thumbTop");
  }

  private float thumbHeight() {
    return ReflectionHelpers.callInstanceMethod(checklist.getChildAt(1), "thumbHeight");
  }

  @Test
  public void convertingToTextAndBackKeepsReminderAndItems() {
    open("[ ] One\n[ ] Two");
    advance(100);
    assertTrue(activity.findViewById(R.id.reminder_layout).isShown());

    menu(R.id.menu_checklist_off);
    advance(300);
    EditText text = activity.findViewById(R.id.detail_content);
    assertTrue(text.isShown());
    assertFalse(checklist.isShown());
    assertEquals("One\nTwo", text.getText().toString());
    assertTrue(activity.findViewById(R.id.reminder_layout).isShown());
    text.append("\nThree");

    menu(R.id.menu_checklist_on);
    advance(300);
    assertTrue(checklist.isShown());
    assertFalse(text.isShown());
    assertTrue(activity.findViewById(R.id.reminder_layout).isShown());
    assertSaved("[ ] One\n[ ] Two\n[ ] Three");
  }

  @Test
  public void attachmentsAreShownAbove() {
    assertAttachmentsShown(false);
  }

  @Test
  public void attachmentsAreShownBelow() {
    assertAttachmentsShown(true);
  }

  private void assertAttachmentsShown(boolean below) {
    Prefs.putBoolean("settings_attachments_on_bottom", below);
    open(items(3));
    View attachments = list.findContainingItemView(activity.findViewById(R.id.gridview));
    assertEquals(below ? list.getAdapter().getItemCount() - 1 : 0,
        list.getChildAdapterPosition(attachments));
  }

  @Test
  public void rotatingKeepsEdits() {
    open(items(400));
    focus(2, 0).append(" edited");
    RuntimeEnvironment.setQualifiers("+land");
    controller.configurationChange(activity.getResources().getConfiguration());
    advance(500);

    checklist = activity.findViewById(R.id.checklist);
    assertTrue(checklist.getWidth() > checklist.getHeight());
    assertSaved(items(400).replace("Item 1\n", "Item 1 edited\n"));
  }

  @Test
  public void openingAndClosingDoesNotChangeTheNote() {
    open(items(400));
    var before = DbHelper.getInstance().getAllNotes(false).get(0).getLastModification();
    pressBack();
    waitUntil("the note is closed", () -> activity.findViewById(R.id.detail_root) == null);
    var note = DbHelper.getInstance().getAllNotes(false).get(0);
    assertEquals(items(400), note.getContent());
    assertEquals(before, note.getLastModification());
  }

  private void open(String content) {
    saveNote("List", content, true);
    openApp();
    tapFirstNote();
    advance(500);
    checklist = activity.findViewById(R.id.checklist);
    list = (RecyclerView) checklist.getChildAt(0);
    assertTrue(checklist.isShown());
  }

  private void menu(int item) {
    advance(1000); // Taps soon after another are ignored
    activity.<Toolbar>findViewById(R.id.toolbar).getMenu().performIdentifierAction(item, 0);
  }

  private void assertSaved(String expected) {
    pressBack();
    waitUntil("the note is saved", () -> expected.equals(
        DbHelper.getInstance().getAllNotes(false).get(0).getContent()));
  }

  private View row(int position) {
    var holder = list.findViewHolderForAdapterPosition(position);
    assertNotNull("No row at " + position, holder);
    return holder.itemView;
  }

  private int firstVisible() {
    return ((LinearLayoutManager) list.getLayoutManager()).findFirstVisibleItemPosition();
  }

  /** Position of a random visible item, leaving out the "new item" line and what is around it. */
  private int visibleItem(Random random) {
    int last = Math.min(list.getAdapter().getItemCount() - 5,
        ((LinearLayoutManager) list.getLayoutManager()).findLastVisibleItemPosition());
    int first = Math.max(1, Math.min(firstVisible(), last));
    return first + random.nextInt(last - first + 1);
  }

  private EditText focus(int position, int cursor) {
    EditText field = row(position).findViewById(R.id.checklist_item_text);
    field.requestFocus();
    field.setSelection(cursor);
    return field;
  }

  private void assertCursor(String text, int cursor) {
    EditText field = checklist.getFocusedField();
    assertNotNull(field);
    assertEquals(text, field.getText().toString());
    assertEquals(cursor, field.getSelectionStart());
  }

  private void drag(float x, float fromY, float toY) {
    long start = SystemClock.uptimeMillis();
    touch(MotionEvent.ACTION_DOWN, start, x, fromY);
    for (int i = 1; i <= 20; i++) {
      advance(16);
      touch(MotionEvent.ACTION_MOVE, start, x, fromY + (toY - fromY) * i / 20);
    }
    advance(16);
    touch(MotionEvent.ACTION_UP, start, x, toY);
  }

  private void touch(int action, long start, float x, float y) {
    var event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, y, 0);
    ((ViewGroup) activity.getWindow().getDecorView()).dispatchTouchEvent(event);
    event.recycle();
  }

  static String items(int count) {
    var content = new StringBuilder();
    for (int i = 0; i < count; i++) {
      content.append(i == 0 ? "" : "\n").append(i % 3 == 0 ? "[x] " : "[ ] ").append("Item ")
          .append(i);
    }
    return content.toString();
  }
}
