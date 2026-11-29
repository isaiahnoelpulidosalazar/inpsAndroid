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
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedCheckBox;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedEditText;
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
}
