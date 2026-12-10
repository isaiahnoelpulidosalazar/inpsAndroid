package com.aistudio.inpsandroid.demo;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.aistudio.inpsandroid.demo.databinding.FragmentUiBinding;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.Drawables;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.FlippableImageView;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedAlertDialog;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedCheckBox;
import java.util.Arrays;
import java.util.List;

/**
 * Interactive playground tab for {@code ...inpsandroid.ui} widgets: {@link RoundedCheckBox}, {@link
 * com.isaiahnoelpulidosalazar.inpsandroid.ui.SimpleList}, {@link FlippableImageView}, {@link
 * Drawables}, {@link com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedBottomSheet}, {@link
 * RoundedAlertDialog}, and {@link com.isaiahnoelpulidosalazar.inpsandroid.ui.Fullscreen}.
 */
public class UiFragment extends Fragment {

  private static final String STATE_DRAWABLES_OUTPUT = "state_drawables_output";

  private FragmentUiBinding binding;
  private NotesViewModel notesViewModel;
  private final UiNewWidgetsDemo newWidgetsDemo = new UiNewWidgetsDemo();

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentUiBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    NavigationHost.applyBottomBarPadding(binding.uiScroll);
    notesViewModel = new ViewModelProvider(requireActivity()).get(NotesViewModel.class);

    setupCheckboxes();
    setupFlippableCard(savedInstanceState);
    setupOverlays();
    setupSimpleList();
    newWidgetsDemo.bind(
        binding, requireContext(), getActivity(), this::showInfoDialog, savedInstanceState);
  }

  @Override
  public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
    super.onViewStateRestored(savedInstanceState);
    newWidgetsDemo.syncAfterViewStateRestored();
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    if (binding != null) {
      outState.putCharSequence(STATE_DRAWABLES_OUTPUT, binding.uiDrawablesOutput.getText());
    }
    newWidgetsDemo.saveState(outState);
  }

  @Override
  public void onDestroyView() {
    newWidgetsDemo.unbind();
    binding = null;
    super.onDestroyView();
  }

  private void setupCheckboxes() {
    List<RoundedCheckBox> bounceManagedCheckboxes =
        Arrays.asList(
            binding.cbBounceToggle,
            binding.cbCardSample,
            binding.cbPillSample,
            binding.cbMinimalSample,
            binding.cbListMode);

    binding.cbBounceToggle.setOnCheckedChangeListener(
        (cb, enabled) -> {
          for (RoundedCheckBox box : bounceManagedCheckboxes) {
            box.setBounceAnimationEnabled(enabled);
          }
          binding.simpleList.setBounceAnimationEnabled(enabled);
        });

    binding.cbListMode.setOnCheckedChangeListener(
        (cb, enabled) -> {
          binding.simpleList.setCheckboxesEnabled(enabled);
          updateSelectionSummary();
        });
  }

  private void setupFlippableCard(@Nullable Bundle savedInstanceState) {
    binding.flippableCard.setFrontImage(R.drawable.ic_card_front);
    binding.flippableCard.setBackImage(R.drawable.ic_card_back);

    View.OnClickListener flipAction =
        v -> {
          binding.flippableCard.flip();
          updateCardStatus();
        };
    binding.flippableCard.setOnClickListener(flipAction);
    binding.btnFlip.setOnClickListener(flipAction);

    binding.btnCycleSpeed.setText(speedLabelRes(binding.flippableCard.getSpeed()));
    binding.btnCycleSpeed.setOnClickListener(
        v -> {
          FlippableImageView.Speed next = binding.flippableCard.getSpeed().next();
          binding.flippableCard.setSpeed(next);
          binding.btnCycleSpeed.setText(speedLabelRes(next));
        });

    binding.btnCompareDrawables.setOnClickListener(v -> compareCardDrawables());

    if (savedInstanceState != null) {
      CharSequence savedOutput = savedInstanceState.getCharSequence(STATE_DRAWABLES_OUTPUT);
      if (savedOutput != null) {
        binding.uiDrawablesOutput.setText(savedOutput);
      }
    }
  }

  private void compareCardDrawables() {
    Drawable front = ContextCompat.getDrawable(requireContext(), R.drawable.ic_card_front);
    int width = front != null && front.getIntrinsicWidth() > 0 ? front.getIntrinsicWidth() : 64;
    int height = front != null && front.getIntrinsicHeight() > 0 ? front.getIntrinsicHeight() : 64;
    Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    try {
      if (front != null) {
        Canvas canvas = new Canvas(bmp);
        front.setBounds(0, 0, width, height);
        front.draw(canvas);
      }
      boolean sameFront = Drawables.equalsBitmap(requireContext(), R.drawable.ic_card_front, bmp);
      boolean frontVsBack = Drawables.equalsBitmap(requireContext(), R.drawable.ic_card_back, bmp);
      binding.uiDrawablesOutput.setText(
          getString(R.string.ui_drawables_result_format, sameFront, frontVsBack));
    } finally {
      bmp.recycle();
    }
  }

  private void setupOverlays() {
    binding.btnDialog.setOnClickListener(
        v ->
            showInfoDialog(
                getString(R.string.ui_dialog_title), getString(R.string.ui_dialog_message)));

    binding.btnBottomSheet.setOnClickListener(
        v ->
            BottomSheetDemo.show(
                requireContext(),
                binding.cbBounceToggle.isChecked(),
                note -> notesViewModel.add(note, null)));

    binding.btnFullscreen.setOnClickListener(
        v -> {
          if (getActivity() instanceof NavigationHost) {
            ((NavigationHost) getActivity()).toggleFullscreen();
          }
        });
  }

  private void setupSimpleList() {
    binding.simpleList.setOnItemClickListener(
        pos -> {
          if (!binding.simpleList.isCheckboxesEnabled()) {
            List<String> items = binding.simpleList.getItems();
            if (pos >= 0 && pos < items.size()) {
              showInfoDialog(
                  getString(R.string.ui_list_row_dialog_title),
                  getString(R.string.ui_list_row_selected_format, items.get(pos)));
            }
          }
        });

    binding.simpleList.setOnItemCheckedChangeListener(
        (pos, item, isChecked) -> updateSelectionSummary());

    binding.simpleList.setOnItemLongClickListener(
        pos -> {
          List<String> items = binding.simpleList.getItems();
          if (pos >= 0 && pos < items.size()) {
            String removed = items.get(pos);
            binding.simpleList.removeItem(pos);
            updateSelectionSummary();
            notesViewModel.delete(removed);
          }
        });

    binding.btnResetNotes.setOnClickListener(v -> notesViewModel.reseed());

    notesViewModel
        .getNotes()
        .observe(
            getViewLifecycleOwner(),
            notes -> {
              binding.simpleList.setItems(notes);
              updateSelectionSummary();
            });
  }

  private void showInfoDialog(@NonNull String title, @NonNull String message) {
    TextView body = new TextView(requireContext());
    int pad = Math.round(24 * getResources().getDisplayMetrics().density);
    body.setPadding(pad, pad / 2, pad, pad / 2);
    body.setText(message);

    RoundedAlertDialog dialog =
        new RoundedAlertDialog(requireContext()).setTitle(title).addView(body);
    dialog
        .setupRightButton(getString(R.string.dialog_btn_ok))
        .setupRightButtonOnClick(v -> dialog.dismiss());
    dialog.show();
  }

  private void updateCardStatus() {
    binding.uiDrawablesOutput.setText(
        getString(
            R.string.ui_flippable_status_format,
            binding.flippableCard.isFlipped(),
            binding.flippableCard.getSpeed().name()));
  }

  private void updateSelectionSummary() {
    if (binding == null) {
      return;
    }
    if (!binding.simpleList.isCheckboxesEnabled()) {
      binding.uiListSelectionOutput.setText(R.string.ui_list_checkbox_off);
      return;
    }
    List<String> checked = binding.simpleList.getCheckedItems();
    binding.uiListSelectionOutput.setText(
        getString(R.string.ui_list_checked_format, checked.size(), checked));
  }

  @StringRes
  private static int speedLabelRes(@NonNull FlippableImageView.Speed speed) {
    switch (speed) {
      case FAST:
        return R.string.speed_fast;
      case SLOW:
        return R.string.speed_slow;
      case NORMAL:
      default:
        return R.string.speed_normal;
    }
  }
}
