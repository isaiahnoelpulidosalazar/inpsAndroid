package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Looper;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class Phase1FormControlsTest {

  public static class HostActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(com.google.android.material.R.style.Theme_Material3_Light_NoActionBar);
      super.onCreate(savedInstanceState);
    }
  }

  @Test
  public void testRoundedSwitchCheckableAnimationCrossfadeDetachAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedSwitch sw = new RoundedSwitch(activity);
    sw.setCornerRadiusDp(8f);
    root.addView(sw);

    root.measure(
        View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.AT_MOST),
        View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, sw.getMeasuredWidth(), sw.getMeasuredHeight());

    float minTouchPx = RoundedViewHelper.dp(activity, 48f);
    assertTrue(sw.getMeasuredHeight() >= Math.floor(minTouchPx));
    assertFalse(sw.isChecked());
    assertEquals(0f, sw.getThumbProgress(), 0.001f);

    AtomicInteger listenerCalls = new AtomicInteger(0);
    AtomicReference<Boolean> lastState = new AtomicReference<>();
    sw.setOnCheckedChangeListener(
        (view, isChecked) -> {
          listenerCalls.incrementAndGet();
          lastState.set(isChecked);
        });

    // Programmatic 1-arg setChecked snaps immediately (RecyclerView safe)
    sw.setChecked(true);
    assertTrue(sw.isChecked());
    assertEquals(1f, sw.getThumbProgress(), 0.001f);
    assertEquals(1, listenerCalls.get());

    // Setting same state does not double-fire
    sw.setChecked(true);
    assertEquals(1, listenerCalls.get());

    // Click toggle animates smoothly over 160ms
    Bitmap bitmap = Bitmap.createBitmap(120, 100, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bitmap);
    sw.performClick();
    assertFalse(sw.isChecked());
    assertEquals(Boolean.FALSE, lastState.get());
    assertEquals(2, listenerCalls.get());
    // Animator starts asynchronously rather than snapping synchronously
    assertEquals(1f, sw.getThumbProgress(), 0.001f);
    sw.draw(canvas);

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
    sw.draw(canvas);
    assertEquals(0f, sw.getThumbProgress(), 0.001f);

    // Detaching immediately while animator is active cancels it cleanly and snaps to target
    sw.setCornerRadiusDp(999f);
    sw.clearCustomCornerRadius();
    sw.performClick();
    assertTrue(sw.isChecked());
    assertEquals(0f, sw.getThumbProgress(), 0.001f);
    root.removeView(sw);
    assertEquals(1f, sw.getThumbProgress(), 0.001f);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
    assertEquals(1f, sw.getThumbProgress(), 0.001f);

    // SavedState restoration
    Parcelable saved = sw.onSaveInstanceState();
    RoundedSwitch restored = new RoundedSwitch(activity);
    restored.onRestoreInstanceState(saved);
    assertTrue(restored.isChecked());
    assertEquals(1f, restored.getThumbProgress(), 0.001f);

    // Accessibility & disabled state
    assertEquals("android.widget.Switch", restored.getAccessibilityClassName());
    AccessibilityNodeInfo nodeInfo = new AccessibilityNodeInfo();
    restored.onInitializeAccessibilityNodeInfo(nodeInfo);
    AccessibilityNodeInfoCompat compatInfo = AccessibilityNodeInfoCompat.wrap(nodeInfo);
    assertTrue(compatInfo.isCheckable());
    assertTrue(compatInfo.isChecked());

    AccessibilityEvent event = new AccessibilityEvent();
    restored.onInitializeAccessibilityEvent(event);
    assertTrue(event.isChecked());

    restored.setEnabled(false);
    assertEquals(0.45f, restored.getAlpha(), 0.01f);

    bitmap.recycle();
  }

  @Test
  public void testRoundedDropdownTriggerBottomSheetSelectionAndChevronRotation() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedDropdown dropdown = new RoundedDropdown(activity);
    dropdown.setHint("Choose planet");
    dropdown.setDropdownTitle("Planets");
    dropdown.setCornerRadiusDp(12f);
    dropdown.setItems(Arrays.asList("Mercury", "Venus", "Earth"));
    root.addView(dropdown);

    RoundedEditText trigger = dropdown.getTriggerEditText();
    assertNull(trigger.getKeyListener());
    assertFalse(trigger.isFocusable());
    assertFalse(trigger.isCursorVisible());
    assertEquals(RoundedDropdown.NO_SELECTION, dropdown.getSelectedIndex());
    assertNull(dropdown.getSelectedValue());

    assertThrows(IndexOutOfBoundsException.class, () -> dropdown.setSelectedIndex(5));

    AtomicInteger selectedIdx = new AtomicInteger(-1);
    AtomicReference<String> selectedVal = new AtomicReference<>();
    dropdown.setOnItemSelectedListener(
        (index, value) -> {
          selectedIdx.set(index);
          selectedVal.set(value);
        });

    // Tapping trigger opens RoundedBottomSheet and rotates chevron 180 deg
    trigger.performClick();
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertTrue(dropdown.isDropdownShowing());
    assertEquals(180f, dropdown.getChevronView().getRotation(), 0.1f);

    Dialog dialog = ShadowDialog.getLatestDialog();
    assertNotNull(dialog);
    View decor = dialog.getWindow().getDecorView();
    SimpleList list = findFirstViewOfType(decor, SimpleList.class);
    assertNotNull(list);
    layoutSimpleList(list);

    RecyclerView rv = list.getRecyclerView();
    View secondRow = rv.getChildAt(1);
    assertNotNull(secondRow);
    secondRow.performClick();

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(260));
    assertFalse(dropdown.isDropdownShowing());
    assertEquals(0f, dropdown.getChevronView().getRotation(), 0.1f);
    assertEquals(1, selectedIdx.get());
    assertEquals("Venus", selectedVal.get());
    assertEquals(1, dropdown.getSelectedIndex());
    assertEquals("Venus", dropdown.getSelectedValue());
    assertEquals("Venus", trigger.getText().toString());
    assertEquals("Venus", ViewCompat.getStateDescription(dropdown));
  }

  @Test
  public void testRoundedDropdownSearchFilterPreservesOriginalIndicesAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedDropdown dropdown = new RoundedDropdown(activity);
    dropdown.setSearchEnabled(true);
    dropdown.setSearchHint("Filter country");
    dropdown.setItems(Arrays.asList("Philippines", "Japan", "Singapore", "Switzerland"));
    root.addView(dropdown);

    AtomicInteger selectedIdx = new AtomicInteger(-1);
    AtomicReference<String> selectedVal = new AtomicReference<>();
    dropdown.setOnItemSelectedListener(
        (index, value) -> {
          selectedIdx.set(index);
          selectedVal.set(value);
        });

    dropdown.performClick();
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    Dialog dialog = ShadowDialog.getLatestDialog();
    assertNotNull(dialog);
    View decor = dialog.getWindow().getDecorView();

    RoundedEditText searchInput = findFirstViewOfType(decor, RoundedEditText.class);
    SimpleList list = findFirstViewOfType(decor, SimpleList.class);
    assertNotNull(searchInput);
    assertNotNull(list);

    // Filter down to "Singapore" (canonical index 2)
    searchInput.setText("singa");
    Shadows.shadowOf(Looper.getMainLooper()).idle();
    layoutSimpleList(list);
    assertEquals(1, list.getItems().size());
    assertEquals("Singapore", list.getItems().get(0));

    // Query with no match shows empty message
    searchInput.setText("zzzzz");
    Shadows.shadowOf(Looper.getMainLooper()).idle();
    assertTrue(list.getItems().isEmpty());
    TextView emptyView =
        findTextViewWithText(decor, activity.getString(R.string.inps_dropdown_empty));
    assertNotNull(emptyView);
    assertEquals(View.VISIBLE, emptyView.getVisibility());

    // Refine back to "switz" and pick item; callback must receive canonical index 3
    searchInput.setText("switz");
    Shadows.shadowOf(Looper.getMainLooper()).idle();
    layoutSimpleList(list);
    View matchRow = list.getRecyclerView().getChildAt(0);
    assertNotNull(matchRow);
    matchRow.performClick();

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(260));
    assertEquals(3, selectedIdx.get());
    assertEquals("Switzerland", selectedVal.get());

    // SavedState restored before setItems is populated
    Parcelable saved = dropdown.onSaveInstanceState();
    RoundedDropdown restored = new RoundedDropdown(activity);
    restored.onRestoreInstanceState(saved);
    assertTrue(restored.isSearchEnabled());
    restored.setItems(Arrays.asList("Philippines", "Japan", "Singapore", "Switzerland"));
    assertEquals(3, restored.getSelectedIndex());
    assertEquals("Switzerland", restored.getSelectedValue());

    // Detaching while open dismisses sheet and resets chevron cleanly
    dropdown.openDropdown();
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertTrue(dropdown.isDropdownShowing());
    root.removeView(dropdown);
    assertFalse(dropdown.isDropdownShowing());
    assertEquals(0f, dropdown.getChevronView().getRotation(), 0.1f);

    // Accessibility class check
    assertEquals("android.widget.Spinner", dropdown.getAccessibilityClassName());
    AccessibilityNodeInfo node = new AccessibilityNodeInfo();
    dropdown.onInitializeAccessibilityNodeInfo(node);
    assertEquals("Switzerland", node.getContentDescription().toString());
  }

  private static void layoutSimpleList(SimpleList list) {
    list.measure(
        View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.AT_MOST));
    list.layout(0, 0, 400, Math.max(200, list.getMeasuredHeight()));
  }

  @Nullable
  private static <T extends View> T findFirstViewOfType(View root, Class<T> type) {
    if (type.isInstance(root)) {
      return type.cast(root);
    }
    if (root instanceof ViewGroup) {
      ViewGroup vg = (ViewGroup) root;
      for (int i = 0; i < vg.getChildCount(); i++) {
        T found = findFirstViewOfType(vg.getChildAt(i), type);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  @Nullable
  private static TextView findTextViewWithText(View root, String text) {
    if (root instanceof TextView && text.equals(((TextView) root).getText().toString())) {
      return (TextView) root;
    }
    if (root instanceof ViewGroup) {
      ViewGroup vg = (ViewGroup) root;
      for (int i = 0; i < vg.getChildCount(); i++) {
        TextView found = findTextViewWithText(vg.getChildAt(i), text);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }
}
