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

import static it.feio.android.omninotes.utils.ConstantsBase.PREF_NAVIGATION;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import androidx.appcompat.view.menu.ActionMenuItemView;
import androidx.appcompat.widget.ActionMenuView;
import androidx.appcompat.widget.Toolbar;
import com.pixplicity.easyprefs.library.Prefs;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Category;
import it.feio.android.omninotes.models.Note;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * What each screen's top bar shows as icons, and what it keeps in its three-dot menu. Shared icons
 * keep one order everywhere: Share, Category, Trash.
 */
public class ToolbarScreenTest extends BaseScreenTest {

  private static final String SELECTED_ONE =
      "icons [Share, Category, Trash] | menu [Add reminder, Select all, Archive, Tags]";
  private static final String SELECTED_TWO =
      "icons [Category, Trash] | menu [Add reminder, Select all, Merge, Archive, Tags]";
  private static final String EDITOR = "icons [Attachment, Share, Category, Trash] | menu [Add "
      + "tags, Enable checklist, Lock, Add shortcut, Pin note, Archive, Discard changes, Info]";

  @Test
  public void notes() {
    saveNotes(false, false);
    assertScreens("Notes", "icons [Search, Sort, Reduced view] | menu []", SELECTED_ONE,
        SELECTED_TWO, EDITOR);
  }

  @Test
  public void archive() {
    saveNotes(true, false);
    assertScreens("Archive", "icons [Search, Sort, Reduced view] | menu []",
        "icons [Share, Category, Trash] | menu [Add reminder, Select all, Restore from archive, "
            + "Tags]",
        "icons [Category, Trash] | menu [Add reminder, Select all, Merge, Restore from archive, "
            + "Tags]",
        EDITOR.replace("Pin note, Archive", "Pin note, Restore from archive"));
  }

  @Test
  public void reminders() {
    for (String title : new String[]{"A", "B"}) {
      Note note = note(title);
      note.setAlarm(System.currentTimeMillis() + 86_400_000L);
      save(note);
    }
    assertScreens("Reminders", "icons [Search, Show old reminders, Reduced view] | menu []",
        SELECTED_ONE, SELECTED_TWO, EDITOR);
  }

  @Test
  public void category() {
    Category category = DbHelper.getInstance().updateCategory(
        new Category(System.currentTimeMillis(), "Work", "", "-16776961"));
    for (String title : new String[]{"A", "B"}) {
      Note note = note(title);
      note.setCategory(category);
      save(note);
    }
    assertScreens(String.valueOf(category.getId()),
        "icons [Search, Hide archived notes, Sort, Reduced view] | menu []", SELECTED_ONE,
        SELECTED_TWO.replace("Archive, Tags", "Archive, Restore from archive, Tags"), EDITOR);
  }

  @Test
  public void trash() {
    saveNotes(false, true);
    String selected = "icons [Select all, Restore from trash, Delete] | menu []";
    assertScreens("Trash", "icons [Search, Sort, Reduced view] | menu [Empty trash]", selected,
        selected, "icons [Share, Category, Restore from trash, Delete] | menu [Attachment, Add "
            + "tags, Enable checklist, Lock, Discard changes, Info]");
  }

  @Test
  public void theViewIconSwitchesBetweenTheTwoViews() {
    saveNotes(false, false);
    openList("Notes");
    tapIcon(R.id.menu_contracted_view);
    assertEquals("icons [Search, Sort, Expanded view] | menu []", describe(toolbar()));
    tapIcon(R.id.menu_expanded_view);
    assertEquals("icons [Search, Sort, Reduced view] | menu []", describe(toolbar()));
  }

  @Test
  public void searchKeepsItsFiltersAsIcons() {
    saveNotes(false, false);
    openList("Notes");
    Menu menu = toolbar().getMenu();
    menu.findItem(R.id.menu_search).expandActionView();
    advance(500);
    assertEquals("icons [Checklist, Tags] | menu []", describe(toolbar()));
  }

  private void saveNotes(boolean archived, boolean trashed) {
    for (String title : new String[]{"A", "B"}) {
      Note note = note(title);
      note.setArchived(archived);
      note.setTrashed(trashed);
      save(note);
    }
  }

  private void assertScreens(String navigation, String list, String oneSelected,
      String twoSelected, String editor) {
    openList(navigation);
    assertEquals("The list", list, describe(toolbar()));

    assertTrue(listRow(0).performLongClick());
    advance(500);
    assertEquals("One note selected", oneSelected, describe(selectionBar()));
    assertTrue(listRow(1).performClick());
    advance(500);
    assertEquals("Two notes selected", twoSelected, describe(selectionBar()));

    // Going back from the selection would be taken for a quick second tap
    controller.pause().stop().destroy();
    openList(navigation);
    tapFirstNote();
    advance(1500);
    assertEquals("The note", editor, describe(toolbar()));
  }

  private void openList(String navigation) {
    Prefs.edit().putString(PREF_NAVIGATION, navigation).apply();
    openApp();
    advance(500);
  }

  private void tapIcon(int id) {
    // The list ignores taps on its bar that come too soon after the last one
    advance(1500);
    assertTrue(activity.findViewById(id).performClick());
    waitUntil("the list is shown again", this::isRowTextLoaded);
    advance(1000);
  }

  private Toolbar toolbar() {
    return activity.findViewById(R.id.toolbar);
  }

  private View selectionBar() {
    return activity.findViewById(androidx.appcompat.R.id.action_mode_bar);
  }

  /** "icons [A, B] | menu [C]": the icons shown in the bar, then the three-dot menu's items. */
  private static String describe(View bar) {
    ActionMenuView menuView = find(bar);
    List<String> icons = new ArrayList<>();
    List<String> overflow = new ArrayList<>();
    for (int i = 0; i < menuView.getChildCount(); i++) {
      View child = menuView.getChildAt(i);
      if (child instanceof ActionMenuItemView && child.getVisibility() == View.VISIBLE) {
        icons.add(String.valueOf(((ActionMenuItemView) child).getItemData().getTitle()));
      }
    }
    Menu menu = menuView.getMenu();
    for (int i = 0; i < menu.size(); i++) {
      MenuItem item = menu.getItem(i);
      if (item.isVisible() && !item.isActionViewExpanded()
          && !icons.contains(String.valueOf(item.getTitle()))) {
        overflow.add(String.valueOf(item.getTitle()));
      }
    }
    return "icons " + icons + " | menu " + overflow;
  }

  private static ActionMenuView find(View view) {
    if (view instanceof ActionMenuView) {
      return (ActionMenuView) view;
    }
    if (view instanceof ViewGroup) {
      for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
        ActionMenuView found = find(((ViewGroup) view).getChildAt(i));
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private static Note note(String title) {
    Note note = new Note();
    note.setTitle(title);
    note.setContent("text");
    return note;
  }
}
