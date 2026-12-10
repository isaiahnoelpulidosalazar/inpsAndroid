package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewOutlineProvider;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import com.isaiahnoelpulidosalazar.inpsandroid.R;

/**
 * Lightweight skeleton loading view extending {@link RoundedLinearLayout} with a single reusable
 * {@link ValueAnimator} translating a {@link LinearGradient} across either this view's rounded
 * block (when childless) or any child placeholder blocks inside it. Automatically pauses when
 * hidden or invisible and cancels cleanly in {@link #onDetachedFromWindow()}.
 *
 * <pre>{@code
 * <com.isaiahnoelpulidosalazar.inpsandroid.ui.ShimmerPlaceholder
 *     android:layout_width="match_parent"
 *     android:layout_height="20dp"
 *     app:inpsCornerRadius="10dp"
 *     app:inpsIsTranslucent="true" />
 * }</pre>
 */
public class ShimmerPlaceholder extends RoundedLinearLayout {

  private static final long DEFAULT_SHIMMER_DURATION_MS = 1200L;
  private static final float DEFAULT_CORNER_RADIUS_DP = 12f;

  private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint overlayShimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF boundsRect = new RectF();
  private final Matrix shaderMatrix = new Matrix();

  private final int baseHighlightColor;
  private final int peakHighlightColor;

  private float cornerRadiusPx;
  private boolean shimmerEnabled = true;
  private long shimmerDurationMs = DEFAULT_SHIMMER_DURATION_MS;
  private float shimmerFraction;
  private int lastShaderWidth;
  private boolean windowVisible = true;

  @Nullable private LinearGradient shimmerShader;
  @Nullable private ValueAnimator shimmerAnimator;

  /**
   * Programmatic constructor creating a translucent rounded shimmer placeholder block.
   *
   * @param context Android context
   */
  public ShimmerPlaceholder(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius}, {@code app:inpsIsTranslucent},
   * {@code app:inpsShimmerEnabled}, and {@code app:inpsShimmerDuration}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public ShimmerPlaceholder(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public ShimmerPlaceholder(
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
  public ShimmerPlaceholder(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setWillNotDraw(false);

    cornerRadiusPx = RoundedViewHelper.dp(context, DEFAULT_CORNER_RADIUS_DP);
    boolean translucent = true;
    boolean hasExplicitBackground = hasExplicitXmlBackground(context, attrs);

    if (attrs != null) {
      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsShimmerPlaceholder, defStyleAttr, defStyleRes);
      try {
        translucent = custom.getBoolean(R.styleable.InpsShimmerPlaceholder_inpsIsTranslucent, true);
        cornerRadiusPx =
            Math.max(
                0f,
                custom.getDimension(
                    R.styleable.InpsShimmerPlaceholder_inpsCornerRadius, cornerRadiusPx));
        shimmerEnabled =
            custom.getBoolean(R.styleable.InpsShimmerPlaceholder_inpsShimmerEnabled, true);
        int duration =
            custom.getInt(
                R.styleable.InpsShimmerPlaceholder_inpsShimmerDuration,
                (int) DEFAULT_SHIMMER_DURATION_MS);
        shimmerDurationMs = Math.max(200L, duration);
      } finally {
        custom.recycle();
      }
    }

    if (!hasExplicitBackground) {
      GradientDrawable bg =
          RoundedViewHelper.createBackground(context, translucent, cornerRadiusPx);
      setBackground(bg);
      setOutlineProvider(ViewOutlineProvider.BACKGROUND);
      setClipToOutline(true);
    }

    int surfaceBg =
        RoundedViewHelper.resolveThemeColor(context, android.R.attr.colorBackground, Color.WHITE);
    boolean isDarkTheme = ColorUtils.calculateLuminance(surfaceBg) < 0.5;
    baseHighlightColor = ColorUtils.setAlphaComponent(Color.WHITE, 0);
    peakHighlightColor = ColorUtils.setAlphaComponent(Color.WHITE, isDarkTheme ? 38 : 112);

    shimmerPaint.setStyle(Paint.Style.FILL);
    overlayShimmerPaint.setStyle(Paint.Style.FILL);
    overlayShimmerPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
  }

  /**
   * Enables or disables the shimmer gradient animation.
   *
   * @param enabled {@code true} to run the shimmer pass while attached and visible
   */
  public void setShimmerEnabled(boolean enabled) {
    if (this.shimmerEnabled == enabled) {
      return;
    }
    this.shimmerEnabled = enabled;
    updateAnimatorState();
    invalidate();
  }

  /**
   * Returns whether shimmer animation is enabled.
   *
   * @return {@code true} if enabled
   */
  public boolean isShimmerEnabled() {
    return shimmerEnabled;
  }

  /**
   * Sets the duration in milliseconds for a single shimmer gradient pass.
   *
   * @param durationMs sweep duration in milliseconds (clamped to {@code >= 200ms})
   */
  public void setShimmerDurationMs(long durationMs) {
    this.shimmerDurationMs = Math.max(200L, durationMs);
    if (shimmerAnimator != null) {
      shimmerAnimator.setDuration(this.shimmerDurationMs);
    }
  }

  /**
   * Returns the shimmer sweep duration in milliseconds.
   *
   * @return sweep duration in ms
   */
  public long getShimmerDurationMs() {
    return shimmerDurationMs;
  }

  /**
   * Updates the corner radius of the library-managed placeholder background in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    cornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    if (getBackground() instanceof GradientDrawable) {
      ((GradientDrawable) getBackground().mutate()).setCornerRadius(cornerRadiusPx);
      invalidateOutline();
    }
    invalidate();
  }

  /** Starts the shimmer animation if enabled, attached, and visible. */
  public void startShimmer() {
    setShimmerEnabled(true);
    updateAnimatorState();
  }

  /** Stops and cancels the shimmer animation. */
  public void stopShimmer() {
    shimmerEnabled = false;
    cancelShimmerAnimator();
    invalidate();
  }

  /**
   * Returns whether the shimmer animator is actively running (not paused or canceled).
   *
   * @return {@code true} when running and unpaused
   */
  public boolean isShimmerRunning() {
    return shimmerAnimator != null && shimmerAnimator.isStarted() && !shimmerAnimator.isPaused();
  }

  /**
   * Returns whether the shimmer animator is currently paused due to invisibility.
   *
   * @return {@code true} when paused
   */
  public boolean isShimmerPaused() {
    return shimmerAnimator != null && shimmerAnimator.isStarted() && shimmerAnimator.isPaused();
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    boundsRect.set(0f, 0f, w, h);
    if (w > 0 && w != lastShaderWidth) {
      rebuildShader(w);
    }
  }

  @Override
  protected void onDraw(@NonNull Canvas canvas) {
    super.onDraw(canvas);
    if (getChildCount() == 0 && shimmerEnabled && shimmerShader != null) {
      float radius = Math.min(cornerRadiusPx, Math.min(getWidth(), getHeight()) / 2f);
      canvas.drawRoundRect(boundsRect, radius, radius, shimmerPaint);
    }
  }

  @Override
  protected void dispatchDraw(@NonNull Canvas canvas) {
    if (getChildCount() > 0 && shimmerEnabled && shimmerShader != null) {
      int saveCount = canvas.saveLayer(boundsRect, null);
      super.dispatchDraw(canvas);
      canvas.drawRect(boundsRect, overlayShimmerPaint);
      canvas.restoreToCount(saveCount);
    } else {
      super.dispatchDraw(canvas);
    }
  }

  @Override
  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (getWidth() > 0 && shimmerShader == null) {
      rebuildShader(getWidth());
    }
    updateAnimatorState();
  }

  @Override
  protected void onVisibilityChanged(@NonNull View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    updateAnimatorState();
  }

  @Override
  protected void onWindowVisibilityChanged(int visibility) {
    super.onWindowVisibilityChanged(visibility);
    windowVisible = visibility == VISIBLE;
    updateAnimatorState();
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelShimmerAnimator();
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.shimmerEnabled = shimmerEnabled;
    state.shimmerDurationMs = shimmerDurationMs;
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
    shimmerEnabled = saved.shimmerEnabled;
    shimmerDurationMs = Math.max(200L, saved.shimmerDurationMs);
    if (shimmerAnimator != null) {
      shimmerAnimator.setDuration(shimmerDurationMs);
    }
    updateAnimatorState();
  }

  /** Package-private test helper to observe translated shimmer progression. */
  float getShimmerFraction() {
    return shimmerFraction;
  }

  private void rebuildShader(int width) {
    lastShaderWidth = width;
    float bandWidth = Math.max(width * 0.65f, RoundedViewHelper.dp(getContext(), 72f));
    shimmerShader =
        new LinearGradient(
            -bandWidth,
            0f,
            0f,
            0f,
            new int[] {baseHighlightColor, peakHighlightColor, baseHighlightColor},
            new float[] {0f, 0.5f, 1f},
            Shader.TileMode.CLAMP);
    applyShaderTranslation();
    shimmerPaint.setShader(shimmerShader);
    overlayShimmerPaint.setShader(shimmerShader);
  }

  private void applyShaderTranslation() {
    if (shimmerShader == null || lastShaderWidth <= 0) {
      return;
    }
    float bandWidth = Math.max(lastShaderWidth * 0.65f, RoundedViewHelper.dp(getContext(), 72f));
    float travel = lastShaderWidth + bandWidth;
    shaderMatrix.setTranslate(travel * shimmerFraction, 0f);
    shimmerShader.setLocalMatrix(shaderMatrix);
  }

  private void updateAnimatorState() {
    boolean shouldRun =
        shimmerEnabled
            && isAttachedToWindow()
            && getVisibility() == VISIBLE
            && isShown()
            && windowVisible
            && RoundedViewHelper.areAnimatorsEnabled();
    if (!shouldRun) {
      if (shimmerAnimator != null && shimmerAnimator.isStarted()) {
        shimmerAnimator.pause();
      }
      return;
    }
    if (shimmerAnimator == null) {
      shimmerAnimator = ValueAnimator.ofFloat(0f, 1f);
      shimmerAnimator.setDuration(shimmerDurationMs);
      shimmerAnimator.setInterpolator(RoundedViewHelper.GENTLE_INTERPOLATOR);
      shimmerAnimator.setRepeatCount(ValueAnimator.INFINITE);
      shimmerAnimator.setRepeatMode(ValueAnimator.RESTART);
      shimmerAnimator.addUpdateListener(
          animation -> {
            shimmerFraction = (Float) animation.getAnimatedValue();
            applyShaderTranslation();
            invalidate();
          });
      shimmerAnimator.start();
    } else if (shimmerAnimator.isPaused()) {
      shimmerAnimator.resume();
    } else if (!shimmerAnimator.isStarted()) {
      shimmerAnimator.start();
    }
  }

  private void cancelShimmerAnimator() {
    if (shimmerAnimator != null) {
      shimmerAnimator.cancel();
    }
  }

  private static boolean hasExplicitXmlBackground(Context context, @Nullable AttributeSet attrs) {
    if (attrs == null) {
      return false;
    }
    TypedArray a = context.obtainStyledAttributes(attrs, new int[] {android.R.attr.background});
    try {
      return a.hasValue(0);
    } finally {
      a.recycle();
    }
  }

  private static final class SavedState extends BaseSavedState {
    boolean shimmerEnabled;
    long shimmerDurationMs;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      shimmerEnabled = in.readInt() == 1;
      shimmerDurationMs = in.readLong();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(shimmerEnabled ? 1 : 0);
      out.writeLong(shimmerDurationMs);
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
