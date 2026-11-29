package com.aistudio.inpsandroid.demo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.aistudio.inpsandroid.demo.databinding.FragmentMigrationBinding;
import java.util.Arrays;
import java.util.List;

/** Tab displaying migration guides driven by a {@link DocSectionAdapter} {@code RecyclerView}. */
public class MigrationFragment extends Fragment {

  private FragmentMigrationBinding binding;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentMigrationBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    NavigationHost.applyBottomBarPadding(binding.migrationRecycler);
    binding.migrationRecycler.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.migrationRecycler.setAdapter(new DocSectionAdapter(buildSections()));
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private List<DocSection> buildSections() {
    String version = getString(R.string.docs_version);
    return Arrays.asList(
        new DocSection(
            getString(R.string.badge_upgrading_latest_format, version),
            true,
            getString(R.string.migration_latest_title_format, version),
            getString(R.string.migration_latest_desc_format, version),
            getString(R.string.migration_304_code)),
        new DocSection(
            getString(R.string.badge_upgrading_300),
            false,
            getString(R.string.migration_300_title),
            getString(R.string.migration_300_desc),
            null),
        new DocSection(
            null,
            false,
            getString(R.string.migration_section_1_title),
            null,
            getString(R.string.migration_section_1_code)),
        new DocSection(
            null,
            false,
            getString(R.string.migration_section_2_title),
            getString(R.string.migration_section_2_body),
            null),
        new DocSection(
            null,
            false,
            getString(R.string.migration_section_3_title),
            null,
            getString(R.string.migration_section_3_code)));
  }
}
