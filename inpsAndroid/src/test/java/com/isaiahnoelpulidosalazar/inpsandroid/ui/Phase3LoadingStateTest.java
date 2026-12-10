package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Looper;
import android.os.Parcelable;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import java.time.Duration;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class Phase3LoadingStateTest {

  public static class HostActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(com.google.android.material.R.style.Theme_Material3_Light_NoActionBar);
      super.onCreate(savedInstanceState);
    }
  }

  @Test
  public void testRoundedProgressBarDeterminateIndeterminateClippingAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedProgressBar bar = new RoundedProgressBar(activity);
    assertTrue(bar.getClipToOutline());
    assertNotNull(bar.getBackground());

    bar.setCornerRadiusDp(6f);
    bar.setIndicatorColor(Color.BLUE);
    bar.setMax(200);
    bar.setProgress(80, false);
    assertEquals(200, bar.getMax());
    assertEquals(80, bar.getProgress());
    assertEquals(80f, bar.getDisplayedProgress(), 0.001f);

    root.addView(
        bar,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.measure(
        View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, 400, bar.getMeasuredHeight());

    Bitmap bmp = Bitmap.createBitmap(400, 40, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bmp);
    bar.draw(canvas);

    // Determinate smooth value transition starts asynchronously when attached
    bar.setProgress(160);
    assertEquals(160, bar.getProgress());
    assertEquals(80f, bar.getDisplayedProgress(), 0.001f);

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertEquals(160f, bar.getDisplayedProgress(), 0.001f);
    bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    bar.draw(canvas);

    // Out-of-bounds clamping
    bar.setProgress(999, false);
    assertEquals(200, bar.getProgress());
    bar.setProgress(-10, false);
    assertEquals(0, bar.getProgress());

    // Accessibility range metadata
    assertEquals("android.widget.ProgressBar", bar.getAccessibilityClassName());
    AccessibilityNodeInfo info = new AccessibilityNodeInfo();
    bar.onInitializeAccessibilityNodeInfo(info);
    AccessibilityNodeInfoCompat compat = AccessibilityNodeInfoCompat.wrap(info);
    assertNotNull(compat.getRangeInfo());
    assertEquals(200f, compat.getRangeInfo().getMax(), 0.01f);
    assertEquals(0f, compat.getRangeInfo().getCurrent(), 0.01f);

    // Indeterminate sweep pauses when invisible, resumes when visible, cancels on detach
    bar.setIndeterminate(true);
    assertTrue(bar.isIndeterminate());
    assertTrue(bar.isIndeterminateAnimating());
    bar.draw(canvas);

    bar.setVisibility(View.INVISIBLE);
    assertFalse(bar.isIndeterminateAnimating());
    bar.setVisibility(View.VISIBLE);
    assertTrue(bar.isIndeterminateAnimating());

    bar.onWindowVisibilityChanged(View.GONE);
    assertFalse(bar.isIndeterminateAnimating());
    bar.onWindowVisibilityChanged(View.VISIBLE);
    assertTrue(bar.isIndeterminateAnimating());

    root.removeView(bar);
    assertFalse(bar.isIndeterminateAnimating());

    // Detaching mid-value-transition snaps cleanly
    bar.setIndeterminate(false);
    root.addView(bar);
    bar.setProgress(120);
    assertEquals(0f, bar.getDisplayedProgress(), 0.001f);
    root.removeView(bar);
    assertEquals(120f, bar.getDisplayedProgress(), 0.001f);

    // SavedState restoration
    Parcelable saved = bar.onSaveInstanceState();
    RoundedProgressBar restored = new RoundedProgressBar(activity);
    restored.onRestoreInstanceState(saved);
    assertEquals(200, restored.getMax());
    assertEquals(120, restored.getProgress());
    assertFalse(restored.isIndeterminate());

    bmp.recycle();
  }

  @Test
  public void testShimmerPlaceholderSingleAndMultiBlockLifecyclePauseAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    // Single skeleton block mode
    ShimmerPlaceholder single = new ShimmerPlaceholder(activity);
    single.setCornerRadiusDp(10f);
    single.setShimmerDurationMs(900L);
    assertTrue(single.isShimmerEnabled());
    assertEquals(900L, single.getShimmerDurationMs());

    root.addView(single, new FrameLayout.LayoutParams(320, 48));
    root.measure(
        View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(48, View.MeasureSpec.EXACTLY));
    root.layout(0, 0, 320, 48);

    assertTrue(single.isShimmerRunning());
    assertFalse(single.isShimmerPaused());

    Bitmap bmp = Bitmap.createBitmap(320, 120, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(bmp);
    single.draw(canvas);

    // Auto-pauses when invisible and resumes when visible again
    single.setVisibility(View.INVISIBLE);
    assertFalse(single.isShimmerRunning());
    assertTrue(single.isShimmerPaused());

    single.setVisibility(View.VISIBLE);
    assertTrue(single.isShimmerRunning());
    assertFalse(single.isShimmerPaused());

    single.onWindowVisibilityChanged(View.GONE);
    assertFalse(single.isShimmerRunning());
    assertTrue(single.isShimmerPaused());

    single.onWindowVisibilityChanged(View.VISIBLE);
    assertTrue(single.isShimmerRunning());
    assertFalse(single.isShimmerPaused());

    // Multi-block skeleton group mode (dispatchDraw SRC_ATOP sweep across children)
    ShimmerPlaceholder group = new ShimmerPlaceholder(activity);
    RoundedLinearLayout block1 = new RoundedLinearLayout(activity);
    RoundedLinearLayout block2 = new RoundedLinearLayout(activity);
    group.addView(block1, new ViewGroup.LayoutParams(160, 24));
    group.addView(block2, new ViewGroup.LayoutParams(240, 20));
    root.addView(group, new FrameLayout.LayoutParams(320, 96));

    root.measure(
        View.MeasureSpec.makeMeasureSpec(320, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(96, View.MeasureSpec.EXACTLY));
    root.layout(0, 0, 320, 96);

    assertTrue(group.isShimmerRunning());
    group.draw(canvas);

    // Hiding parent container pauses child shimmer too
    root.setVisibility(View.GONE);
    assertFalse(group.isShimmerRunning());
    assertTrue(group.isShimmerPaused());
    root.setVisibility(View.VISIBLE);
    assertTrue(group.isShimmerRunning());

    // Detaching cancels animator completely
    root.removeView(group);
    assertFalse(group.isShimmerRunning());
    assertFalse(group.isShimmerPaused());

    // Stop / start & SavedState restoration
    single.stopShimmer();
    assertFalse(single.isShimmerEnabled());
    assertFalse(single.isShimmerRunning());

    Parcelable saved = single.onSaveInstanceState();
    ShimmerPlaceholder restored = new ShimmerPlaceholder(activity);
    restored.onRestoreInstanceState(saved);
    assertFalse(restored.isShimmerEnabled());
    assertEquals(900L, restored.getShimmerDurationMs());

    restored.startShimmer();
    assertTrue(restored.isShimmerEnabled());

    Shadows.shadowOf(Looper.getMainLooper()).idle();
    bmp.recycle();
  }
}
