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

package it.feio.android.omninotes.search;

import static it.feio.android.omninotes.utils.ConstantsBase.INTENT_NOTE;

import android.content.res.Configuration;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.Layout;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.OneShotPreDrawListener;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.pixplicity.easyprefs.library.Prefs;
import de.greenrobot.event.EventBus;
import it.feio.android.omninotes.MainActivity;
import it.feio.android.omninotes.NavigationDrawerFragment;
import it.feio.android.omninotes.R;
import it.feio.android.omninotes.async.bus.SwitchFragmentEvent;
import it.feio.android.omninotes.checklist.ChecklistScroller;
import it.feio.android.omninotes.databinding.FragmentSearchBinding;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.models.views.NoteSheetLayout;
import it.feio.android.omninotes.search.SearchAdapter.RowHolder;
import it.feio.android.omninotes.search.SearchedNote.Match;
import it.feio.android.omninotes.utils.KeyboardUtils;
import it.feio.android.omninotes.utils.NoteTransition;

/**
 * A note opened from the search results, with all matches highlighted. It is read-only, so that
 * nothing of this can end up in the note.
 */
public class SearchFragment extends Fragment {

  /** What {@link SearchedNote#getPlace} returned for the first visible row, and where it was. */
  public static final String PLACE = "search_place";
  public static final String PLACE_TOP = "search_place_top";

  private static final String TERM = "search_term";
  private static final String CURRENT = "search_current";
  private static final int DISABLED_ALPHA = 80;

  private FragmentSearchBinding binding;
  private LinearLayoutManager layoutManager;
  private SearchAdapter adapter;
  private SearchHighlighter highlighter;
  private Note note;
  private SearchedNote searched;
  private int current;

  public static SearchFragment create(Note note, String term) {
    var arguments = new Bundle();
    arguments.putParcelable(INTENT_NOTE, note);
    arguments.putString(TERM, term);
    var fragment = new SearchFragment();
    fragment.setArguments(arguments);
    return fragment;
  }

  @Override
  public Animation onCreateAnimation(int transit, boolean enter, int nextAnim) {
    return NoteTransition.create(this, enter, nextAnim);
  }

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    if (savedInstanceState != null) {
      current = savedInstanceState.getInt(CURRENT);
    }
  }

  @Override
  public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentSearchBinding.inflate(inflater, container, false);
    return new NoteSheetLayout(binding.getRoot());
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    setUpActivity();
    KeyboardUtils.hideKeyboard(view);
    note = loadNote();
    if (note == null) {
      view.post(this::leave);
      return;
    }
    String term = requireArguments().getString(TERM, "");
    searched = new SearchedNote(note.getTitle(), note.getContent(), note.isChecklist(), term);
    searched.setCurrentIndex(current);
    highlighter = new SearchHighlighter(requireContext(), searched, term);
    setUpList();
    SearchHighlighter.setFont(binding.searchTitle, "RobotoSlab-Bold.ttf");
    binding.searchTerm.setText(term);
    // The matches are known now, so that the buttons can be enabled or not
    setHasOptionsMenu(true);
    showCurrent();
  }

  @Override
  public void onCreateOptionsMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
    inflater.inflate(R.menu.menu_search_view, menu);
    boolean canMove = searched != null && searched.getMatchCount() > 1;
    setEnabled(menu.findItem(R.id.search_previous), canMove);
    setEnabled(menu.findItem(R.id.search_next), canMove);
  }

  private static void setEnabled(MenuItem button, boolean enabled) {
    button.setEnabled(enabled);
    button.getIcon().mutate().setAlpha(enabled ? 255 : DISABLED_ALPHA);
  }

  @Override
  public boolean onOptionsItemSelected(@NonNull MenuItem item) {
    if (binding == null || searched == null) {
      return super.onOptionsItemSelected(item);
    }
    int id = item.getItemId();
    if (id == R.id.search_previous) {
      move(-1);
    } else if (id == R.id.search_next) {
      move(1);
    } else if (id == R.id.search_close) {
      close();
    } else {
      return super.onOptionsItemSelected(item);
    }
    return true;
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    outState.putInt(CURRENT, current);
  }

  @Override
  public void onConfigurationChanged(@NonNull Configuration newConfig) {
    super.onConfigurationChanged(newConfig);
    Match match = searched == null ? null : searched.getCurrent();
    if (binding != null && match != null && layoutManager.findViewByPosition(match.row) != null) {
      // It was on screen and has to stay there after a rotation
      showCurrent();
    }
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }

  /** Same as in the normal note: back arrow, no title and no drawer. */
  private void setUpActivity() {
    var activity = (MainActivity) requireActivity();
    activity.getSupportActionBar().setDisplayShowTitleEnabled(false);
    activity.getToolbar().setNavigationOnClickListener(v -> activity.onBackPressed());
    if (!NavigationDrawerFragment.isDoublePanelActive()) {
      activity.getDrawerLayout().setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
    }
    EventBus.getDefault().post(new SwitchFragmentEvent(SwitchFragmentEvent.Direction.CHILDREN));
  }

  /**
   * Loads the note again, since it can have been changed from a notification or widget meanwhile.
   *
   * @return null if it is gone, or locked and the password has to be entered again
   */
  private Note loadNote() {
    Note opened = requireArguments().getParcelable(INTENT_NOTE);
    Note loaded = DbHelper.getInstance().getNote(opened.get_id());
    if (loaded == null || !loaded.isLocked()) {
      return loaded;
    }
    if (!opened.isPasswordChecked() && !Prefs.getBoolean("settings_password_access", false)) {
      return null;
    }
    loaded.setPasswordChecked(true);
    return loaded;
  }

  private void setUpList() {
    layoutManager = new LinearLayoutManager(requireContext());
    adapter = new SearchAdapter(searched, highlighter);
    binding.searchList.setLayoutManager(layoutManager);
    binding.searchList.setHasFixedSize(true);
    binding.searchList.setItemAnimator(null);
    binding.searchList.setAdapter(adapter);
    var scroller = new ChecklistScroller(requireContext());
    binding.searchCard.addView(scroller, new ViewGroup.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    scroller.attachTo(binding.searchList, layoutManager);
  }

  private void move(int step) {
    Match previous = searched.getCurrent();
    searched.move(step);
    if (previous.row != SearchedNote.TITLE) {
      adapter.notifyItemChanged(previous.row);
    }
    showCurrent();
  }

  private void showCurrent() {
    current = searched.getCurrentIndex();
    int count = searched.getMatchCount();
    binding.searchCounter.setText(
        getString(R.string.search_counter, count == 0 ? 0 : current + 1, count));
    binding.searchTitle.setText(highlighter.highlight(SearchedNote.TITLE, note.getTitle()));
    Match match = searched.getCurrent();
    if (match == null || match.row == SearchedNote.TITLE) {
      return;
    }
    adapter.notifyItemChanged(match.row);
    if (layoutManager.findViewByPosition(match.row) == null) {
      layoutManager.scrollToPositionWithOffset(match.row, 0);
    }
    // A row can be longer than the screen, so its line can only be found once it is laid out
    OneShotPreDrawListener.add(binding.searchList, () -> scrollToLine(match));
  }

  private void scrollToLine(Match match) {
    if (binding == null || searched.getCurrent() != match) {
      return;
    }
    var list = binding.searchList;
    var holder = (RowHolder) list.findViewHolderForAdapterPosition(match.row);
    Layout layout = holder == null ? null : holder.text.getLayout();
    if (layout == null) {
      return;
    }
    TextView text = holder.text;
    int line = layout.getLineForOffset(match.start);
    var bounds = new Rect(0, layout.getLineTop(line), 1, layout.getLineBottom(line));
    bounds.offset(0, text.getTotalPaddingTop());
    list.offsetDescendantRectToMyCoords(text, bounds);
    int margin = bounds.height();
    if (bounds.top < margin || bounds.bottom > list.getHeight() - margin) {
      list.scrollBy(0, bounds.top - list.getHeight() / 3);
    }
  }

  /** Shows the normal note at the same place. */
  private void close() {
    var place = new Bundle();
    int first = layoutManager.findFirstVisibleItemPosition();
    View row = layoutManager.findViewByPosition(first);
    if (row != null && binding.searchList.canScrollVertically(-1)) {
      place.putInt(PLACE, searched.getPlace(first));
      place.putInt(PLACE_TOP, row.getTop());
    }
    ((MainActivity) requireActivity()).switchFromSearchToDetail(note, place);
  }

  private void leave() {
    if (isAdded() && !isStateSaved()) {
      ((MainActivity) requireActivity()).leaveSearch();
    }
  }
}
