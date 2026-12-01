package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Looper;
import android.os.Parcelable;
import android.os.SystemClock;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.test.core.app.ApplicationProvider;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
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
public class Phase2NavigationFeedbackTest {

  public static class HostActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(com.google.android.material.R.style.Theme_Material3_Light_NoActionBar);
      super.onCreate(savedInstanceState);
    }
  }

  @Test
  public void testRoundedSegmentedControlSlideAnimationSavedStateAndAccessibility() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedSegmentedControl control = new RoundedSegmentedControl(activity);
    control.setCornerRadiusDp(12f);
    control.setIndicatorColor(Color.BLACK);
    control.setSegments("All", "Active", "Archived");
    root.addView(
        control,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    root.measure(
        View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, 600, control.getMeasuredHeight());

    assertTrue(control.getMeasuredHeight() >= Math.floor(RoundedViewHelper.dp(activity, 48f)));
    assertEquals(0, control.getSelectedIndex());
    assertEquals("All", control.getSelectedLabel());
    assertEquals(Color.WHITE, ((TextView) control.getChildAt(0)).getCurrentTextColor());
    assertEquals(control.getChildAt(0).getLeft(), control.getIndicatorLeft(), 0.5f);
    assertEquals(control.getChildAt(0).getRight(), control.getIndicatorRight(), 0.5f);

    assertThrows(IndexOutOfBoundsException.class, () -> control.setSelectedIndex(5));

    // Programmatic 1-arg setSelectedIndex snaps immediately without animation
    control.setSelectedIndex(2);
    assertEquals(2, control.getSelectedIndex());
    assertEquals("Archived", control.getSelectedLabel());
    assertEquals(control.getChildAt(2).getLeft(), control.getIndicatorLeft(), 0.5f);

    AtomicInteger selectedIdx = new AtomicInteger(-1);
    AtomicReference<String> selectedLabel = new AtomicReference<>();
    control.setOnSegmentSelectedListener(
        (index, label) -> {
          selectedIdx.set(index);
          selectedLabel.set(label);
        });

    // User click on segment 1 starts 180ms slide animation asynchronously
    control.getChildAt(1).performClick();
    assertEquals(1, selectedIdx.get());
    assertEquals("Active", selectedLabel.get());
    assertEquals(0f, control.getSlideProgress(), 0.001f);

    Bitmap bmp = Bitmap.createBitmap(600, 100, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bmp);
    control.draw(canvas);

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    control.draw(canvas);
    assertEquals(1f, control.getSlideProgress(), 0.001f);
    assertEquals(control.getChildAt(1).getLeft(), control.getIndicatorLeft(), 0.5f);
    assertEquals(control.getChildAt(1).getRight(), control.getIndicatorRight(), 0.5f);

    // Detaching immediately while sliding cancels animator and snaps cleanly
    control.getChildAt(0).performClick();
    assertEquals(0f, control.getSlideProgress(), 0.001f);
    root.removeView(control);
    assertEquals(1f, control.getSlideProgress(), 0.001f);
    assertEquals(control.getChildAt(0).getLeft(), control.getIndicatorLeft(), 0.5f);

    // SavedState restoration before setSegments populates children
    control.setSelectedIndex(2);
    Parcelable saved = control.onSaveInstanceState();
    RoundedSegmentedControl restored = new RoundedSegmentedControl(activity);
    restored.onRestoreInstanceState(saved);
    restored.setSegments(Arrays.asList("All", "Active", "Archived"));
    assertEquals(2, restored.getSelectedIndex());

    // Accessibility metadata
    assertEquals("android.widget.TabWidget", restored.getAccessibilityClassName());
    AccessibilityNodeInfo containerInfo = new AccessibilityNodeInfo();
    restored.onInitializeAccessibilityNodeInfo(containerInfo);
    AccessibilityNodeInfoCompat compatContainer = AccessibilityNodeInfoCompat.wrap(containerInfo);
    assertNotNull(compatContainer.getCollectionInfo());
    assertEquals(3, compatContainer.getCollectionInfo().getColumnCount());

    AccessibilityNodeInfo itemInfo = new AccessibilityNodeInfo();
    restored.getChildAt(2).onInitializeAccessibilityNodeInfo(itemInfo);
    assertTrue(AccessibilityNodeInfoCompat.wrap(itemInfo).isSelected());

    bmp.recycle();
  }

  @Test
  public void testRoundedBannerContrastPlacementActionAutoDismissAndSwipe() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();

    // Luminance contrast check in Light & Dark themes with translucent=true/false
    ContextThemeWrapper lightCtx =
        new ContextThemeWrapper(
            ApplicationProvider.getApplicationContext(),
            com.google.android.material.R.style.Theme_Material3_Light_NoActionBar);
    ContextThemeWrapper darkCtx =
        new ContextThemeWrapper(
            ApplicationProvider.getApplicationContext(),
            com.google.android.material.R.style.Theme_Material3_Dark_NoActionBar);

    RoundedBanner lightTranslucent = new RoundedBanner(lightCtx).setTranslucent(true);
    assertEquals(Color.BLACK, lightTranslucent.getMessageView().getCurrentTextColor());

    RoundedBanner darkTranslucent = new RoundedBanner(darkCtx).setTranslucent(true);
    assertEquals(Color.WHITE, darkTranslucent.getMessageView().getCurrentTextColor());

    // Non-blocking overlay in activity content root (never blocks via modal Dialog)
    AtomicBoolean actionClicked = new AtomicBoolean(false);
    AtomicBoolean dismissed = new AtomicBoolean(false);
    RoundedBanner banner =
        new RoundedBanner(activity)
            .setMessage("Changes saved")
            .setPlacement(RoundedBanner.Placement.BOTTOM)
            .setTranslucent(false)
            .setCornerRadiusDp(18f)
            .setAutoDismissDurationMs(1200L)
            .setAction("Undo", v -> actionClicked.set(true))
            .setOnDismissListener(b -> dismissed.set(true));

    assertEquals(View.VISIBLE, banner.getActionButton().getVisibility());
    banner.getActionButton().performClick();
    assertTrue(actionClicked.get());

    banner.showIn(activity);
    assertTrue(banner.isShowing());
    assertNull(ShadowDialog.getLatestDialog());

    FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) banner.getLayoutParams();
    assertEquals(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, lp.gravity);

    ViewGroup contentRoot = activity.findViewById(android.R.id.content);
    contentRoot.measure(
        View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
    contentRoot.layout(0, 0, 800, 1200);

    // Still showing before auto-dismiss deadline
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(500));
    assertTrue(banner.isShowing());
    assertFalse(dismissed.get());

    // Auto-dismisses after deadline + 200ms exit animation
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
    assertFalse(banner.isShowing());
    assertTrue(dismissed.get());
    assertNull(banner.getParent());

    // Persistent TOP banner with horizontal swipe-to-dismiss
    dismissed.set(false);
    banner
        .setPlacement(RoundedBanner.Placement.TOP)
        .setAutoDismissDurationMs(RoundedBanner.DURATION_PERSISTENT)
        .setAction(null, null)
        .showIn(activity);
    assertEquals(View.GONE, banner.getActionButton().getVisibility());
    assertEquals(
        Gravity.TOP | Gravity.CENTER_HORIZONTAL,
        ((FrameLayout.LayoutParams) banner.getLayoutParams()).gravity);

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250));
    contentRoot.measure(
        View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY));
    contentRoot.layout(0, 0, 800, 1200);

    // Small swipe below threshold snaps back cleanly
    dispatchHorizontalDrag(banner, 100f, 130f);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertTrue(banner.isShowing());
    assertEquals(0f, banner.getTranslationX(), 0.5f);
    assertEquals(1f, banner.getAlpha(), 0.01f);

    // Large swipe past 28% width dismisses banner cleanly
    dispatchHorizontalDrag(banner, 100f, 450f);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(260));
    assertFalse(banner.isShowing());
    assertTrue(dismissed.get());

    // SavedState restoration & detach safety
    banner.setTranslucent(true).setPlacement(RoundedBanner.Placement.BOTTOM);
    banner.showIn(activity);
    Parcelable saved = banner.onSaveInstanceState();
    RoundedBanner restored = new RoundedBanner(activity);
    restored.onRestoreInstanceState(saved);
    assertTrue(restored.isTranslucent());
    assertEquals(RoundedBanner.Placement.BOTTOM, restored.getPlacement());
    assertEquals(View.VISIBLE, restored.getVisibility());

    // Detaching cancels pending callbacks safely
    banner.dismissImmediately();
    assertFalse(banner.isShowing());
  }

  private static void dispatchHorizontalDrag(View target, float startX, float endX) {
    long downTime = SystemClock.uptimeMillis();
    float midX = (startX + endX) / 2f;
    float y = 24f;
    MotionEvent down =
        MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, y, 0);
    MotionEvent move1 =
        MotionEvent.obtain(downTime, downTime + 16, MotionEvent.ACTION_MOVE, midX, y, 0);
    MotionEvent move2 =
        MotionEvent.obtain(downTime, downTime + 32, MotionEvent.ACTION_MOVE, endX, y, 0);
    MotionEvent up = MotionEvent.obtain(downTime, downTime + 48, MotionEvent.ACTION_UP, endX, y, 0);
    try {
      target.dispatchTouchEvent(down);
      target.dispatchTouchEvent(move1);
      target.dispatchTouchEvent(move2);
      target.dispatchTouchEvent(up);
    } finally {
      down.recycle();
      move1.recycle();
      move2.recycle();
      up.recycle();
    }
  }
}
