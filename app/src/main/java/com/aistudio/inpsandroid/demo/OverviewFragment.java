package com.aistudio.inpsandroid.demo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.aistudio.inpsandroid.demo.databinding.FragmentOverviewBinding;

/** Architecture overview tab with quick-jump buttons to the interactive section tabs. */
public class OverviewFragment extends Fragment {

  private FragmentOverviewBinding binding;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentOverviewBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    NavigationHost.applyBottomBarPadding(binding.overviewScroll);

    String version = getString(R.string.docs_version);
    binding.cardOverviewGettingStarted.setDescription(
        getString(R.string.overview_description_format, version));
    binding.cardOverviewGettingStarted.setCode(
        getString(R.string.overview_gradle_snippet_format, version));

    binding.btnJumpCore.setOnClickListener(v -> selectTab(DocsTab.CORE));
    binding.btnJumpUi.setOnClickListener(v -> selectTab(DocsTab.UI));
    binding.btnJumpEdu.setOnClickListener(v -> selectTab(DocsTab.EDU));
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private void selectTab(@NonNull DocsTab tab) {
    if (getActivity() instanceof NavigationHost) {
      ((NavigationHost) getActivity()).selectTab(tab);
    }
  }
}
