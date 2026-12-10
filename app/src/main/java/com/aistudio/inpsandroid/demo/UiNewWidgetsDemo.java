package com.aistudio.inpsandroid.demo;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import com.aistudio.inpsandroid.demo.databinding.FragmentUiBinding;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedBanner;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Coordinates interactive showcase logic for {@code RoundedConstraintLayout}, {@code
 * RoundedEditText}, and all Phase 1–4 UI components inside {@link UiFragment}.
 */
final class UiNewWidgetsDemo {

  static final String DEMO_VALID_OTP = "123456";

  private static final String STATE_CONSTRAINT_OUTPUT = "state_constraint_output";
  private static final String STATE_FORM_OUTPUT = "state_form_output";
  private static final String STATE_NAV_OUTPUT = "state_nav_output";
  private static final String STATE_LOADING_OUTPUT = "state_loading_output";
  private static final String STATE_COMPOSITE_OUTPUT = "state_composite_output";

  private static final List<String> STYLE_PRESETS =
      Arrays.asList(
          "System Default",
          "Glass Translucent",
          "High Contrast",
          "Compact Pill",
          "Emerald Accent",
          "Midnight Slate");

  private static final List<String> ALL_UI_COMPONENTS =
      Arrays.asList(
          "RoundedButton",
          "RoundedCheckBox",
          "RoundedSwitch",
          "RoundedEditText",
          "RoundedDropdown",
          "RoundedSearchBar",
          "OtpInputView",
          "RoundedLinearLayout",
          "RoundedConstraintLayout",
          "ExpandableCard",
          "RoundedSegmentedControl",
          "RoundedBanner",
          "RoundedProgressBar",
          "ShimmerPlaceholder",
          "RoundedAlertDialog",
          "RoundedBottomSheet",
          "SimpleList",
          "FlippableImageView",
          "Fullscreen",
          "Drawables");

  private FragmentUiBinding binding;
  @Nullable private RoundedBanner activeBanner;

  void bind(
      @NonNull FragmentUiBinding binding,
      @NonNull Context context,
      @Nullable Activity activity,
      @NonNull BiConsumer<String, String> showInfoDialog,
      @Nullable Bundle savedInstanceState) {
    this.binding = binding;

    setupConstraintEditSection(context);
    setupFormControlsSection(context);
    setupNavigationFeedbackSection(context, activity);
    setupLoadingSection(context);
    setupCompositeSection(context, showInfoDialog);

    restoreSavedOutput(savedInstanceState);
  }

  void syncAfterViewStateRestored() {
    if (binding == null) {
      return;
    }
    binding.uiComponentDropdown.setSearchEnabled(binding.uiSwitchSearchFilter.isChecked());
    syncLoadingButtonLabels();
    syncOtpMaskButtonLabel();
  }

  void saveState(@NonNull Bundle outState) {
    if (binding == null) {
      return;
    }
    outState.putCharSequence(STATE_CONSTRAINT_OUTPUT, binding.uiConstraintOutput.getText());
    outState.putCharSequence(STATE_FORM_OUTPUT, binding.uiFormControlsOutput.getText());
    outState.putCharSequence(STATE_NAV_OUTPUT, binding.uiNavFeedbackOutput.getText());
    outState.putCharSequence(STATE_LOADING_OUTPUT, binding.uiLoadingOutput.getText());
    outState.putCharSequence(STATE_COMPOSITE_OUTPUT, binding.uiCompositeOutput.getText());
  }

  void unbind() {
    if (activeBanner != null) {
      activeBanner.setOnDismissListener(null);
      activeBanner.dismissImmediately();
      activeBanner = null;
    }
    binding = null;
  }

  private void setupConstraintEditSection(@NonNull Context context) {
    binding.btnPreviewEditText.setOnClickListener(
        v -> {
          CharSequence raw = binding.uiQuickEditText.getText();
          String text = raw == null ? "" : raw.toString().trim();
          if (text.isEmpty()) {
            text = context.getString(R.string.ui_constraint_default_text);
            binding.uiQuickEditText.setText(text);
          }
          binding.uiConstraintOutput.setText(
              context.getString(R.string.ui_constraint_output_format, text, text.length()));
        });
  }

  private void setupFormControlsSection(@NonNull Context context) {
    binding.uiComponentDropdown.setItems(STYLE_PRESETS);

    binding.uiSwitchLive.setOnCheckedChangeListener(
        (sw, checked) -> updateFormControlsOutput(context));
    binding.uiSwitchSearchFilter.setOnCheckedChangeListener(
        (sw, enabled) -> {
          binding.uiComponentDropdown.setSearchEnabled(enabled);
          updateFormControlsOutput(context);
        });
    binding.uiComponentDropdown.setOnItemSelectedListener(
        (index, value) -> updateFormControlsOutput(context));
  }

  private void setupNavigationFeedbackSection(
      @NonNull Context context, @Nullable Activity activity) {
    binding.uiSegmentedControl.setOnSegmentSelectedListener(
        (index, label) -> {
          if (binding == null) {
            return;
          }
          String placementName = index == 1 ? "BOTTOM" : "TOP";
          binding.uiNavFeedbackOutput.setText(
              context.getString(
                  R.string.ui_nav_feedback_segment_format, index + 1, label, placementName));
        });

    binding.btnShowBannerSolid.setOnClickListener(v -> launchDemoBanner(context, activity, false));
    binding.btnShowBannerTranslucent.setOnClickListener(
        v -> launchDemoBanner(context, activity, true));
  }

  private void launchDemoBanner(
      @NonNull Context context, @Nullable Activity activity, boolean translucent) {
    if (binding == null || activity == null) {
      return;
    }
    if (activeBanner != null) {
      activeBanner.setOnDismissListener(null);
      activeBanner.dismissImmediately();
      activeBanner = null;
    }

    int segmentIndex = binding.uiSegmentedControl.getSelectedIndex();
    RoundedBanner.Placement placement =
        segmentIndex == 1 ? RoundedBanner.Placement.BOTTOM : RoundedBanner.Placement.TOP;
    String styleLabel =
        context.getString(
            translucent ? R.string.ui_banner_translucent_label : R.string.ui_banner_solid_label);
    String message = context.getString(R.string.ui_banner_msg_format, styleLabel, placement.name());

    RoundedBanner banner =
        new RoundedBanner(context)
            .setMessage(message)
            .setPlacement(placement)
            .setTranslucent(translucent)
            .setCornerRadiusDp(16f)
            .setAutoDismissDurationMs(3500L);

    if (segmentIndex == 2) {
      banner.setAction(
          context.getString(R.string.ui_banner_action_undo),
          actionView -> {
            if (binding != null) {
              binding.uiNavFeedbackOutput.setText(R.string.ui_nav_feedback_banner_action_clicked);
            }
            banner.dismiss();
          });
    }

    banner.setOnDismissListener(
        dismissed -> {
          if (activeBanner == dismissed) {
            activeBanner = null;
          }
          if (binding != null) {
            binding.uiNavFeedbackOutput.setText(R.string.ui_nav_feedback_banner_dismissed);
          }
        });

    activeBanner = banner;
    banner.showIn(activity);
    binding.uiNavFeedbackOutput.setText(
        context.getString(
            R.string.ui_nav_feedback_banner_shown_format, styleLabel, placement.name()));
  }

  private void setupLoadingSection(@NonNull Context context) {
    binding.btnProgressStep.setOnClickListener(
        v -> {
          if (binding.uiProgressBar.isIndeterminate()) {
            binding.uiProgressBar.setIndeterminate(false);
          }
          int current = binding.uiProgressBar.getProgress();
          int max = binding.uiProgressBar.getMax();
          int next = current >= max ? 0 : Math.min(max, current + 25);
          binding.uiProgressBar.setProgress(next);
          syncLoadingStateUi(context);
        });

    binding.btnProgressMode.setOnClickListener(
        v -> {
          binding.uiProgressBar.setIndeterminate(!binding.uiProgressBar.isIndeterminate());
          syncLoadingStateUi(context);
        });

    binding.btnToggleShimmer.setOnClickListener(
        v -> {
          if (binding.uiShimmerContainer.isShimmerEnabled()) {
            binding.uiShimmerContainer.stopShimmer();
          } else {
            binding.uiShimmerContainer.startShimmer();
          }
          syncLoadingStateUi(context);
        });
  }

  private void setupCompositeSection(
      @NonNull Context context, @NonNull BiConsumer<String, String> showInfoDialog) {
    binding.uiExpandableCard.setOnExpandedChangeListener(
        (card, expanded) -> updateCompositeOutput(context, null));

    binding.uiOtpInput.setOnCodeChangeListener(code -> updateCompositeOutput(context, null));
    binding.uiOtpInput.setOnCodeCompleteListener(code -> verifyOtp(context, code));

    binding.btnOtpVerify.setOnClickListener(v -> verifyOtp(context, binding.uiOtpInput.getCode()));
    binding.btnOtpMask.setOnClickListener(
        v -> {
          boolean masked = !binding.uiOtpInput.isMaskInput();
          binding.uiOtpInput.setMaskInput(masked);
          syncOtpMaskButtonLabel();
        });
    binding.btnOtpClear.setOnClickListener(
        v -> {
          binding.uiOtpInput.clear();
          updateCompositeOutput(context, R.string.ui_otp_state_pending);
        });

    binding.uiSearchBar.attachSimpleList(binding.uiSearchResultList, ALL_UI_COMPONENTS);
    binding.uiSearchBar.setOnQueryChangeListener(query -> updateCompositeOutput(context, null));
    binding.uiSearchResultList.setOnItemClickListener(
        pos -> {
          List<String> matches = binding.uiSearchResultList.getItems();
          if (pos >= 0 && pos < matches.size()) {
            String component = matches.get(pos);
            showInfoDialog.accept(
                component, context.getString(R.string.ui_list_row_selected_format, component));
          }
        });
  }

  private void verifyOtp(@NonNull Context context, @NonNull String code) {
    if (DEMO_VALID_OTP.equals(code)) {
      binding.uiOtpInput.setInvalid(false);
      updateCompositeOutput(context, R.string.ui_otp_state_valid);
    } else {
      binding.uiOtpInput.setInvalid(true);
      updateCompositeOutput(context, R.string.ui_otp_state_invalid);
    }
  }

  private void restoreSavedOutput(@Nullable Bundle savedInstanceState) {
    if (savedInstanceState == null) {
      return;
    }
    CharSequence constraintOut = savedInstanceState.getCharSequence(STATE_CONSTRAINT_OUTPUT);
    if (constraintOut != null) {
      binding.uiConstraintOutput.setText(constraintOut);
    }
    CharSequence formOut = savedInstanceState.getCharSequence(STATE_FORM_OUTPUT);
    if (formOut != null) {
      binding.uiFormControlsOutput.setText(formOut);
    }
    CharSequence navOut = savedInstanceState.getCharSequence(STATE_NAV_OUTPUT);
    if (navOut != null) {
      binding.uiNavFeedbackOutput.setText(navOut);
    }
    CharSequence loadingOut = savedInstanceState.getCharSequence(STATE_LOADING_OUTPUT);
    if (loadingOut != null) {
      binding.uiLoadingOutput.setText(loadingOut);
    }
    CharSequence compositeOut = savedInstanceState.getCharSequence(STATE_COMPOSITE_OUTPUT);
    if (compositeOut != null) {
      binding.uiCompositeOutput.setText(compositeOut);
    }
  }

  private void updateFormControlsOutput(@NonNull Context context) {
    if (binding == null) {
      return;
    }
    String selected = binding.uiComponentDropdown.getSelectedValue();
    String selectedLabel =
        selected != null ? selected : context.getString(R.string.ui_dropdown_none);
    binding.uiFormControlsOutput.setText(
        context.getString(
            R.string.ui_form_controls_output_format,
            binding.uiSwitchLive.isChecked(),
            binding.uiSwitchSearchFilter.isChecked(),
            selectedLabel));
  }

  private void syncLoadingStateUi(@NonNull Context context) {
    if (binding == null) {
      return;
    }
    syncLoadingButtonLabels();
    String mode =
        context.getString(
            binding.uiProgressBar.isIndeterminate()
                ? R.string.ui_loading_mode_indeterminate
                : R.string.ui_loading_mode_determinate);
    String shimmerState =
        context.getString(
            binding.uiShimmerContainer.isShimmerEnabled()
                ? R.string.ui_shimmer_active
                : R.string.ui_shimmer_paused);
    binding.uiLoadingOutput.setText(
        context.getString(
            R.string.ui_loading_output_format,
            binding.uiProgressBar.getProgress(),
            binding.uiProgressBar.getMax(),
            mode,
            shimmerState));
  }

  private void syncLoadingButtonLabels() {
    if (binding == null) {
      return;
    }
    binding.btnProgressMode.setText(
        binding.uiProgressBar.isIndeterminate()
            ? R.string.btn_progress_determinate
            : R.string.btn_progress_indeterminate);
    binding.btnToggleShimmer.setText(
        binding.uiShimmerContainer.isShimmerEnabled()
            ? R.string.btn_toggle_shimmer_pause
            : R.string.btn_toggle_shimmer_resume);
  }

  private void syncOtpMaskButtonLabel() {
    if (binding == null) {
      return;
    }
    binding.btnOtpMask.setText(
        binding.uiOtpInput.isMaskInput() ? R.string.btn_otp_mask_on : R.string.btn_otp_mask);
  }

  private void updateCompositeOutput(
      @NonNull Context context, @Nullable @StringRes Integer otpStatusOverride) {
    if (binding == null) {
      return;
    }
    String code = binding.uiOtpInput.getCode();
    int statusRes;
    if (otpStatusOverride != null) {
      statusRes = otpStatusOverride;
    } else if (binding.uiOtpInput.isInvalid()) {
      statusRes = R.string.ui_otp_state_invalid;
    } else if (DEMO_VALID_OTP.equals(code)) {
      statusRes = R.string.ui_otp_state_valid;
    } else {
      statusRes = R.string.ui_otp_state_pending;
    }
    binding.uiCompositeOutput.setText(
        context.getString(
            R.string.ui_composite_output_format,
            binding.uiExpandableCard.isExpanded(),
            code,
            context.getString(statusRes),
            binding.uiSearchResultList.getItems().size()));
  }
}
