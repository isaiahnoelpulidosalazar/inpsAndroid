package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;

/**
 * Custom binary toggle implementing {@link Checkable} with a rounded pill track and sliding thumb,
 * animating thumb translation and track color crossfade over 160ms. Supports {@code
 * app:inpsCornerRadius}, {@code android:checked}, {@link SavedState} restoration, and {@link
 * OnCheckedChangeListener}.
 *
 * <pre>{@code
 * <com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedSwitch
 *     android:id="@+id/notifications_switch"
 *     android:layout_width="wrap_content"
 *     android:layout_height="wrap_content"
 *     android:checked="true"
 *     android:contentDescription="Enable push notifications"
 *     app:inpsCornerRadius="16dp" />
 * }</pre>
 */
public class RoundedSwitch extends View implements Checkable {

  /** Listener notified when the checked state of a {@link RoundedSwitch} changes. */
  public interface OnCheckedChangeListener {
    /**
     * Called when the checked state changes.
     *
     * @param switchView the switch whose checked state changed
     * @param isChecked the new checked state
     */
    void onCheckedChanged(@NonNull RoundedSwitch switchView, boolean isChecked);
  }

  private static final long TOGGLE_ANIMATION_MS = 160L;
  private static final float TRACK_WIDTH_DP = 52f;
  private static final float TRACK_HEIGHT_DP = 30f;
  private static final float MIN_TOUCH_HEIGHT_DP = 48f;
  private static final float THUMB_INSET_DP = 3f;
  private static final float DEFAULT_BORDER_WIDTH_DP = 1.25f;

  private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint trackBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint thumbBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF trackRect = new RectF();
  private final RectF thumbRect = new RectF();

  private final float preferredTrackWidthPx;
  private final float preferredTrackHeightPx;
  private final float minTouchHeightPx;
  private final float thumbInsetPx;

  private final int checkedTrackColor;
  private final int uncheckedTrackColor;
  private final int uncheckedBorderColor;
  private final int thumbCheckedColor;
  private final int thumbUncheckedColor;
  private final int thumbBorderColor;

  private boolean hasExplicitCornerRadius;
  private float customCornerRadiusPx;
  private boolean checked;
  private boolean broadcasting;
  private float thumbProgress;
  @Nullable private ValueAnimator thumbAnimator;
  @Nullable private OnCheckedChangeListener checkedChangeListener;

  /**
   * Programmatic constructor creating a pill-shaped {@link RoundedSwitch}.
   *
   * @param context Android context
   */
  public RoundedSwitch(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius} and {@code android:checked}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedSwitch(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedSwitch(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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
  public RoundedSwitch(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setClickable(true);
    setFocusable(true);

    preferredTrackWidthPx = RoundedViewHelper.dp(context, TRACK_WIDTH_DP);
    preferredTrackHeightPx = RoundedViewHelper.dp(context, TRACK_HEIGHT_DP);
    minTouchHeightPx = RoundedViewHelper.dp(context, MIN_TOUCH_HEIGHT_DP);
    thumbInsetPx = RoundedViewHelper.dp(context, THUMB_INSET_DP);

    int primaryColor =
        RoundedViewHelper.resolveThemeColor(
            context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    int textPrimary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int surfaceBg =
        RoundedViewHelper.resolveThemeColor(context, android.R.attr.colorBackground, Color.WHITE);

    checkedTrackColor = primaryColor;
    uncheckedTrackColor =
        ColorUtils.compositeColors(ColorUtils.setAlphaComponent(textPrimary, 28), surfaceBg);
    uncheckedBorderColor = ColorUtils.setAlphaComponent(textPrimary, 96);

    boolean isCheckedTrackDark = ColorUtils.calculateLuminance(checkedTrackColor) < 0.65;
    thumbCheckedColor = isCheckedTrackDark ? Color.WHITE : Color.rgb(15, 23, 42);
    thumbUncheckedColor = Color.WHITE;
    thumbBorderColor = ColorUtils.setAlphaComponent(textPrimary, 52);

    trackPaint.setStyle(Paint.Style.FILL);
    trackBorderPaint.setStyle(Paint.Style.STROKE);
    trackBorderPaint.setStrokeWidth(RoundedViewHelper.dp(context, DEFAULT_BORDER_WIDTH_DP));
    thumbPaint.setStyle(Paint.Style.FILL);
    thumbBorderPaint.setStyle(Paint.Style.STROKE);
    thumbBorderPaint.setStrokeWidth(RoundedViewHelper.dp(context, 1f));

    if (attrs != null) {
      TypedArray std =
          context.obtainStyledAttributes(
              attrs, new int[] {android.R.attr.checked}, defStyleAttr, defStyleRes);
      try {
        checked = std.getBoolean(0, false);
      } finally {
        std.recycle();
      }

      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsRoundedSwitch, defStyleAttr, defStyleRes);
      try {
        if (custom.hasValue(R.styleable.InpsRoundedSwitch_inpsCornerRadius)) {
          hasExplicitCornerRadius = true;
          customCornerRadiusPx =
              Math.max(
                  0f,
                  custom.getDimension(
                      R.styleable.InpsRoundedSwitch_inpsCornerRadius, preferredTrackHeightPx / 2f));
        }
      } finally {
        custom.recycle();
      }
    }

    thumbProgress = checked ? 1f : 0f;
    updateEnabledVisualAlpha();
  }

  /**
   * Registers a callback notified whenever the checked state changes.
   *
   * @param listener callback listener, or {@code null} to remove
   */
  public void setOnCheckedChangeListener(@Nullable OnCheckedChangeListener listener) {
    this.checkedChangeListener = listener;
  }

  /**
   * Updates the track corner radius in dp. Values greater than or equal to half the track height
   * render as a full capsule pill.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    hasExplicitCornerRadius = true;
    customCornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    invalidate();
  }

  /** Resets the track corner radius back to a full pill shape. */
  public void clearCustomCornerRadius() {
    hasExplicitCornerRadius = false;
    invalidate();
  }

  /**
   * Sets the checked state immediately without playing the toggle animation, keeping {@link
   * androidx.recyclerview.widget.RecyclerView} item binding free of spurious motion.
   *
   * @param checked {@code true} for on, {@code false} for off
   */
  @Override
  public void setChecked(boolean checked) {
    setChecked(checked, false);
  }

  /**
   * Sets the checked state and optionally plays the 160ms thumb translation and track crossfade.
   *
   * @param checked {@code true} for on, {@code false} for off
   * @param animate {@code true} to animate when attached and system animators are enabled
   */
  public void setChecked(boolean checked, boolean animate) {
    boolean changed = this.checked != checked;
    this.checked = checked;
    updateThumbPosition(animate);
    if (changed) {
      sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
      if (!broadcasting && checkedChangeListener != null) {
        broadcasting = true;
        try {
          checkedChangeListener.onCheckedChanged(this, this.checked);
        } finally {
          broadcasting = false;
        }
      }
    }
  }

  @Override
  public boolean isChecked() {
    return checked;
  }

  @Override
  public void toggle() {
    setChecked(!checked, true);
  }

  @Override
  public boolean performClick() {
    toggle();
    return super.performClick();
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    updateEnabledVisualAlpha();
    invalidate();
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return "android.widget.Switch";
  }

  @Override
  public void onInitializeAccessibilityEvent(AccessibilityEvent event) {
    super.onInitializeAccessibilityEvent(event);
    event.setChecked(checked);
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    info.setCheckable(true);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
      info.setChecked(
          checked
              ? AccessibilityNodeInfo.CHECKED_STATE_TRUE
              : AccessibilityNodeInfo.CHECKED_STATE_FALSE);
    } else {
      AccessibilityNodeInfoCompat.wrap(info).setChecked(checked);
    }
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int desiredWidth = Math.round(preferredTrackWidthPx) + getPaddingLeft() + getPaddingRight();
    int desiredHeight =
        Math.max(
            Math.round(minTouchHeightPx),
            Math.round(preferredTrackHeightPx) + getPaddingTop() + getPaddingBottom());
    setMeasuredDimension(
        resolveSize(Math.max(getSuggestedMinimumWidth(), desiredWidth), widthMeasureSpec),
        resolveSize(Math.max(getSuggestedMinimumHeight(), desiredHeight), heightMeasureSpec));
  }

  @Override
  protected void onDraw(@NonNull Canvas canvas) {
    super.onDraw(canvas);
    float contentLeft = getPaddingLeft();
    float contentTop = getPaddingTop();
    float contentRight = Math.max(contentLeft, getWidth() - getPaddingRight());
    float contentBottom = Math.max(contentTop, getHeight() - getPaddingBottom());
    float availW = contentRight - contentLeft;
    float availH = contentBottom - contentTop;
    if (availW <= 0f || availH <= 0f) {
      return;
    }

    float trackW = Math.min(availW, preferredTrackWidthPx);
    float trackH = Math.min(availH, preferredTrackHeightPx);
    float trackLeft = contentLeft + (availW - trackW) / 2f;
    float trackTop = contentTop + (availH - trackH) / 2f;
    trackRect.set(trackLeft, trackTop, trackLeft + trackW, trackTop + trackH);

    float maxTrackRadius = trackH / 2f;
    float trackRadius =
        hasExplicitCornerRadius ? Math.min(customCornerRadiusPx, maxTrackRadius) : maxTrackRadius;

    trackPaint.setColor(
        ColorUtils.blendARGB(uncheckedTrackColor, checkedTrackColor, thumbProgress));
    canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackPaint);

    int borderAlpha = Math.round(Color.alpha(uncheckedBorderColor) * (1f - thumbProgress));
    if (borderAlpha > 0) {
      trackBorderPaint.setColor(ColorUtils.setAlphaComponent(uncheckedBorderColor, borderAlpha));
      canvas.drawRoundRect(trackRect, trackRadius, trackRadius, trackBorderPaint);
    }

    float effectiveInset = Math.min(thumbInsetPx, trackH * 0.25f);
    float thumbSize = Math.max(2f, trackH - 2f * effectiveInset);
    float travel = Math.max(0f, trackW - 2f * effectiveInset - thumbSize);
    float thumbLeft = trackRect.left + effectiveInset + travel * thumbProgress;
    float thumbTop = trackRect.top + effectiveInset;
    thumbRect.set(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize);

    float maxThumbRadius = thumbSize / 2f;
    float thumbRadius =
        hasExplicitCornerRadius
            ? Math.min(maxThumbRadius, Math.max(0f, trackRadius - effectiveInset))
            : maxThumbRadius;

    thumbPaint.setColor(
        ColorUtils.blendARGB(thumbUncheckedColor, thumbCheckedColor, thumbProgress));
    canvas.drawRoundRect(thumbRect, thumbRadius, thumbRadius, thumbPaint);

    int thumbOutlineAlpha = Math.round(Color.alpha(thumbBorderColor) * (1f - thumbProgress));
    if (thumbOutlineAlpha > 0) {
      thumbBorderPaint.setColor(ColorUtils.setAlphaComponent(thumbBorderColor, thumbOutlineAlpha));
      canvas.drawRoundRect(thumbRect, thumbRadius, thumbRadius, thumbBorderPaint);
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelAnimator();
    thumbProgress = checked ? 1f : 0f;
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.checked = checked;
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
    setChecked(saved.checked, false);
  }

  /** Package-private progress reader for tests verifying animation interpolation and snap state. */
  float getThumbProgress() {
    return thumbProgress;
  }

  private void updateThumbPosition(boolean animate) {
    float target = checked ? 1f : 0f;
    if (!animate || !isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      cancelAnimator();
      if (thumbProgress != target) {
        thumbProgress = target;
        invalidate();
      }
      return;
    }
    if (thumbAnimator == null) {
      thumbAnimator = new ValueAnimator();
      thumbAnimator.setDuration(TOGGLE_ANIMATION_MS);
      thumbAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
      thumbAnimator.addUpdateListener(
          animation -> {
            thumbProgress = (Float) animation.getAnimatedValue();
            invalidate();
          });
    } else {
      thumbAnimator.cancel();
    }
    thumbAnimator.setFloatValues(thumbProgress, target);
    thumbAnimator.start();
  }

  private void cancelAnimator() {
    if (thumbAnimator != null) {
      thumbAnimator.cancel();
    }
  }

  private void updateEnabledVisualAlpha() {
    setAlpha(isEnabled() ? 1f : 0.45f);
  }

  private static final class SavedState extends BaseSavedState {
    boolean checked;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      checked = in.readInt() == 1;
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(checked ? 1 : 0);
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
