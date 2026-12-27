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

package it.feio.android.omninotes.helpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.net.Uri;
import com.lazygeniouz.dfc.file.DocumentFileCompat;
import it.feio.android.omninotes.db.DbHelper;
import it.feio.android.omninotes.models.Attachment;
import it.feio.android.omninotes.models.Note;
import it.feio.android.omninotes.utils.Constants;
import it.feio.android.omninotes.utils.StorageHelper;
import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import org.apache.commons.io.FileUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

/** Imports backups the way they are written by the original Omni Notes. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class BackupImportTest {

  private static final String ORIGINAL_APP_FILES =
      "file:///storage/emulated/0/Android/data/it.feio.android.omninotes/files/";
  private static final long NOTE_ID = 1712345678901L;
  private static final String PHOTO = "20240405_213438_901.jpeg";

  @Rule
  public final TemporaryFolder storage = new TemporaryFolder();

  @Before
  public void setUp() {
    // The helper is a singleton bound to the previous test's application
    ReflectionHelpers.setStaticField(DbHelper.class, "instance", null);
  }

  @After
  public void tearDown() {
    DbHelper.getInstance().close();
  }

  @Test
  public void attachmentsOfTheOriginalAppCanBeOpened() throws IOException {
    File backup = createBackup();
    addAttachmentFile(backup, "photo");

    restore(backup);

    Attachment restored = getRestoredAttachment();
    assertEquals(Uri.fromFile(new File(StorageHelper.getAttachmentDir(), PHOTO)),
        restored.getUri());
    assertEquals("photo",
        FileUtils.readFileToString(new File(restored.getUri().getPath()), "UTF-8"));
    assertEquals("holiday.jpeg", restored.getName());
    assertEquals(Constants.MIME_TYPE_IMAGE, restored.getMime_type());
  }

  @Test
  public void restoringAgainKeepsOneWorkingAttachment() throws IOException {
    File backup = createBackup();
    addAttachmentFile(backup, "photo");

    restore(backup);
    restore(backup);

    assertTrue(new File(getRestoredAttachment().getUri().getPath()).exists());
  }

  @Test
  public void attachmentMissingInTheBackupKeepsItsPath() throws IOException {
    File backup = createBackup();
    assertTrue(new File(backup, attachmentsFolderName()).mkdir());

    assertFalse(restore(backup));

    assertEquals(Uri.parse(ORIGINAL_APP_FILES + PHOTO), getRestoredAttachment().getUri());
  }

  @Test
  public void backupWithoutAttachmentsFolderRestoresTheNotes() throws IOException {
    assertFalse(restore(createBackup()));

    assertNotNull(DbHelper.getInstance().getNote(NOTE_ID));
  }

  @Test
  public void folderOfTheOriginalAppIsUsedAsItIs() throws IOException {
    File folder = storage.newFolder("Omni Notes");

    assertEquals(Uri.fromFile(folder), chooseBackupFolder(folder));
    assertEquals(0, folder.list().length);
  }

  @Test
  public void folderOfThisAppIsUsedAsItIs() throws IOException {
    File folder = storage.newFolder(Constants.EXTERNAL_STORAGE_FOLDER);

    assertEquals(Uri.fromFile(folder), chooseBackupFolder(folder));
    assertEquals(0, folder.list().length);
  }

  @Test
  public void anyOtherFolderGetsAFolderForThisApp() throws IOException {
    File documents = storage.newFolder("Documents");
    File expected = new File(documents, Constants.EXTERNAL_STORAGE_FOLDER);

    assertEquals(Uri.fromFile(expected), chooseBackupFolder(documents));
    assertTrue(expected.isDirectory());
    assertEquals("The existing folder must be used again", Uri.fromFile(expected),
        chooseBackupFolder(documents));
    assertEquals(1, documents.list().length);
  }

  @Test
  public void onlyBackupsAreListed() throws IOException {
    File folder = storage.newFolder("Omni Notes");
    assertTrue(new File(folder, "2024.04.05-21.34").mkdir());
    assertTrue(new File(folder, Constants.EXTERNAL_STORAGE_FOLDER).mkdir());
    assertTrue(new File(folder, "notes.txt").createNewFile());

    assertEquals(Collections.singletonList("2024.04.05-21.34"),
        BackupHelper.getBackupNames(document(folder)));
  }

  /** A backup with one note, whose attachment is in the private folder of the original app. */
  private File createBackup() throws IOException {
    Attachment photo = new Attachment(NOTE_ID, Uri.parse(ORIGINAL_APP_FILES + PHOTO),
        "holiday.jpeg", 5, 0, Constants.MIME_TYPE_IMAGE);
    Note note = new Note();
    note.setCreation(NOTE_ID);
    note.setLastModification(NOTE_ID);
    note.setTitle("Holiday");
    note.setContent("");
    note.addAttachment(photo);
    File backup = storage.newFolder("2024.04.05-21.34");
    FileUtils.write(new File(backup, NOTE_ID + ".json"), note.toJSON(), "UTF-8");
    return backup;
  }

  private static void addAttachmentFile(File backup, String content) throws IOException {
    FileUtils.write(new File(new File(backup, attachmentsFolderName()), PHOTO), content, "UTF-8");
  }

  private static String attachmentsFolderName() {
    return StorageHelper.getAttachmentDir().getName();
  }

  private static boolean restore(File backup) {
    BackupHelper.restoreNotes(document(backup));
    return BackupHelper.importAttachments(document(backup), null);
  }

  private static Attachment getRestoredAttachment() {
    List<Attachment> attachments = DbHelper.getInstance().getNote(NOTE_ID).getAttachmentsList();
    assertEquals(1, attachments.size());
    return attachments.get(0);
  }

  private static Uri chooseBackupFolder(File selected) {
    return BackupHelper.getOrCreateBackupFolder(document(selected)).getUri();
  }

  private static DocumentFileCompat document(File file) {
    return DocumentFileCompat.Companion.fromFile(RuntimeEnvironment.getApplication(), file);
  }
}
