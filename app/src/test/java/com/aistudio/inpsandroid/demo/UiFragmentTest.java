package com.aistudio.inpsandroid.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.TextView;
import androidx.fragment.app.FragmentActivity;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.ExpandableCard;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.OtpInputView;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedBanner;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedCheckBox;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedConstraintLayout;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedDropdown;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedEditText;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedProgressBar;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedSearchBar;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedSegmentedControl;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedSwitch;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.ShimmerPlaceholder;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.SimpleList;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class UiFragmentTest {

  public static class UiHostActivity extends FragmentActivity implements NavigationHost {
    boolean fullscreenToggled;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(R.style.Theme_InpsAndroidDemo);
      super.onCreate(savedInstanceState);
      if (savedInstanceState == null) {
        getSupportFragmentManager()
            .beginTransaction()
            .replace(android.R.id.content, new UiFragment(), "ui")
            .commitNow();
      }
    }

    @Override
    public void selectTab(DocsTab tab) {}

    @Override
    public void toggleFullscreen() {
      fullscreenToggled = true;
    }

    @Override
    public double playMidiNote(int midi) {
      return 0;
    }
  }

  @Test
  public void bottomSheetInteractionsAddNoteAndDismissCleanly() {
    try (ActivityController<UiHostActivity> controller =
        Robolectric.buildActivity(UiHostActivity.class).setup()) {
      UiHostActivity activity = controller.get();
      UiFragment fragment =
          (UiFragment) activity.getSupportFragmentManager().findFragmentByTag("ui");
      assertNotNull(fragment);
      Shadows.shadowOf(Looper.getMainLooper()).idle();

      SimpleList list = fragment.requireView().findViewById(R.id.simple_list);
      int beforeCount = list.getItems().size();

      fragment.requireView().findViewById(R.id.btn_bottom_sheet).performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();

      Dialog dialog = ShadowDialog.getLatestDialog();
      assertNotNull(dialog);
      assertTrue(dialog.isShowing());

      RoundedCheckBox handleCheck = dialog.findViewById(R.id.sheet_cb_show_handle);
      View handleArea =
          dialog.findViewById(
              com.isaiahnoelpulidosalazar.inpsandroid.R.id.inps_rounded_bottom_sheet_handle_area);
      assertNotNull(handleCheck);
      assertNotNull(handleArea);
      handleCheck.performClick();
      assertEquals(View.GONE, handleArea.getVisibility());

      RoundedEditText noteInput = dialog.findViewById(R.id.sheet_note_input);
      assertNotNull(noteInput);
      noteInput.setText("Added from bottom sheet");

      View applyButton =
          dialog.findViewById(
              com.isaiahnoelpulidosalazar.inpsandroid.R.id
                  .inps_rounded_bottom_sheet_primary_button);
      assertNotNull(applyButton);
      applyButton.performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();

      assertFalse(dialog.isShowing());
      assertEquals(beforeCount + 1, list.getItems().size());
      assertTrue(list.getItems().contains("Added from bottom sheet"));
    }
  }

  @Test
  public void simpleListCheckboxesBounceToggleAndResetNotesWork() {
    try (ActivityController<UiHostActivity> controller =
        Robolectric.buildActivity(UiHostActivity.class).setup()) {
      UiHostActivity activity = controller.get();
      UiFragment fragment =
          (UiFragment) activity.getSupportFragmentManager().findFragmentByTag("ui");
      assertNotNull(fragment);
      Shadows.shadowOf(Looper.getMainLooper()).idle();

      RoundedCheckBox bounceToggle = fragment.requireView().findViewById(R.id.cb_bounce_toggle);
      RoundedCheckBox cardSample = fragment.requireView().findViewById(R.id.cb_card_sample);
      RoundedCheckBox listMode = fragment.requireView().findViewById(R.id.cb_list_mode);
      SimpleList simpleList = fragment.requireView().findViewById(R.id.simple_list);
      TextView selectionOutput = fragment.requireView().findViewById(R.id.ui_list_selection_output);

      bounceToggle.performClick();
      assertFalse(bounceToggle.isChecked());
      assertFalse(cardSample.isBounceAnimationEnabled());
      assertFalse(simpleList.isBounceAnimationEnabled());

      simpleList.measure(
          View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
          View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY));
      simpleList.layout(0, 0, 800, 600);
      android.view.ViewGroup recyclerView = (android.view.ViewGroup) simpleList.getChildAt(0);
      View firstRow = recyclerView.getChildAt(0);
      assertNotNull(firstRow);
      firstRow.performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      assertTrue(selectionOutput.getText().toString().contains("Checked (1)"));

      listMode.performClick();
      assertFalse(simpleList.isCheckboxesEnabled());
      assertEquals(
          activity.getString(R.string.ui_list_checkbox_off), selectionOutput.getText().toString());

      // Single-action info dialog (Close button removed; OK button only)
      fragment.requireView().findViewById(R.id.btn_dialog).performClick();
      Dialog alert = ShadowDialog.getLatestDialog();
      assertNotNull(alert);
      assertTrue(alert.isShowing());
      assertEquals(
          View.GONE,
          alert
              .findViewById(
                  com.isaiahnoelpulidosalazar.inpsandroid.R.id
                      .inps_rounded_alert_dialog_left_button)
              .getVisibility());
      alert
          .findViewById(
              com.isaiahnoelpulidosalazar.inpsandroid.R.id.inps_rounded_alert_dialog_right_button)
          .performClick();
      assertFalse(alert.isShowing());

      // Cycle speed uses Speed.next()
      TextView speedBtn = fragment.requireView().findViewById(R.id.btn_cycle_speed);
      speedBtn.performClick();
      assertEquals(activity.getString(R.string.speed_fast), speedBtn.getText().toString());

      // Reset sample notes restores 3 entries
      fragment.requireView().findViewById(R.id.btn_reset_notes).performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      assertEquals(3, simpleList.getItems().size());

      // Activity/fragment recreation must restore view hierarchy state cleanly (no SimpleList ID
      // clash)
      controller.recreate();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      UiFragment recreated =
          (UiFragment) controller.get().getSupportFragmentManager().findFragmentByTag("ui");
      assertNotNull(recreated);
      SimpleList recreatedList = recreated.requireView().findViewById(R.id.simple_list);
      assertNotNull(recreatedList);
      assertEquals(3, recreatedList.getItems().size());
    }
  }

  @Test
  public void allNewPhaseOneThroughFourAndConstraintWidgetsWorkEndToEnd() {
    try (ActivityController<UiHostActivity> controller =
        Robolectric.buildActivity(UiHostActivity.class).setup()) {
      UiHostActivity activity = controller.get();
      UiFragment fragment =
          (UiFragment) activity.getSupportFragmentManager().findFragmentByTag("ui");
      assertNotNull(fragment);
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      View root = fragment.requireView();

      // RoundedConstraintLayout + standalone RoundedEditText
      RoundedConstraintLayout constraintDemo = root.findViewById(R.id.ui_rounded_constraint_demo);
      RoundedEditText quickEdit = root.findViewById(R.id.ui_quick_edit_text);
      TextView constraintOutput = root.findViewById(R.id.ui_constraint_output);
      assertNotNull(constraintDemo);
      quickEdit.setText("Compose-free");
      root.findViewById(R.id.btn_preview_edit_text).performClick();
      assertTrue(constraintOutput.getText().toString().contains("Compose-free"));

      // Phase 1: RoundedSwitch & RoundedDropdown
      RoundedSwitch primarySwitch = root.findViewById(R.id.ui_switch_live);
      RoundedSwitch searchSwitch = root.findViewById(R.id.ui_switch_search_filter);
      RoundedDropdown dropdown = root.findViewById(R.id.ui_component_dropdown);
      TextView formOutput = root.findViewById(R.id.ui_form_controls_output);
      assertTrue(primarySwitch.isChecked());
      primarySwitch.performClick();
      assertFalse(primarySwitch.isChecked());
      searchSwitch.performClick();
      assertFalse(dropdown.isSearchEnabled());
      searchSwitch.performClick();
      assertTrue(dropdown.isSearchEnabled());
      dropdown.setSelectedIndex(1, true);
      assertTrue(formOutput.getText().toString().contains("Glass Translucent"));

      // Phase 2: RoundedSegmentedControl & RoundedBanner
      RoundedSegmentedControl segments = root.findViewById(R.id.ui_segmented_control);
      TextView navOutput = root.findViewById(R.id.ui_nav_feedback_output);
      segments.setSelectedIndex(2, false);
      root.findViewById(R.id.btn_show_banner_translucent).performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      android.view.ViewGroup contentRoot = activity.findViewById(android.R.id.content);
      RoundedBanner shownBanner = null;
      for (int i = 0; i < contentRoot.getChildCount(); i++) {
        if (contentRoot.getChildAt(i) instanceof RoundedBanner) {
          shownBanner = (RoundedBanner) contentRoot.getChildAt(i);
        }
      }
      assertNotNull(shownBanner);
      assertTrue(shownBanner.isShowing());
      assertTrue(navOutput.getText().toString().contains("Translucent"));
      shownBanner.getActionButton().performClick();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      assertFalse(shownBanner.isShowing());

      // Phase 3: RoundedProgressBar & ShimmerPlaceholder
      RoundedProgressBar progressBar = root.findViewById(R.id.ui_progress_bar);
      ShimmerPlaceholder shimmer = root.findViewById(R.id.ui_shimmer_container);
      TextView loadingOutput = root.findViewById(R.id.ui_loading_output);
      assertEquals(45, progressBar.getProgress());
      root.findViewById(R.id.btn_progress_step).performClick();
      assertEquals(70, progressBar.getProgress());
      root.findViewById(R.id.btn_progress_mode).performClick();
      assertTrue(progressBar.isIndeterminate());
      root.findViewById(R.id.btn_toggle_shimmer).performClick();
      assertFalse(shimmer.isShimmerEnabled());
      assertTrue(loadingOutput.getText().toString().contains("Paused"));

      // Phase 4: ExpandableCard, OtpInputView & RoundedSearchBar
      ExpandableCard expandableCard = root.findViewById(R.id.ui_expandable_card);
      OtpInputView otpInput = root.findViewById(R.id.ui_otp_input);
      RoundedSearchBar searchBar = root.findViewById(R.id.ui_search_bar);
      SimpleList searchResults = root.findViewById(R.id.ui_search_result_list);
      TextView compositeOutput = root.findViewById(R.id.ui_composite_output);

      assertFalse(expandableCard.isExpanded());
      expandableCard.getHeaderView().performClick();
      assertTrue(expandableCard.isExpanded());

      assertEquals(20, searchResults.getItems().size());
      searchBar.setQuery("Banner");
      Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(200));
      assertEquals(1, searchResults.getItems().size());
      assertEquals("RoundedBanner", searchResults.getItems().get(0));

      otpInput.setCode("999999");
      assertTrue(otpInput.isInvalid());
      otpInput.setCode("123456");
      assertFalse(otpInput.isInvalid());
      root.findViewById(R.id.btn_otp_mask).performClick();
      assertTrue(otpInput.isMaskInput());
      assertTrue(compositeOutput.getText().toString().contains("Verified"));

      // Recreation preserves states without crashing or losing selections/labels
      controller.recreate();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      UiFragment recreated =
          (UiFragment) controller.get().getSupportFragmentManager().findFragmentByTag("ui");
      assertNotNull(recreated);
      View recreatedRoot = recreated.requireView();
      assertFalse(((RoundedSwitch) recreatedRoot.findViewById(R.id.ui_switch_live)).isChecked());
      assertEquals(
          "Glass Translucent",
          ((RoundedDropdown) recreatedRoot.findViewById(R.id.ui_component_dropdown))
              .getSelectedValue());
      assertTrue(
          ((RoundedProgressBar) recreatedRoot.findViewById(R.id.ui_progress_bar))
              .isIndeterminate());
      assertFalse(
          ((ShimmerPlaceholder) recreatedRoot.findViewById(R.id.ui_shimmer_container))
              .isShimmerEnabled());
      assertTrue(
          ((ExpandableCard) recreatedRoot.findViewById(R.id.ui_expandable_card)).isExpanded());
      assertTrue(((OtpInputView) recreatedRoot.findViewById(R.id.ui_otp_input)).isMaskInput());
      assertEquals(
          activity.getString(R.string.btn_otp_mask_on),
          ((TextView) recreatedRoot.findViewById(R.id.btn_otp_mask)).getText().toString());
    }
  }
}
