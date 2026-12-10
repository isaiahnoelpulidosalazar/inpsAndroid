package com.aistudio.inpsandroid.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.Looper;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayout;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.FlippableImageView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class DemoAppTest {

  @Test
  public void mainActivityCreatesTabsWithLazyPagerDrivenByDocsTab() {
    try (ActivityController<MainActivity> controller =
        Robolectric.buildActivity(MainActivity.class).setup()) {
      MainActivity activity = controller.get();
      Shadows.shadowOf(Looper.getMainLooper()).idle();

      TabLayout tabs = activity.findViewById(R.id.docs_tabs);
      ViewPager2 pager = activity.findViewById(R.id.docs_pager);

      assertNotNull(tabs);
      assertNotNull(pager);
      assertEquals(ViewPager2.OFFSCREEN_PAGE_LIMIT_DEFAULT, pager.getOffscreenPageLimit());
      assertEquals(DocsTab.values().length, tabs.getTabCount());
      assertNotNull(pager.getAdapter());
      assertEquals(DocsTab.values().length, pager.getAdapter().getItemCount());

      DocsPagerAdapter adapter = (DocsPagerAdapter) pager.getAdapter();
      assertTrue(adapter.createFragment(DocsTab.OVERVIEW.ordinal()) instanceof OverviewFragment);
      assertTrue(adapter.createFragment(DocsTab.CORE.ordinal()) instanceof CoreFragment);
      assertTrue(adapter.createFragment(DocsTab.UI.ordinal()) instanceof UiFragment);
      assertTrue(adapter.createFragment(DocsTab.EDU.ordinal()) instanceof EduFragment);
      Fragment migration = adapter.createFragment(DocsTab.MIGRATION.ordinal());
      assertTrue(migration instanceof MigrationFragment);

      activity.selectTab(DocsTab.MIGRATION);
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      assertEquals(DocsTab.MIGRATION.ordinal(), pager.getCurrentItem());

      RecyclerView migrationList = activity.findViewById(R.id.migration_recycler);
      assertNotNull(migrationList);
      assertNotNull(migrationList.getAdapter());
      assertEquals(5, migrationList.getAdapter().getItemCount());
    }
  }

  @Test
  public void flippableSpeedNextCyclesInOrder() {
    assertEquals(FlippableImageView.Speed.NORMAL, FlippableImageView.Speed.SLOW.next());
    assertEquals(FlippableImageView.Speed.FAST, FlippableImageView.Speed.NORMAL.next());
    assertEquals(FlippableImageView.Speed.SLOW, FlippableImageView.Speed.FAST.next());
  }
}
