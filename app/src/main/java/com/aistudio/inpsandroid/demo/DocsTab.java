package com.aistudio.inpsandroid.demo;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import java.util.function.Supplier;

/** Top-level documentation pager tabs pairing each tab title with its fragment factory. */
public enum DocsTab {
  OVERVIEW(R.string.tab_overview, OverviewFragment::new),
  CORE(R.string.tab_core, CoreFragment::new),
  UI(R.string.tab_ui, UiFragment::new),
  EDU(R.string.tab_edu, EduFragment::new),
  MIGRATION(R.string.tab_migration, MigrationFragment::new);

  @StringRes private final int titleRes;
  private final Supplier<Fragment> fragmentFactory;

  DocsTab(@StringRes int titleRes, @NonNull Supplier<Fragment> fragmentFactory) {
    this.titleRes = titleRes;
    this.fragmentFactory = fragmentFactory;
  }

  @StringRes
  public int getTitleRes() {
    return titleRes;
  }

  @NonNull
  public Fragment createFragment() {
    return fragmentFactory.get();
  }

  @NonNull
  public static DocsTab fromPosition(int position) {
    DocsTab[] tabs = values();
    if (position < 0 || position >= tabs.length) {
      return OVERVIEW;
    }
    return tabs[position];
  }
}
