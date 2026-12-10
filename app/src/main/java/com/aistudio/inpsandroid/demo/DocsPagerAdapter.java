package com.aistudio.inpsandroid.demo;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

/** ViewPager2 adapter supplying documentation tabs driven by {@link DocsTab}. */
public class DocsPagerAdapter extends FragmentStateAdapter {

  public DocsPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
    super(fragmentActivity);
  }

  @NonNull
  @Override
  public Fragment createFragment(int position) {
    return DocsTab.fromPosition(position).createFragment();
  }

  @Override
  public int getItemCount() {
    return DocsTab.values().length;
  }

  @StringRes
  public int getTitleRes(int position) {
    return DocsTab.fromPosition(position).getTitleRes();
  }
}
