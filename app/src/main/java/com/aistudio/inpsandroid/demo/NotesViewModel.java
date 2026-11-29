package com.aistudio.inpsandroid.demo;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.isaiahnoelpulidosalazar.inpsandroid.core.concurrent.MainThread;
import com.isaiahnoelpulidosalazar.inpsandroid.core.database.EasySQL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Activity-scoped shared ViewModel owning the {@link EasySQL} notes database, a single-thread I/O
 * executor, and observable {@link LiveData} snapshots surviving configuration changes.
 */
public class NotesViewModel extends AndroidViewModel {

  static final String TABLE_NOTES = "notes";
  static final String COL_TEXT = "body";

  private final EasySQL easySQL;
  private final ExecutorService io;
  private final MutableLiveData<List<String>> notes =
      new MutableLiveData<>(Collections.emptyList());

  /** Creates the production ViewModel backed by {@code inps_demo.db}. */
  public NotesViewModel(@NonNull Application application) {
    this(
        application,
        new EasySQL(application, "inps_demo.db"),
        Executors.newSingleThreadExecutor(),
        true);
  }

  @VisibleForTesting
  NotesViewModel(
      @NonNull Application application,
      @NonNull EasySQL easySQL,
      @NonNull ExecutorService io,
      boolean autoLoad) {
    super(application);
    this.easySQL = easySQL;
    this.io = io;
    if (autoLoad) {
      ensureInitialized();
    }
  }

  /** Returns an observable list of stored note strings. */
  @NonNull
  public LiveData<List<String>> getNotes() {
    return notes;
  }

  /** Inserts {@code note} on the background executor and posts the updated note list. */
  public void add(@NonNull String note, @Nullable Runnable onSaved) {
    io.execute(
        () -> {
          ensureTableExists();
          easySQL.insert(TABLE_NOTES, Collections.singletonMap(COL_TEXT, note));
          notes.postValue(queryAll());
          if (onSaved != null) {
            MainThread.post(onSaved);
          }
        });
  }

  /** Deletes matching {@code note} rows on the background executor and posts updated notes. */
  public void delete(@NonNull String note) {
    io.execute(
        () -> {
          ensureTableExists();
          easySQL.delete(TABLE_NOTES, COL_TEXT, note);
          notes.postValue(queryAll());
        });
  }

  /** Atomically clears the notes table and inserts default sample entries in one transaction. */
  public void reseed() {
    io.execute(
        () -> {
          ensureTableExists();
          easySQL.inTransaction(
              () -> {
                easySQL.clearTable(TABLE_NOTES);
                insertSeedNotes();
              });
          notes.postValue(queryAll());
        });
  }

  private void ensureInitialized() {
    io.execute(
        () -> {
          ensureTableExists();
          List<String> loaded = queryAll();
          if (loaded.isEmpty()) {
            easySQL.inTransaction(this::insertSeedNotes);
            loaded = queryAll();
          }
          notes.postValue(loaded);
        });
  }

  private void ensureTableExists() {
    Map<String, String> cols = new LinkedHashMap<>();
    cols.put("id", "INTEGER PRIMARY KEY AUTOINCREMENT");
    cols.put(COL_TEXT, "TEXT NOT NULL");
    easySQL.createTable(TABLE_NOTES, cols);
  }

  private void insertSeedNotes() {
    Application app = getApplication();
    easySQL.insert(
        TABLE_NOTES, Collections.singletonMap(COL_TEXT, app.getString(R.string.seed_note_1)));
    easySQL.insert(
        TABLE_NOTES, Collections.singletonMap(COL_TEXT, app.getString(R.string.seed_note_2)));
    easySQL.insert(
        TABLE_NOTES,
        Collections.singletonMap(
            COL_TEXT,
            app.getString(R.string.seed_note_3_format, app.getString(R.string.docs_version))));
  }

  private List<String> queryAll() {
    List<Map<String, Object>> rows = easySQL.selectAll(TABLE_NOTES);
    List<String> loaded = new ArrayList<>(rows.size());
    for (Map<String, Object> row : rows) {
      Object val = row.get(COL_TEXT);
      if (val != null) {
        loaded.add(val.toString());
      }
    }
    return Collections.unmodifiableList(loaded);
  }

  @Override
  protected void onCleared() {
    super.onCleared();
    io.shutdown();
    try {
      if (!io.awaitTermination(2, TimeUnit.SECONDS)) {
        io.shutdownNow();
      }
    } catch (InterruptedException e) {
      io.shutdownNow();
      Thread.currentThread().interrupt();
    }
    easySQL.close();
  }
}
