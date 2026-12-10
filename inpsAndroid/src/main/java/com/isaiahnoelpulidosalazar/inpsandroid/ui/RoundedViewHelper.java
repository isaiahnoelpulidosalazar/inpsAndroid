package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.Objects;

/**
 * Shared attribute parsing, background, ripple, outline, and subtle animation helpers for {@code
 * Rounded*} views.
 */
final class RoundedViewHelper {

  /** Sentinel radius instructing {@link #createBackground} to preserve the XML drawable radius. */
  static final float KEEP_DRAWABLE_RADIUS = -1f;

  /** Default corner radius in dp applied to rounded layout containers. */
  static final float DEFAULT_LAYOUT_RADIUS_DP = 8f;

  /** Subtle press-down scale animation duration in milliseconds. */
  static final long PRESS_DOWN_DURATION_MS = 150L;

  /** Subtle release-to-rest scale animation duration in milliseconds. */
  static final long PRESS_UP_DURATION_MS = 180L;

  /** Subtle focus stroke highlight duration in milliseconds. */
  static final long FOCUS_ANIMATION_DURATION_MS = 180L;

  static final TimeInterpolator DECELERATE_INTERPOLATOR = new DecelerateInterpolator(1.5f);
  static final TimeInterpolator GENTLE_INTERPOLATOR = new AccelerateDecelerateInterpolator();

  private RoundedViewHelper() {
    throw new UnsupportedOperationException("No instances");
  }

  /**
   * Parses XML styling attributes, builds a rounded background (with optional ripple and contrast
   * text coloring), and configures outline clipping on {@code view}.
   *
   * @return the library-managed {@link GradientDrawable} when applied directly as background, or
   *     {@code null} when a ripple or explicit XML background is in use
   */
  @Nullable
  static GradientDrawable apply(
      View view,
      @Nullable AttributeSet attrs,
      int defStyleAttr,
      int[] styleable,
      int cornerRadiusAttrIndex,
      int isTranslucentAttrIndex,
      boolean defaultTranslucent,
      float defaultRadiusPx,
      boolean clipToOutline,
      boolean applyRipple,
      boolean respectXmlBackground) {
    Context context = view.getContext();
    if (respectXmlBackground && hasExplicitXmlBackground(context, attrs)) {
      if (clipToOutline) {
        view.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        view.setClipToOutline(true);
      }
      return null;
    }

    boolean translucent = defaultTranslucent;
    float radius = defaultRadiusPx;
    if (attrs != null) {
      TypedArray a = context.obtainStyledAttributes(attrs, styleable, defStyleAttr, 0);
      try {
        if (isTranslucentAttrIndex >= 0) {
          translucent = a.getBoolean(isTranslucentAttrIndex, defaultTranslucent);
        }
        radius = a.getDimension(cornerRadiusAttrIndex, defaultRadiusPx);
      } finally {
        a.recycle();
      }
    }

    GradientDrawable background = createBackground(context, translucent, radius);
    GradientDrawable directManaged = null;
    if (applyRipple) {
      ColorStateList fill = background.getColor();
      int fillColor = fill != null ? fill.getDefaultColor() : Color.BLACK;
      boolean isDark = ColorUtils.calculateLuminance(fillColor) < 0.5;
      int ripple = isDark ? Color.argb(64, 255, 255, 255) : Color.argb(31, 0, 0, 0);

      GradientDrawable mask =
          (GradientDrawable)
              Objects.requireNonNull(background.getConstantState()).newDrawable().mutate();
      view.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), background, mask));

      if (view instanceof TextView) {
        ((TextView) view).setTextColor(isDark ? Color.WHITE : Color.BLACK);
      }
    } else {
      view.setBackground(background);
      directManaged = background;
    }

    if (clipToOutline) {
      view.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
      view.setClipToOutline(true);
    }
    return directManaged;
  }

  private static boolean hasExplicitXmlBackground(Context context, @Nullable AttributeSet attrs) {
    if (attrs == null) return false;
    TypedArray a = context.obtainStyledAttributes(attrs, new int[] {android.R.attr.background});
    try {
      return a.hasValue(0);
    } finally {
      a.recycle();
    }
  }

  /** Creates a mutable rounded {@link GradientDrawable} from the theme-aware library shape. */
  static GradientDrawable createBackground(Context context, boolean translucent, float radiusPx) {
    int res =
        translucent
            ? R.drawable.inps_rounded_translucent_background
            : R.drawable.inps_rounded_primary_background;
    GradientDrawable d =
        (GradientDrawable) Objects.requireNonNull(ContextCompat.getDrawable(context, res)).mutate();
    if (radiusPx >= 0f) d.setCornerRadius(radiusPx);
    return d;
  }

  /** Checks whether system animator scaling is enabled (API 26+ respects Reduce Motion). */
  static boolean areAnimatorsEnabled() {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
  }

  /** Animates a subtle press/release scale transition on {@code view}. */
  static void animatePressScale(View view, boolean pressed, float pressedScale) {
    view.animate().cancel();
    float target = pressed ? pressedScale : 1f;
    if (!view.isAttachedToWindow() || !areAnimatorsEnabled()) {
      view.setScaleX(target);
      view.setScaleY(target);
      return;
    }
    view.animate()
        .scaleX(target)
        .scaleY(target)
        .setDuration(pressed ? PRESS_DOWN_DURATION_MS : PRESS_UP_DURATION_MS)
        .setInterpolator(DECELERATE_INTERPOLATOR)
        .start();
  }

  /** Cancels any running {@code ViewPropertyAnimator} on {@code view} and restores scale to 1. */
  static void clearViewAnimation(View view) {
    view.animate().cancel();
    view.setScaleX(1f);
    view.setScaleY(1f);
  }

  /** Resolves a theme color attribute with a safe fallback when undefined. */
  static int resolveThemeColor(Context context, int attr, int fallback) {
    TypedValue tv = new TypedValue();
    if (context.getTheme().resolveAttribute(attr, tv, true)) {
      if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
        return tv.data;
      }
      if (tv.resourceId != 0) {
        return ContextCompat.getColor(context, tv.resourceId);
      }
    }
    return fallback;
  }

  /** Converts display-independent pixels ({@code dp}) to raw pixels for {@code context}. */
  static float dp(Context context, float dp) {
    return dp * context.getResources().getDisplayMetrics().density;
  }

  /**
   * Reusable focus highlight stroke animator for library-managed {@link GradientDrawable}
   * backgrounds, allocating at most one {@link ValueAnimator} lazily outside {@code onDraw}.
   */
  static final class FocusStrokeAnimator {
    private static final int MAX_FOCUS_STROKE_ALPHA = 180;

    private final View view;
    private final GradientDrawable managedBackground;
    private final int maxStrokeWidthPx;
    private final int focusColor;
    private ValueAnimator animator;
    private float currentFraction;

    FocusStrokeAnimator(View view, GradientDrawable managedBackground) {
      this.view = view;
      this.managedBackground = managedBackground;
      Context context = view.getContext();
      this.maxStrokeWidthPx = Math.max(1, Math.round(dp(context, 1.5f)));
      this.focusColor =
          resolveThemeColor(
              context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    }

    void onFocusChanged(boolean focused) {
      if (view.getBackground() != managedBackground) {
        return;
      }
      float target = focused ? 1f : 0f;
      if (!view.isAttachedToWindow() || !areAnimatorsEnabled()) {
        cancelAnimatorOnly();
        applyFraction(target);
        return;
      }
      if (animator == null) {
        animator = new ValueAnimator();
        animator.setDuration(FOCUS_ANIMATION_DURATION_MS);
        animator.setInterpolator(DECELERATE_INTERPOLATOR);
        animator.addUpdateListener(anim -> applyFraction((Float) anim.getAnimatedValue()));
      } else {
        animator.cancel();
      }
      animator.setFloatValues(currentFraction, target);
      animator.start();
    }

    void cancel() {
      cancelAnimatorOnly();
      if (view.getBackground() == managedBackground) {
        applyFraction(view.isFocused() ? 1f : 0f);
      }
    }

    private void cancelAnimatorOnly() {
      if (animator != null) {
        animator.cancel();
      }
    }

    private void applyFraction(float fraction) {
      currentFraction = Math.max(0f, Math.min(1f, fraction));
      if (view.getBackground() != managedBackground) {
        return;
      }
      if (currentFraction <= 0.01f) {
        managedBackground.setStroke(0, Color.TRANSPARENT);
      } else {
        int width = Math.max(1, Math.round(maxStrokeWidthPx * currentFraction));
        int alpha = Math.round(MAX_FOCUS_STROKE_ALPHA * currentFraction);
        managedBackground.setStroke(width, ColorUtils.setAlphaComponent(focusColor, alpha));
      }
    }
  }
}
