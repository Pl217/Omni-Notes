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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.SearchManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.text.SpannedString;
import android.text.style.BackgroundColorSpan;
import android.view.Menu;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.checklist.ChecklistView;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.pixlui.links.UrlCompleter;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.Test;
import org.robolectric.Robolectric;
import org.robolectric.RuntimeEnvironment;

public class SearchScreenTest extends BaseScreenTest {

  @Test
  public void databaseSearchFindsWhatIsVisible() {
    saveNote("one", "[x] mleko\n[ ] hleb", true);
    saveNote("two", "[ ] Čaj", true);
    saveNote("three", "x _ %", false);
    saveLocked("four", "čaj inside");
    assertEquals(List.of("three"), find("x"));
    assertEquals(List.of("three"), find("_"));
    assertEquals(List.of("three"), find("%"));
    assertEquals("Not in the content of locked notes", List.of("two"), find("čAJ"));
    assertEquals(List.of("four"), find("FOUR"));
    assertEquals(List.of(), find("nothing"));
    assertEquals(4, find("").size());
  }

  @Test
  public void searchFollowsTheCurrentSection() {
    saveNote("kept", "word", false);
    saveNote("gone", "word", false);
    Note gone = DbHelper.getInstance().getNotesByPattern("gone").get(0);
    DbHelper.getInstance().trashNote(gone, true);
    assertEquals(List.of("kept"), find("word"));
  }

  @Test
  public void longChecklist() throws IOException {
    openResult("Shopping", checklistWithTeaAt(400, 5, 200, 390), true, "TEA");
    assertCounter("1 of 3");
    assertCurrentVisible("Buy tea 5");
    screenshot("search-checklist-first");
    int rows = searchList().getChildCount();
    assertTrue("Created " + rows + " rows", rows > 5 && rows < 40);

    tap(R.id.search_next);
    assertCounter("2 of 3");
    assertCurrentVisible("Buy tea 200");
    screenshot("search-checklist-second");
    tap(R.id.search_next);
    assertCurrentVisible("Buy tea 390");
    tap(R.id.search_next);
    assertCounter("1 of 3");
    assertCurrentVisible("Buy tea 5");
    tap(R.id.search_previous);
    assertCounter("3 of 3");
    assertCurrentVisible("Buy tea 390");
  }

  @Test
  public void severalMatchesInOneRowAndInTheTitle() throws IOException {
    openResult("Čaj", "[ ] čaj, ČAJ\n[x] zeleni čaj\n[ ] hleb", true, "čaj");
    assertCounter("1 of 4");
    TextView title = activity.findViewById(R.id.search_title);
    int current = activity.getColor(R.color.search_current_match);
    int other = activity.getColor(R.color.search_match);
    assertEquals(List.of(current), colors(title));
    assertEquals(List.of(other, other), colors(rowText(0)));
    tap(R.id.search_next);
    tap(R.id.search_next);
    assertEquals(List.of(other), colors(title));
    assertEquals(List.of(other, current), colors(rowText(0)));
    assertEquals(List.of(other), colors(rowText(1)));
    assertEquals(List.of(), colors(rowText(2)));
    screenshot("search-title-and-rows");
  }

  @Test
  public void matchDeepInsideOneLongLine() throws IOException {
    openResult("Long", "word ".repeat(3000) + "needle " + "word ".repeat(500) + "needle", false,
        "needle");
    assertCounter("1 of 2");
    assertCurrentVisible(null);
    screenshot("search-long-line");
    tap(R.id.search_next);
    assertCurrentVisible(null);
  }

  @Test
  public void nothingCanBeChanged() {
    String content = checklistWithTeaAt(30, 2);
    openResult("Shopping", content, true, "tea");
    View row = row(2);
    assertFalse(row.findViewById(R.id.checklist_item_checkbox).isClickable());
    assertFalse(row.findViewById(R.id.checklist_item_text).isFocusable());
    assertNull(((TextView) row.findViewById(R.id.checklist_item_text)).getKeyListener());
    assertFalse(row.findViewById(R.id.checklist_item_delete).isShown());
    Note before = note();
    pressBack();
    assertResultsShown();
    assertEquals(content, note().getContent());
    assertEquals(before.getLastModification(), note().getLastModification());
  }

  @Test
  public void closeShowsTheChecklistAtTheSamePlace() throws IOException {
    String content = checklistWithTeaAt(400, 200);
    openResult("Shopping", content, true, "tea");
    int before = onScreen(rowText(200));
    screenshot("search-before-close");
    tap(R.id.search_close);
    Bitmap start = screenshot("search-after-close-start");
    advance(600);
    assertSameContent(screenshot("search-after-close"), start);
    ChecklistView checklist = activity.findViewById(R.id.checklist);
    var holder = ((RecyclerView) checklist.getChildAt(0)).findViewHolderForAdapterPosition(201);
    assertNotNull(holder);
    EditText text = holder.itemView.findViewById(R.id.checklist_item_text);
    assertEquals("Buy tea 200", text.getText().toString());
    assertEquals(0, text.getText().getSpans(0, text.length(), BackgroundColorSpan.class).length);
    assertEquals(before, onScreen(text));
    text.setText("Buy green tea");
    pressBack();
    waitUntil("the edit is saved", () -> note().getContent().contains("Buy green tea"));
    assertEquals(content.replace("Buy tea 200", "Buy green tea"), note().getContent());
    assertResultsShown();
  }

  @Test
  public void closeShowsTheTextAtTheSamePlace() throws IOException {
    String content = checklistWithTeaAt(300, 150).replaceAll("\\[.] ", "");
    openResult("Text", content, false, "tea");
    int before = onScreen(rowText(150));
    screenshot("search-text");
    tap(R.id.search_close);
    advance(600);
    screenshot("search-text-after-close");
    EditText text = activity.findViewById(R.id.detail_content);
    assertEquals(content, text.getText().toString());
    var layout = text.getLayout();
    int line = layout.getLineForOffset(content.indexOf("Buy tea 150"));
    int after = onScreen(text) + text.getTotalPaddingTop() + layout.getLineTop(line);
    assertTrue(((ScrollView) activity.findViewById(R.id.content_wrapper)).getScrollY() > 0);
    assertEquals(before, after, 2 * activity.getResources().getDisplayMetrics().density);
  }

  @Test
  public void closeOfAnUnscrolledNoteStaysAtTheTop() {
    openResult("Shopping", checklistWithTeaAt(400, 1), true, "tea");
    tap(R.id.search_close);
    advance(600);
    ChecklistView checklist = activity.findViewById(R.id.checklist);
    assertFalse(checklist.getChildAt(0).canScrollVertically(-1));
  }

  @Test
  public void rotationKeepsTheCurrentMatch() throws IOException {
    openResult("Shopping", checklistWithTeaAt(400, 5, 200, 390), true, "tea");
    tap(R.id.search_next);
    RuntimeEnvironment.setQualifiers("+land");
    controller.configurationChange();
    advance(600);
    assertCurrentVisible("Buy tea 200");
    restoreApp();
    assertCounter("2 of 3");
    assertCurrentVisible("Buy tea 200");
    screenshot("search-rotated");
    pressBack();
    assertResultsShown();
  }

  @Test
  public void lockedNoteIsNotShownAgainWithoutThePassword() {
    saveLocked("Shopping", "green tea");
    // The whole app asks for the password, so notes do not
    Prefs.edit().putBoolean("settings_password_access", true).commit();
    openApp();
    search("shop");
    openFirstResult();
    assertEquals("green tea", rowText(0).getText().toString());
    Prefs.edit().putBoolean("settings_password_access", false).commit();
    restoreApp();
    waitUntil("the search view is gone", () -> activity.findViewById(R.id.search_root) == null);
    assertNull(activity.findViewById(R.id.detail_root));
    assertNotNull(activity.findViewById(R.id.list));
  }

  @Test
  public void resultsAndDrawerWorkAfterGoingBack() {
    saveNote("Bread", "[ ] bread", true);
    openResult("Shopping", "[ ] tea", true, "tea");
    clickArrow();
    assertResultsShown();
    assertEquals(1, ((RecyclerView) activity.findViewById(R.id.list)).getAdapter().getItemCount());
    advance(1000);
    DrawerLayout drawer = activity.findViewById(R.id.drawer_layout);
    assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, drawer.getDrawerLockMode(GravityCompat.START));
    clickArrow();
    advance(1000);
    assertTrue("The button opens the drawer", drawer.isDrawerOpen(GravityCompat.START));
  }

  @Test
  public void searchTypedInTheToolbar() {
    saveNote("Shopping", "[ ] tea", true);
    openApp();
    Menu menu = activity.<Toolbar>findViewById(R.id.toolbar).getMenu();
    menu.findItem(R.id.menu_search).expandActionView();
    advance(300);
    ((SearchView) menu.findItem(R.id.menu_search).getActionView()).setQuery("tea", false);
    advance(300);
    // The simulator has no search service, which would send this when the search is submitted
    search("tea");
    openFirstResult();
    assertCounter("1 of 1");
    assertFalse(activity.findViewById(R.id.search_next).isEnabled());
    assertFalse(activity.findViewById(R.id.search_previous).isEnabled());
    assertTrue(activity.findViewById(R.id.search_close).isEnabled());
    pressBack();
    assertResultsShown();
  }

  @Test
  public void otherNotesOpenNormally() {
    saveNote("Shopping", "[ ] tea #tea", true);
    openApp();
    tapFirstNote();
    assertNull(activity.findViewById(R.id.search_root));
    pressBack();
    waitUntil("the list is back", this::isRowTextLoaded);
    advance(1000);

    var tag = new Intent(Intent.ACTION_VIEW, Uri.parse(UrlCompleter.HASHTAG_SCHEME + "#tea"))
        .addCategory(Intent.CATEGORY_BROWSABLE);
    controller.pause().newIntent(tag).resume();
    assertResultOpensNormally();

    Menu menu = activity.<Toolbar>findViewById(R.id.toolbar).getMenu();
    menu.performIdentifierAction(R.id.menu_uncomplete_checklists, 0);
    assertResultOpensNormally();
  }

  private void assertResultOpensNormally() {
    waitForResults();
    tapFirstNote();
    advance(600);
    assertNull(activity.findViewById(R.id.search_root));
    pressBack();
    waitUntil("the list is back", this::isRowTextLoaded);
    advance(1000);
  }

  private List<String> find(String pattern) {
    return DbHelper.getInstance().getNotesByPattern(pattern).stream().map(Note::getTitle)
        .collect(Collectors.toList());
  }

  private void saveLocked(String title, String content) {
    Note note = new Note();
    note.setTitle(title);
    note.setContent(content);
    note.setLocked(true);
    save(note);
  }

  private static Note note() {
    return DbHelper.getInstance().getNotesByPattern("Shopping").get(0);
  }

  private static String checklistWithTeaAt(int count, int... items) {
    String[] lines = ChecklistScreenTest.items(count).split("\n");
    for (int item : items) {
      lines[item] = lines[item].substring(0, 4) + "Buy tea " + item;
    }
    return String.join("\n", lines);
  }

  private void openResult(String title, String content, boolean checklist, String term) {
    saveNote(title, content, checklist);
    openApp();
    search(term);
    openFirstResult();
  }

  private void search(String term) {
    controller.pause().newIntent(new Intent(Intent.ACTION_SEARCH)
        .putExtra(SearchManager.QUERY, term)).resume();
  }

  /** As when Android ends the app in the background and the user comes back to it. */
  private void restoreApp() {
    var state = new Bundle();
    controller.pause().stop().saveInstanceState(state).destroy();
    Parcel parcel = Parcel.obtain();
    parcel.writeBundle(state);
    byte[] stored = parcel.marshall();
    parcel.recycle();
    parcel = Parcel.obtain();
    parcel.unmarshall(stored, 0, stored.length);
    parcel.setDataPosition(0);
    state = parcel.readBundle(getClass().getClassLoader());
    parcel.recycle();
    controller = Robolectric.buildActivity(MainActivity.class, activity.getIntent()).setup(state);
    activity = controller.get();
    advance(600);
  }

  private void openFirstResult() {
    waitForResults();
    assertTrue(listRow(0).performClick());
    waitUntil("the search view is shown", () -> activity.findViewById(R.id.search_root) != null);
    assertNull("Not the normal note", activity.findViewById(R.id.detail_root));
    advance(600);
  }

  private void waitForResults() {
    advance(100);
    waitUntil("the results are shown", () -> activity.findViewById(R.id.search_layout).isShown()
        && activity.findViewById(R.id.list).getAlpha() == 1f && isRowTextLoaded());
  }

  private void assertResultsShown() {
    waitUntil("the search view is gone", () -> activity.findViewById(R.id.search_root) == null
        && activity.findViewById(R.id.search_close) == null
        && activity.findViewById(R.id.detail_root) == null
        && activity.findViewById(R.id.list) != null);
    waitForResults();
  }

  /** Nothing of another screen may show through. Leaves out the toolbar, whose icon is animated. */
  private void assertSameContent(Bitmap expected, Bitmap actual) {
    int top = activity.findViewById(R.id.toolbar).getBottom() + 20;
    int height = expected.getHeight() - top;
    int[] first = new int[expected.getWidth() * height];
    int[] second = new int[first.length];
    expected.getPixels(first, 0, expected.getWidth(), 0, top, expected.getWidth(), height);
    actual.getPixels(second, 0, expected.getWidth(), 0, top, expected.getWidth(), height);
    int different = 0;
    for (int i = 0; i < first.length; i++) {
      different += first[i] == second[i] ? 0 : 1;
    }
    // The blinking cursor is allowed
    assertTrue(different + " different pixels", different < first.length / 1000);
  }

  private void clickArrow() {
    Toolbar toolbar = activity.findViewById(R.id.toolbar);
    for (int i = 0; i < toolbar.getChildCount(); i++) {
      if (toolbar.getChildAt(i) instanceof ImageButton) {
        toolbar.getChildAt(i).performClick();
        return;
      }
    }
    throw new AssertionError("No button");
  }

  private void tap(int button) {
    assertTrue("In the top bar", activity.findViewById(button).getParent().getParent()
        == activity.findViewById(R.id.toolbar));
    assertTrue(activity.findViewById(button).performClick());
    advance(100);
  }

  private void assertCounter(String expected) {
    assertEquals(expected,
        ((TextView) activity.findViewById(R.id.search_counter)).getText().toString());
  }

  private RecyclerView searchList() {
    return activity.findViewById(R.id.search_list);
  }

  private View row(int position) {
    var holder = searchList().findViewHolderForAdapterPosition(position);
    assertNotNull("No row at " + position, holder);
    return holder.itemView;
  }

  private TextView rowText(int position) {
    TextView item = row(position).findViewById(R.id.checklist_item_text);
    return item == null ? row(position).findViewById(R.id.search_text) : item;
  }

  private static List<Integer> colors(TextView view) {
    var text = new SpannedString(view.getText());
    return Arrays.stream(text.getSpans(0, text.length(), BackgroundColorSpan.class))
        .sorted(Comparator.comparing(text::getSpanStart))
        .map(BackgroundColorSpan::getBackgroundColor).collect(Collectors.toList());
  }

  /** Looks for the strongly highlighted text on screen. */
  private void assertCurrentVisible(String rowText) {
    int current = activity.getColor(R.color.search_current_match);
    var manager = (LinearLayoutManager) searchList().getLayoutManager();
    int found = 0;
    for (int i = manager.findFirstVisibleItemPosition(); i <= manager.findLastVisibleItemPosition();
        i++) {
      TextView view = rowText(i);
      var text = new SpannedString(view.getText());
      for (var span : text.getSpans(0, text.length(), BackgroundColorSpan.class)) {
        if (span.getBackgroundColor() != current) {
          continue;
        }
        found++;
        if (rowText != null) {
          assertEquals(rowText, text.toString());
        }
        int line = view.getLayout().getLineForOffset(text.getSpanStart(span));
        var bounds = new Rect(0, view.getLayout().getLineTop(line), 1,
            view.getLayout().getLineBottom(line));
        bounds.offset(0, view.getTotalPaddingTop());
        searchList().offsetDescendantRectToMyCoords(view, bounds);
        assertTrue("At " + bounds, bounds.top >= 0 && bounds.bottom <= searchList().getHeight());
      }
    }
    assertEquals("Strong highlights on screen", 1, found);
  }

  private static int onScreen(View view) {
    int[] location = new int[2];
    view.getLocationInWindow(location);
    return location[1];
  }
}
