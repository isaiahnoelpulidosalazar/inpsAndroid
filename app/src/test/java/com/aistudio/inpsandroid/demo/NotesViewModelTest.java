package com.aistudio.inpsandroid.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Application;
import android.os.Looper;
import androidx.annotation.NonNull;
import androidx.test.core.app.ApplicationProvider;
import com.isaiahnoelpulidosalazar.inpsandroid.core.database.EasySQL;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class NotesViewModelTest {

  private Application application;
  private TrackingDirectExecutor executor;
  private EasySQL easySQL;

  @Before
  public void setUp() {
    application = ApplicationProvider.getApplicationContext();
    executor = new TrackingDirectExecutor();
    easySQL = new EasySQL(application, null);
  }

  @Test
  public void autoSeedAddDeleteAndTransactionalReseedWorkAndCleanUp() {
    NotesViewModel vm = new NotesViewModel(application, easySQL, executor, true);
    Shadows.shadowOf(Looper.getMainLooper()).idle();

    List<String> initial = vm.getNotes().getValue();
    assertNotNull(initial);
    assertEquals(3, initial.size());
    assertTrue(initial.get(2).contains(application.getString(R.string.docs_version)));

    AtomicBoolean savedCallbackRan = new AtomicBoolean(false);
    vm.add("Custom Note", () -> savedCallbackRan.set(true));
    Shadows.shadowOf(Looper.getMainLooper()).idle();

    assertTrue(savedCallbackRan.get());
    List<String> afterAdd = vm.getNotes().getValue();
    assertNotNull(afterAdd);
    assertEquals(4, afterAdd.size());
    assertTrue(afterAdd.contains("Custom Note"));

    vm.delete("Custom Note");
    Shadows.shadowOf(Looper.getMainLooper()).idle();

    List<String> afterDelete = vm.getNotes().getValue();
    assertNotNull(afterDelete);
    assertEquals(3, afterDelete.size());
    assertFalse(afterDelete.contains("Custom Note"));

    vm.add("Temp Extra", null);
    vm.delete(application.getString(R.string.seed_note_1));
    Shadows.shadowOf(Looper.getMainLooper()).idle();

    vm.reseed();
    Shadows.shadowOf(Looper.getMainLooper()).idle();

    List<String> afterReseed = vm.getNotes().getValue();
    assertNotNull(afterReseed);
    assertEquals(3, afterReseed.size());
    assertEquals(application.getString(R.string.seed_note_1), afterReseed.get(0));

    vm.onCleared();
    assertTrue(executor.isShutdown());
  }

  private static final class TrackingDirectExecutor extends AbstractExecutorService {
    private boolean shutdown;

    @Override
    public void shutdown() {
      shutdown = true;
    }

    @NonNull
    @Override
    public List<Runnable> shutdownNow() {
      shutdown = true;
      return Collections.emptyList();
    }

    @Override
    public boolean isShutdown() {
      return shutdown;
    }

    @Override
    public boolean isTerminated() {
      return shutdown;
    }

    @Override
    public boolean awaitTermination(long timeout, @NonNull TimeUnit unit) {
      return shutdown;
    }

    @Override
    public void execute(@NonNull Runnable command) {
      command.run();
    }
  }
}
