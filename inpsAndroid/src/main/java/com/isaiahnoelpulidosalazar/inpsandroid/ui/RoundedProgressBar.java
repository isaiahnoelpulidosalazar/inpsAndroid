package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.Arrays;

/**
 * Determinate and indeterminate pill/rounded progress indicator reusing {@link RoundedViewHelper}
 * outline clipping, smooth 180ms determinate value transitions, and configurable corner radius
 * ({@code app:inpsCornerRadius}). Supports {@code android:progress}, {@code android:max}, {@code
 * android:indeterminate}, {@link SavedState} restoration, and accessibility range announcements.
 *
 * <pre>{@code
 * RoundedProgressBar bar = findViewById(R.id.upload_progress);
 * bar.setCornerRadiusDp(6f);
 * bar.setMax(100);
 * bar.setProgress(65);
 * }</pre>
 */
public class RoundedProgressBar extends View {

  private static final long VALUE_ANIMATION_MS = 180L;
  private static final long INDETERMINATE_CYCLE_MS = 1100L;
  private static final float DEFAULT_HEIGHT_DP = 8f;
  private static final float DEFAULT_WIDTH_DP = 160f;
  private static final float PILL_RADIUS_DP = 999f;
  private static final float INDETERMINATE_SEGMENT_FRACTION = 0.38f;

  private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF fillRect = new RectF();
  @Nullable private final GradientDrawable trackDrawable;

  private float cornerRadiusPx;
  private int max = 100;
  private int progress;
  private float displayedProgress;
  private boolean indeterminate;
  private float indeterminateFraction;
  private boolean windowVisible = true;

  @Nullable private ValueAnimator valueAnimator;
  @Nullable private ValueAnimator indeterminateAnimator;

  /**
   * Programmatic constructor creating a pill-shaped determinate progress bar.
   *
   * @param context Android context
   */
  public RoundedProgressBar(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius}, {@code android:max}, {@code
   * android:progress}, and {@code android:indeterminate}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedProgressBar(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedProgressBar(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
    this(context, attrs, defStyleAttr, 0);
  }

  /**
   * Full styled XML inflation constructor with explicit style resource.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   * @param defStyleRes default style resource
   */
  @SuppressLint("CustomViewStyleable")
  public RoundedProgressBar(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    float defaultPillRadius = RoundedViewHelper.dp(context, PILL_RADIUS_DP);
    trackDrawable =
        RoundedViewHelper.apply(
            this,
            attrs,
            defStyleAttr,
            R.styleable.InpsRoundedProgressBar,
            R.styleable.InpsRoundedProgressBar_inpsCornerRadius,
            -1,
            true,
            defaultPillRadius,
            true,
            false,
            false);

    cornerRadiusPx = defaultPillRadius;
    int primaryColor =
        RoundedViewHelper.resolveThemeColor(
            context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    fillPaint.setStyle(Paint.Style.FILL);
    fillPaint.setColor(primaryColor);

    if (attrs != null) {
      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsRoundedProgressBar, defStyleAttr, defStyleRes);
      try {
        if (custom.hasValue(R.styleable.InpsRoundedProgressBar_inpsCornerRadius)) {
          cornerRadiusPx =
              Math.max(
                  0f,
                  custom.getDimension(
                      R.styleable.InpsRoundedProgressBar_inpsCornerRadius, defaultPillRadius));
        }
      } finally {
        custom.recycle();
      }

      int[] stdAttrs =
          new int[] {android.R.attr.max, android.R.attr.progress, android.R.attr.indeterminate};
      Arrays.sort(stdAttrs);
      TypedArray std = context.obtainStyledAttributes(attrs, stdAttrs, defStyleAttr, defStyleRes);
      try {
        int maxIdx = Arrays.binarySearch(stdAttrs, android.R.attr.max);
        int progressIdx = Arrays.binarySearch(stdAttrs, android.R.attr.progress);
        int indetIdx = Arrays.binarySearch(stdAttrs, android.R.attr.indeterminate);
        if (maxIdx >= 0) {
          max = Math.max(1, std.getInt(maxIdx, 100));
        }
        if (progressIdx >= 0) {
          progress = clampProgress(std.getInt(progressIdx, 0));
          displayedProgress = progress;
        }
        if (indetIdx >= 0) {
          indeterminate = std.getBoolean(indetIdx, false);
        }
      } finally {
        std.recycle();
      }
    }
  }

  /**
   * Sets the upper bound of the progress range (minimum {@code 1}) and clamps current progress.
   *
   * @param max positive maximum progress value
   */
  public void setMax(int max) {
    this.max = Math.max(1, max);
    if (this.progress > this.max) {
      this.progress = this.max;
      this.displayedProgress = this.max;
    }
    invalidate();
  }

  /**
   * Returns the maximum progress value.
   *
   * @return maximum progress bound
   */
  public int getMax() {
    return max;
  }

  /**
   * Updates the determinate progress with a smooth 180ms transition when attached to a window and
   * animators are enabled, or snaps immediately when detached (e.g., during {@link
   * androidx.recyclerview.widget.RecyclerView} binding).
   *
   * @param progress progress value clamped to {@code [0, max]}
   */
  public void setProgress(int progress) {
    setProgress(progress, true);
  }

  /**
   * Updates the determinate progress and optionally animates over 180ms.
   *
   * @param progress progress value clamped to {@code [0, max]}
   * @param animate {@code true} for a 180ms smooth transition, {@code false} to snap immediately
   */
  public void setProgress(int progress, boolean animate) {
    int clamped = clampProgress(progress);
    boolean changed = this.progress != clamped;
    this.progress = clamped;
    if (indeterminate) {
      displayedProgress = clamped;
      return;
    }
    if (!animate || !isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      cancelValueAnimator();
      displayedProgress = clamped;
      invalidate();
    } else if (changed || displayedProgress != clamped) {
      animateProgressTo(clamped);
    }
    if (changed) {
      sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }
  }

  /**
   * Returns the target determinate progress value.
   *
   * @return progress in {@code [0, max]}
   */
  public int getProgress() {
    return progress;
  }

  /**
   * Switches between determinate progress and continuous indeterminate sweep mode.
   *
   * @param indeterminate {@code true} for indeterminate mode, {@code false} for determinate
   */
  public void setIndeterminate(boolean indeterminate) {
    if (this.indeterminate == indeterminate) {
      return;
    }
    this.indeterminate = indeterminate;
    if (indeterminate) {
      cancelValueAnimator();
      displayedProgress = progress;
      updateIndeterminateAnimator();
    } else {
      stopIndeterminateAnimator();
      indeterminateFraction = 0f;
      displayedProgress = progress;
    }
    invalidate();
  }

  /**
   * Returns whether indeterminate mode is active.
   *
   * @return {@code true} if indeterminate
   */
  public boolean isIndeterminate() {
    return indeterminate;
  }

  /**
   * Updates the track and indicator corner radius in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    cornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    if (trackDrawable != null && getBackground() == trackDrawable) {
      trackDrawable.setCornerRadius(cornerRadiusPx);
      invalidateOutline();
    }
    invalidate();
  }

  /**
   * Customizes the active progress fill color.
   *
   * @param color ARGB fill color
   */
  public void setIndicatorColor(@ColorInt int color) {
    fillPaint.setColor(color);
    invalidate();
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return "android.widget.ProgressBar";
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    if (!indeterminate) {
      AccessibilityNodeInfoCompat.wrap(info)
          .setRangeInfo(
              AccessibilityNodeInfoCompat.RangeInfoCompat.obtain(
                  AccessibilityNodeInfoCompat.RangeInfoCompat.RANGE_TYPE_INT, 0f, max, progress));
    }
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int desiredW =
        Math.round(RoundedViewHelper.dp(getContext(), DEFAULT_WIDTH_DP))
            + getPaddingLeft()
            + getPaddingRight();
    int desiredH =
        Math.round(RoundedViewHelper.dp(getContext(), DEFAULT_HEIGHT_DP))
            + getPaddingTop()
            + getPaddingBottom();
    setMeasuredDimension(
        resolveSize(Math.max(getSuggestedMinimumWidth(), desiredW), widthMeasureSpec),
        resolveSize(Math.max(getSuggestedMinimumHeight(), desiredH), heightMeasureSpec));
  }

  @Override
  protected void onDraw(@NonNull Canvas canvas) {
    super.onDraw(canvas);
    float left = getPaddingLeft();
    float top = getPaddingTop();
    float right = Math.max(left, getWidth() - getPaddingRight());
    float bottom = Math.max(top, getHeight() - getPaddingBottom());
    float availW = right - left;
    float availH = bottom - top;
    if (availW <= 0f || availH <= 0f) {
      return;
    }

    float radius = Math.min(cornerRadiusPx, availH / 2f);
    if (indeterminate) {
      float segW = Math.max(availH, availW * INDETERMINATE_SEGMENT_FRACTION);
      float travel = availW + segW;
      float startX = left - segW + travel * indeterminateFraction;
      float clampedLeft = Math.max(left, startX);
      float clampedRight = Math.min(right, startX + segW);
      if (clampedRight > clampedLeft) {
        fillRect.set(clampedLeft, top, clampedRight, bottom);
        canvas.drawRoundRect(fillRect, radius, radius, fillPaint);
      }
      return;
    }

    float fraction = max > 0 ? Math.max(0f, Math.min(1f, displayedProgress / (float) max)) : 0f;
    if (fraction <= 0f) {
      return;
    }
    float fillW = availW * fraction;
    if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) {
      fillRect.set(right - fillW, top, right, bottom);
    } else {
      fillRect.set(left, top, left + fillW, bottom);
    }
    canvas.drawRoundRect(fillRect, radius, radius, fillPaint);
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    updateIndeterminateAnimator();
  }

  @Override
  protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    updateIndeterminateAnimator();
  }

  @Override
  protected void onWindowVisibilityChanged(int visibility) {
    super.onWindowVisibilityChanged(visibility);
    windowVisible = visibility == VISIBLE;
    updateIndeterminateAnimator();
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelValueAnimator();
    stopIndeterminateAnimator();
    displayedProgress = progress;
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.max = max;
    state.progress = progress;
    state.indeterminate = indeterminate;
    state.cornerRadiusPx = cornerRadiusPx;
    return state;
  }

  @Override
  protected void onRestoreInstanceState(Parcelable state) {
    if (!(state instanceof SavedState)) {
      super.onRestoreInstanceState(state);
      return;
    }
    SavedState saved = (SavedState) state;
    super.onRestoreInstanceState(saved.getSuperState());
    max = Math.max(1, saved.max);
    progress = clampProgress(saved.progress);
    displayedProgress = progress;
    cornerRadiusPx = Math.max(0f, saved.cornerRadiusPx);
    if (trackDrawable != null && getBackground() == trackDrawable) {
      trackDrawable.setCornerRadius(cornerRadiusPx);
      invalidateOutline();
    }
    setIndeterminate(saved.indeterminate);
    invalidate();
  }

  /** Package-private test inspection helpers. */
  float getDisplayedProgress() {
    return displayedProgress;
  }

  boolean isIndeterminateAnimating() {
    return indeterminateAnimator != null
        && indeterminateAnimator.isStarted()
        && !indeterminateAnimator.isPaused();
  }

  private int clampProgress(int value) {
    return Math.max(0, Math.min(max, value));
  }

  private void animateProgressTo(int target) {
    if (valueAnimator == null) {
      valueAnimator = new ValueAnimator();
      valueAnimator.setDuration(VALUE_ANIMATION_MS);
      valueAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
      valueAnimator.addUpdateListener(
          animation -> {
            displayedProgress = (Float) animation.getAnimatedValue();
            invalidate();
          });
    } else {
      valueAnimator.cancel();
    }
    valueAnimator.setFloatValues(displayedProgress, (float) target);
    valueAnimator.start();
  }

  private void cancelValueAnimator() {
    if (valueAnimator != null) {
      valueAnimator.cancel();
    }
  }

  private void updateIndeterminateAnimator() {
    boolean shouldRun =
        indeterminate
            && isAttachedToWindow()
            && getVisibility() == VISIBLE
            && isShown()
            && windowVisible
            && RoundedViewHelper.areAnimatorsEnabled();
    if (!shouldRun) {
      if (indeterminateAnimator != null && indeterminateAnimator.isStarted()) {
        indeterminateAnimator.pause();
      }
      return;
    }
    if (indeterminateAnimator == null) {
      indeterminateAnimator = ValueAnimator.ofFloat(0f, 1f);
      indeterminateAnimator.setDuration(INDETERMINATE_CYCLE_MS);
      indeterminateAnimator.setInterpolator(RoundedViewHelper.GENTLE_INTERPOLATOR);
      indeterminateAnimator.setRepeatCount(ValueAnimator.INFINITE);
      indeterminateAnimator.setRepeatMode(ValueAnimator.RESTART);
      indeterminateAnimator.addUpdateListener(
          animation -> {
            indeterminateFraction = (Float) animation.getAnimatedValue();
            invalidate();
          });
      indeterminateAnimator.start();
    } else if (indeterminateAnimator.isPaused()) {
      indeterminateAnimator.resume();
    } else if (!indeterminateAnimator.isStarted()) {
      indeterminateAnimator.start();
    }
  }

  private void stopIndeterminateAnimator() {
    if (indeterminateAnimator != null) {
      indeterminateAnimator.cancel();
    }
  }

  private static final class SavedState extends BaseSavedState {
    int max;
    int progress;
    boolean indeterminate;
    float cornerRadiusPx;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      max = in.readInt();
      progress = in.readInt();
      indeterminate = in.readInt() == 1;
      cornerRadiusPx = in.readFloat();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(max);
      out.writeInt(progress);
      out.writeInt(indeterminate ? 1 : 0);
      out.writeFloat(cornerRadiusPx);
    }

    public static final Creator<SavedState> CREATOR =
        new Creator<SavedState>() {
          @Override
          public SavedState createFromParcel(Parcel in) {
            return new SavedState(in);
          }

          @Override
          public SavedState[] newArray(int size) {
            return new SavedState[size];
          }
        };
  }
}
