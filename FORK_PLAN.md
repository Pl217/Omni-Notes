# Fork plan

What this fork changes compared with [Omni-Notes](https://github.com/federicoiosue/Omni-Notes),
why, and how each change is checked. Changes are not aimed at upstream PRs, but
upstream releases are merged in regularly, so keep edits to existing files small.

Status: everything planned here is done. The first release is 6.5.2-1.

## 1. Fork basics

- [x] Own application ID (`improved.omninotes`) and name (Omni Notes++), set in the `foss`
      flavor, so it installs beside the official app.
- [x] Build and test tooling in Docker, with screen tests that need no emulator.
- [x] GitHub Actions: test every push (`.github/workflows/main.yml`).
- [x] GitHub Actions: build, sign and publish an APK when the version is new
      (`release` in `.github/workflows/main.yml`).
- [x] Drop the SonarCloud step, which needs the upstream maintainer's token.

## 2. Bug: white screen after going back too early (fixed)

**Problem:** pressing back (toolbar or phone) while a note was opening left a
permanent white screen.

**Cause** (reproduced in `OpenNoteScreenTest`): tapping a note grew a
coloured overlay, `expanded_image`, over the whole list, and nothing hid it again.
Normally the list is rebuilt on return, which removed it. Going back during the
400 ms fade reuses the old list, with the overlay still covering it. Slow notes block
the main thread, so an early back press was handled right after the note opened, inside
that window.

- [x] Add a test that goes back immediately after opening a note, and see it fail.
- [x] Remove the zoom overlay from the list. The same look is now drawn by the note itself
      (`NoteSheetLayout`), so nothing can stay behind on the list.

**Done when:** the test passes, and repeated fast open/back always shows the list.

## 3. Slow opening and scrolling

**Problem:** a 400-item checklist takes 4-5 seconds to open, scrolling is jerky, and
there is no quick way to reach the end. Small notes also open with a visible delay.

**Likely cause:** every checklist row is created before anything is shown. All notes
also fade in.

- [x] Test with 20, 100, 400 and 1,000 items that only the visible rows are created, and
      compare opening times before and after.
- [x] Shorten or remove the fade.
- [x] Create only the rows on screen (`RecyclerView`), in new files where possible.
- [x] Add jump to top/bottom and a draggable scrollbar.

**Risk (handled):** saving used to read text back from every row on screen. The item list
is now the source of truth, in the new `checklist` package.

**Measured in the simulator:** 400 items went from about 1,650 ms to 100 ms, and 1,000 from
3,640 ms to 107 ms. Length no longer matters. Not yet tried on an emulator or phone.

**Done when:** a 400-item list opens at least 10 times faster than before in the same
test, and add, edit, tick, reorder, delete, undo, rotate and save keep every item.

## 4. Search inside an opened result

Search stays global. Opening a result shows the note in a search view:

- [x] All matches highlighted, the current one more strongly, and the first scrolled into view.
- [x] Previous, next and close buttons in the top bar; the search term and a counter such as
      "3 of 12" at the bottom.
- [x] Close shows the normal note at the same place. Back returns to the results.
- [x] Works for text notes, checklists and titles.
- [x] Notes opened any other way, including from tag and "uncompleted checklists"
      filters, open normally.

The search view is read-only, so highlights can never be saved into a note. Close it to
edit or tick items.

**Also fixed:** search ran on stored text, where checklist items start with `[x] ` or
`[ ] `. Searching for "x" therefore returned lists with no visible match. SQLite's
`LIKE` also ignores case only for A-Z, so "č" did not find "Č". Results and highlights now
use the same code (`SearchMatcher`).

## 5. No crash reporting, internet, location or cloud backup

- [x] Remove ACRA, its setting and its build properties. Today it is what adds the
      internet permission.
- [x] Remove the unused HTTP download code in `StorageHelper`.
- [x] Remove Pushbullet: library, menu entry, service and permissions.
- [x] Explicitly strip `INTERNET` in the manifest, so a library cannot add it back.
- [x] Remove location: menu entry, automatic location setting, address lookup, map links
      and permissions. Keep the database columns and any data already stored.
- [x] Turn off Android backup (`allowBackup`), including phone-to-phone transfer. The
      app's own backups stay.
- [x] Remove the notification listener, since Play Protect refuses to install an app with one
      from a browser or file manager. It only made reminders that were not dismissed reappear
      after a restart, and was off by default.
- [x] Unit test (`AppPermissionsTest`) that fails if the app requests any permission not
      on its list, including `INTERNET` and location.
- [x] Run that test in GitHub Actions, and check the release APK there too
      (`.github/check-apk.sh`).

Links in notes still open in the browser. That is the browser's internet access.

## Testing

No real phone is used, only made-up notes.

- **Here:** Robolectric runs the real screens in Docker and saves screenshots to
  `omniNotes/build/screenshots`. Good for layout, behaviour and timing bugs; it cannot
  judge real speed or smoothness.
- **On every push, in GitHub Actions:** the same tests and the release build, plus the emulator
  tests on Android 16, 13 and 10. As upstream does, these skip tests marked `LargeTest`.
  Emulator tests that fail are repeated once (`.github/emulator-tests.sh`), since some depend on
  timing. The run page lists them as "Failed on the first try". One that keeps showing up there
  needs a fix. Actions are pinned to exact commits, so keep the pins when merging upstream changes
  to the workflow.

```bash
# Build the app
docker compose run --rm android ./gradlew :omniNotes:assembleFossDebug
# All unit and screen tests
docker compose run --rm android ./gradlew :omniNotes:testFossDebugUnitTest
# Screen tests only
docker compose run --rm android ./gradlew :omniNotes:testFossDebugUnitTest --tests '*screens*'
```

## Order

1. Fork basics
2. White-screen bug
3. Crash reporting, internet, location and cloud backup removal
4. Checklist performance and quick scrolling
5. Search view, which builds on the new checklist scrolling

## Releasing

The version in `gradle.properties` is upstream's `VERSION_NAME` plus `FORK_RELEASE`, the number of
the release based on it, such as 6.5.2-1. When a push to `personal` has a version without a tag
and all tests pass, Actions signs the app and publishes it under Releases, with the tag. It
installs over the previous version.

- To release, raise `FORK_RELEASE` and push. Without that, changes are only tested.
- After merging a new upstream version, set `FORK_RELEASE` back to 1. The merge is released.
- `personal` has to be the default branch on GitHub, or GitHub refuses the release.

The signing key is in the `release` environment on GitHub, as the secrets `KEYSTORE_BASE64`
and `KEYSTORE_PASSWORD`. **Keep a copy of the key and its password elsewhere:** GitHub never
shows them again, and without them no update can be installed over the existing app.

The SHA-256 of its certificate is public, stated in every release, and must never change:
`8f0f9f69df597c054f80fbb4ab2d9de46a8dcbc772b0c026dd8100a4b4736e2c`

## Keeping up with upstream

- `develop` mirrors upstream; `personal` holds this fork's work.
- Merge upstream releases into `personal`, then run all tests and the checklist
  data-safety checks before releasing.
- Look closely at upstream changes to `DetailFragment`, checklists, search, the
  database and the manifest.
- Avoid database format changes, so notes can move back to the official app.
