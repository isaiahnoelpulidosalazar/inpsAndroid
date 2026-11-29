package com.aistudio.inpsandroid.demo;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.aistudio.inpsandroid.demo.databinding.FragmentEduBinding;
import com.isaiahnoelpulidosalazar.inpsandroid.edu.AreaCalculator;
import com.isaiahnoelpulidosalazar.inpsandroid.edu.sort.Sort;
import java.util.Arrays;

/**
 * Interactive playground tab for {@code ...inpsandroid.edu} modules: {@link Sort}, {@link
 * AreaCalculator}, and {@link com.isaiahnoelpulidosalazar.inpsandroid.edu.SoundSynthesizer}.
 */
public class EduFragment extends Fragment {

  private static final int[] SAMPLE_ARRAY = {42, -7, 19, 3, 25, 0, -12};
  private static final String STATE_SORT_OUTPUT = "state_sort_output";
  private static final String STATE_AREA_OUTPUT = "state_area_output";
  private static final String STATE_SOUND_OUTPUT = "state_sound_output";

  private FragmentEduBinding binding;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentEduBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    NavigationHost.applyBottomBarPadding(binding.eduScroll);
    restoreOutputState(savedInstanceState);

    binding.btnSortCounting.setOnClickListener(
        v -> showSorted("Sort.countingSort", Sort.countingSort(SAMPLE_ARRAY)));
    binding.btnSortQuick.setOnClickListener(
        v -> showSorted("Sort.quicksort", Sort.quicksort(SAMPLE_ARRAY)));
    binding.btnSortMerge.setOnClickListener(
        v -> showSorted("Sort.mergeSort", Sort.mergeSort(SAMPLE_ARRAY)));
    binding.btnSortHeap.setOnClickListener(
        v -> showSorted("Sort.heapsort", Sort.heapsort(SAMPLE_ARRAY.clone())));

    binding.btnAreaDemo.setOnClickListener(
        v -> {
          double circle = AreaCalculator.circleArea(5.0);
          double triangle = AreaCalculator.triangleArea(8.0, 6.0);
          double rect = AreaCalculator.rectangleArea(12.0, 4.5);
          double sphere = AreaCalculator.sphereSurfaceArea(3.0);
          binding.eduAreaOutput.setText(
              getString(R.string.edu_area_result_format, circle, triangle, rect, sphere));
        });

    binding.btnNoteC4.setOnClickListener(v -> playNote(60, getString(R.string.btn_note_c4)));
    binding.btnNoteE4.setOnClickListener(v -> playNote(64, getString(R.string.btn_note_e4)));
    binding.btnNoteG4.setOnClickListener(v -> playNote(67, getString(R.string.btn_note_g4)));
    binding.btnNoteC5.setOnClickListener(v -> playNote(72, getString(R.string.btn_note_c5)));
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    if (binding != null) {
      outState.putCharSequence(STATE_SORT_OUTPUT, binding.eduSortOutput.getText());
      outState.putCharSequence(STATE_AREA_OUTPUT, binding.eduAreaOutput.getText());
      outState.putCharSequence(STATE_SOUND_OUTPUT, binding.eduSoundOutput.getText());
    }
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private void restoreOutputState(@Nullable Bundle savedInstanceState) {
    if (savedInstanceState == null) {
      return;
    }
    CharSequence sort = savedInstanceState.getCharSequence(STATE_SORT_OUTPUT);
    if (sort != null) binding.eduSortOutput.setText(sort);
    CharSequence area = savedInstanceState.getCharSequence(STATE_AREA_OUTPUT);
    if (area != null) binding.eduAreaOutput.setText(area);
    CharSequence sound = savedInstanceState.getCharSequence(STATE_SOUND_OUTPUT);
    if (sound != null) binding.eduSoundOutput.setText(sound);
  }

  private void showSorted(String algorithm, int[] result) {
    binding.eduSortOutput.setText(
        getString(
            R.string.edu_sort_result_format,
            algorithm,
            Arrays.toString(SAMPLE_ARRAY),
            Arrays.toString(result)));
  }

  private void playNote(int midi, String label) {
    if (getActivity() instanceof NavigationHost) {
      double hz = ((NavigationHost) getActivity()).playMidiNote(midi);
      binding.eduSoundOutput.setText(getString(R.string.edu_sound_playing_format, label, midi, hz));
    }
  }
}
