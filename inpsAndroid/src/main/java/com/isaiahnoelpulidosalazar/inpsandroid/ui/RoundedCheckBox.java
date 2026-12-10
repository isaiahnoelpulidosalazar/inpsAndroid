package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Checkable;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.graphics.ColorUtils;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.Objects;

/**
 * Modern rounded checkbox component implementing {@link Checkable}, supporting selectable visual
 * styles ({@link Style#CARD}, {@link Style#PILL}, {@link Style#MINIMAL}) and a configurable bounce
 * animation toggle ({@code app:inpsBounceAnimation} / {@link #setBounceAnimationEnabled}).
 *
 * <pre>{@code
 * <com.isaiahnoelpulidosalazar.inpsandroid.ui.RoundedCheckBox
 *     android:layout_width="match_parent"
 *     android:layout_height="wrap_content"
 *     android:text="Enable bounce animation"
 *     android:checked="true"
 *     app:inpsCheckStyle="card"
 *     app:inpsBounceAnimation="true"
 *     app:inpsCornerRadius="14dp" />
 * }</pre>
 */
public class RoundedCheckBox extends LinearLayout implements Checkable {

  /** Visual presentation styles for {@link RoundedCheckBox}. */
  public enum Style {
    /** Rounded card container with border and soft primary tint when checked. */
    CARD,
    /** Full capsule pill container with border and soft primary tint when checked. */
    PILL,
    /** Borderless minimal row with ripple feedback and rounded checkbox indicator. */
    MINIMAL
  }

  /** Listener notified when the checked state changes. */
  public interface OnCheckedChangeListener {
    /**
     * Called when the checked state of a {@link RoundedCheckBox} changes.
     *
     * @param checkBox the checkbox whose state changed
     * @param isChecked the new checked state
     */
    void onCheckedChanged(RoundedCheckBox checkBox, boolean isChecked);
  }

  private static final float DEFAULT_CORNER_RADIUS_DP = 12f;
  private static final float PILL_RADIUS_DP = 999f;
  private static final long CHECK_ANIMATION_MS = 180L;
  private static final long CONTAINER_ANIMATION_MS = 160L;

  private final CheckIndicatorView indicatorView;
  private final AppCompatTextView labelView;

  private Style style = Style.CARD;
  private float cornerRadiusPx;
  private boolean hasExplicitCornerRadius;
  private boolean bounceAnimationEnabled = true;
  private boolean checked;
  private boolean broadcasting;
  private OnCheckedChangeListener checkedChangeListener;

  /**
   * Programmatic constructor creating a rounded checkbox with {@link Style#CARD} styling.
   *
   * @param context Android context
   */
  public RoundedCheckBox(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code inpsCheckStyle}, {@code inpsBounceAnimation}, {@code
   * inpsCornerRadius}, {@code android:text}, and {@code android:checked}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedCheckBox(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  @SuppressLint("CustomViewStyleable")
  public RoundedCheckBox(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    setOrientation(HORIZONTAL);
    setGravity(Gravity.CENTER_VERTICAL);
    setClickable(true);
    setFocusable(true);
    setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 48f)));

    int horizontalPad = Math.round(RoundedViewHelper.dp(context, 14f));
    int verticalPad = Math.round(RoundedViewHelper.dp(context, 12f));
    setPadding(horizontalPad, verticalPad, horizontalPad, verticalPad);

    cornerRadiusPx = RoundedViewHelper.dp(context, DEFAULT_CORNER_RADIUS_DP);

    int primaryColor =
        resolveThemeColor(context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    int textPrimary =
        resolveThemeColor(context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int outlineColor = ColorUtils.setAlphaComponent(textPrimary, 96);

    indicatorView = new CheckIndicatorView(context, primaryColor, outlineColor);
    int boxSize = Math.round(RoundedViewHelper.dp(context, 22f));
    LayoutParams boxParams = new LayoutParams(boxSize, boxSize);
    addView(indicatorView, boxParams);

    labelView = new AppCompatTextView(context);
    labelView.setTextColor(textPrimary);
    labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
    labelView.setSingleLine(false);
    labelView.setMaxLines(2);
    labelView.setEllipsize(TextUtils.TruncateAt.END);
    LayoutParams textParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
    textParams.setMarginStart(Math.round(RoundedViewHelper.dp(context, 12f)));
    addView(labelView, textParams);

    if (attrs != null) {
      TypedArray std =
          context.obtainStyledAttributes(
              attrs, new int[] {android.R.attr.text, android.R.attr.checked});
      try {
        CharSequence initialText = std.getText(0);
        if (initialText != null) {
          labelView.setText(initialText);
        }
        checked = std.getBoolean(1, false);
      } finally {
        std.recycle();
      }

      TypedArray a =
          context.obtainStyledAttributes(attrs, R.styleable.InpsRoundedCheckBox, defStyleAttr, 0);
      try {
        bounceAnimationEnabled =
            a.getBoolean(R.styleable.InpsRoundedCheckBox_inpsBounceAnimation, true);
        Style[] styles = Style.values();
        int idx = a.getInt(R.styleable.InpsRoundedCheckBox_inpsCheckStyle, Style.CARD.ordinal());
        style = styles[Math.max(0, Math.min(idx, styles.length - 1))];
        if (a.hasValue(R.styleable.InpsRoundedCheckBox_inpsCornerRadius)) {
          hasExplicitCornerRadius = true;
          cornerRadiusPx =
              a.getDimension(R.styleable.InpsRoundedCheckBox_inpsCornerRadius, cornerRadiusPx);
        }
      } finally {
        a.recycle();
      }
    }

    applyVisualState(false);
  }

  @Override
  public boolean performClick() {
    toggle();
    return super.performClick();
  }

  @Override
  public void toggle() {
    setChecked(!checked, bounceAnimationEnabled);
  }

  @Override
  public boolean isChecked() {
    return checked;
  }

  /**
   * Sets the checked state immediately without triggering the bounce animation.
   *
   * @param checked {@code true} to check, {@code false} to uncheck
   */
  @Override
  public void setChecked(boolean checked) {
    setChecked(checked, false);
  }

  /**
   * Sets the checked state and optionally runs the bounce animation when {@link
   * #isBounceAnimationEnabled()} is {@code true}.
   *
   * @param checked {@code true} to check, {@code false} to uncheck
   * @param animate {@code true} to animate with an overshoot bounce if enabled
   */
  public void setChecked(boolean checked, boolean animate) {
    boolean changed = this.checked != checked;
    this.checked = checked;
    applyVisualState(animate && bounceAnimationEnabled);
    if (changed && !broadcasting && checkedChangeListener != null) {
      broadcasting = true;
      try {
        checkedChangeListener.onCheckedChanged(this, this.checked);
      } finally {
        broadcasting = false;
      }
    }
  }

  /**
   * Enables or disables the overshoot bounce animation when toggled.
   *
   * @param enabled {@code true} to play bounce animations on toggle
   */
  public void setBounceAnimationEnabled(boolean enabled) {
    this.bounceAnimationEnabled = enabled;
    if (!enabled) {
      cancelBounce();
    }
  }

  /**
   * Checks whether toggle bounce animations are currently enabled.
   *
   * @return {@code true} if bounce animations play when toggled
   */
  public boolean isBounceAnimationEnabled() {
    return bounceAnimationEnabled;
  }

  /**
   * Sets the container presentation style ({@link Style#CARD}, {@link Style#PILL}, or {@link
   * Style#MINIMAL}).
   *
   * @param style visual style to apply
   */
  public void setStyle(@NonNull Style style) {
    this.style = Objects.requireNonNull(style, "style");
    applyVisualState(false);
  }

  /**
   * Returns the current visual presentation style.
   *
   * @return active {@link Style}
   */
  public Style getStyle() {
    return style;
  }

  /**
   * Sets corner radius in dp for {@link Style#CARD} and {@link Style#MINIMAL}.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    hasExplicitCornerRadius = true;
    cornerRadiusPx = RoundedViewHelper.dp(getContext(), dp);
    applyVisualState(false);
  }

  /**
   * Updates the checkbox label text.
   *
   * @param text label text, or {@code null} to clear
   */
  public void setText(@Nullable CharSequence text) {
    labelView.setText(text);
  }

  /**
   * Updates the checkbox label text from a string resource.
   *
   * @param resId string resource identifier
   */
  public void setText(@StringRes int resId) {
    labelView.setText(resId);
  }

  /**
   * Returns the current label text.
   *
   * @return label {@link CharSequence}
   */
  public CharSequence getText() {
    return labelView.getText();
  }

  /**
   * Exposes the internal label {@link TextView} for typography customization.
   *
   * @return internal label view
   */
  public TextView getLabelView() {
    return labelView;
  }

  /**
   * Registers a callback notified whenever the checked state changes.
   *
   * @param listener callback listener, or {@code null} to remove
   */
  public void setOnCheckedChangeListener(@Nullable OnCheckedChangeListener listener) {
    this.checkedChangeListener = listener;
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return "android.widget.CheckBox";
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
      androidx.core.view.accessibility.AccessibilityNodeInfoCompat.wrap(info).setChecked(checked);
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelBounce();
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.checked = checked;
    state.bounceEnabled = bounceAnimationEnabled;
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
    bounceAnimationEnabled = saved.bounceEnabled;
    setChecked(saved.checked, false);
  }

  private void applyVisualState(boolean animateToggle) {
    boolean shouldAnimate =
        animateToggle && isAttachedToWindow() && RoundedViewHelper.areAnimatorsEnabled();
    indicatorView.setChecked(checked, shouldAnimate);
    updateContainerBackground();
    if (shouldAnimate) {
      playBounce();
    }
  }

  private void updateContainerBackground() {
    Context context = getContext();
    int primaryColor =
        resolveThemeColor(context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    int bgColor = resolveThemeColor(context, android.R.attr.colorBackground, Color.WHITE);
    int textColor =
        resolveThemeColor(context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int rippleColor =
        resolveThemeColor(
            context,
            androidx.appcompat.R.attr.colorControlHighlight,
            ColorUtils.setAlphaComponent(primaryColor, 36));

    float radiusPx;
    if (style == Style.PILL) {
      radiusPx = RoundedViewHelper.dp(context, PILL_RADIUS_DP);
    } else if (style == Style.MINIMAL && !hasExplicitCornerRadius) {
      radiusPx = RoundedViewHelper.dp(context, 8f);
    } else {
      radiusPx = cornerRadiusPx;
    }

    GradientDrawable shape = new GradientDrawable();
    shape.setCornerRadius(radiusPx);

    if (style == Style.MINIMAL) {
      shape.setColor(checked ? ColorUtils.setAlphaComponent(primaryColor, 18) : Color.TRANSPARENT);
      setBackground(
          new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, createMask(radiusPx)));
      return;
    }

    int fillColor =
        checked
            ? ColorUtils.compositeColors(ColorUtils.setAlphaComponent(primaryColor, 26), bgColor)
            : bgColor;
    int strokeColor = checked ? primaryColor : ColorUtils.setAlphaComponent(textColor, 40);
    int strokeWidthPx = Math.max(1, Math.round(RoundedViewHelper.dp(context, checked ? 1.5f : 1f)));

    shape.setColor(fillColor);
    shape.setStroke(strokeWidthPx, strokeColor);
    setBackground(
        new RippleDrawable(ColorStateList.valueOf(rippleColor), shape, createMask(radiusPx)));
  }

  private static GradientDrawable createMask(float radiusPx) {
    GradientDrawable mask = new GradientDrawable();
    mask.setColor(Color.WHITE);
    mask.setCornerRadius(radiusPx);
    return mask;
  }

  private void playBounce() {
    indicatorView.animate().cancel();
    indicatorView.setScaleX(0.90f);
    indicatorView.setScaleY(0.90f);
    indicatorView
        .animate()
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(CHECK_ANIMATION_MS)
        .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
        .start();

    if (style != Style.MINIMAL) {
      animate().cancel();
      setScaleX(0.985f);
      setScaleY(0.985f);
      animate()
          .scaleX(1f)
          .scaleY(1f)
          .setDuration(CONTAINER_ANIMATION_MS)
          .setInterpolator(RoundedViewHelper.GENTLE_INTERPOLATOR)
          .start();
    }
  }

  private void cancelBounce() {
    indicatorView.cancelAnimation();
    RoundedViewHelper.clearViewAnimation(indicatorView);
    RoundedViewHelper.clearViewAnimation(this);
  }

  private static int resolveThemeColor(Context context, int attr, int fallback) {
    return RoundedViewHelper.resolveThemeColor(context, attr, fallback);
  }

  /** Custom-drawn rounded square checkbox indicator with progressive checkmark animation. */
  private static final class CheckIndicatorView extends View {
    private static final float FIRST_SEGMENT_FRACTION = 0.36f;

    private final Paint boxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boxRect = new RectF();
    private final Path checkPath = new Path();
    private final float cornerRadiusPx;
    private final float strokeWidthPx;
    private final int primaryColor;
    private final int uncheckedOutlineColor;
    private final int outlineBaseAlpha;
    private boolean isBoxChecked;
    private float checkProgress;
    private ValueAnimator progressAnimator;

    CheckIndicatorView(Context context, int primaryColor, int uncheckedOutlineColor) {
      super(context);
      this.primaryColor = primaryColor;
      this.uncheckedOutlineColor = uncheckedOutlineColor;
      this.outlineBaseAlpha = Color.alpha(uncheckedOutlineColor);
      this.cornerRadiusPx = RoundedViewHelper.dp(context, 6f);
      this.strokeWidthPx = RoundedViewHelper.dp(context, 2f);

      boxPaint.setStyle(Paint.Style.FILL);
      boxPaint.setColor(primaryColor);
      strokePaint.setStyle(Paint.Style.STROKE);
      strokePaint.setStrokeWidth(strokeWidthPx);
      strokePaint.setColor(uncheckedOutlineColor);

      int checkmarkColor =
          ColorUtils.calculateLuminance(primaryColor) < 0.5 ? Color.WHITE : Color.BLACK;
      checkPaint.setStyle(Paint.Style.STROKE);
      checkPaint.setColor(checkmarkColor);
      checkPaint.setStrokeWidth(RoundedViewHelper.dp(context, 2.2f));
      checkPaint.setStrokeCap(Paint.Cap.ROUND);
      checkPaint.setStrokeJoin(Paint.Join.ROUND);
    }

    void setChecked(boolean checked, boolean animate) {
      boolean changed = this.isBoxChecked != checked;
      this.isBoxChecked = checked;
      float target = checked ? 1f : 0f;
      if (!animate) {
        if (progressAnimator != null) {
          progressAnimator.cancel();
        }
        if (changed || checkProgress != target) {
          checkProgress = target;
          invalidate();
        }
        return;
      }
      if (progressAnimator == null) {
        progressAnimator = new ValueAnimator();
        progressAnimator.setDuration(CHECK_ANIMATION_MS);
        progressAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
        progressAnimator.addUpdateListener(
            anim -> {
              checkProgress = (Float) anim.getAnimatedValue();
              invalidate();
            });
      } else {
        progressAnimator.cancel();
      }
      progressAnimator.setFloatValues(checkProgress, target);
      progressAnimator.start();
    }

    void cancelAnimation() {
      if (progressAnimator != null) {
        progressAnimator.cancel();
      }
      checkProgress = isBoxChecked ? 1f : 0f;
      invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
      super.onDraw(canvas);
      float halfStroke = strokeWidthPx / 2f;
      boxRect.set(halfStroke, halfStroke, getWidth() - halfStroke, getHeight() - halfStroke);

      if (checkProgress < 1f) {
        int outlineAlpha = Math.round(outlineBaseAlpha * (1f - checkProgress));
        if (outlineAlpha > 0) {
          strokePaint.setColor(ColorUtils.setAlphaComponent(uncheckedOutlineColor, outlineAlpha));
          canvas.drawRoundRect(boxRect, cornerRadiusPx, cornerRadiusPx, strokePaint);
        }
      }

      if (checkProgress > 0.01f) {
        int fillAlpha = Math.min(255, Math.round(255f * Math.min(1f, checkProgress * 1.15f)));
        boxPaint.setAlpha(fillAlpha);
        canvas.drawRoundRect(boxRect, cornerRadiusPx, cornerRadiusPx, boxPaint);

        float drawT = Math.max(0f, Math.min(1f, (checkProgress - 0.2f) / 0.8f));
        if (drawT > 0f) {
          float w = getWidth();
          float h = getHeight();
          float x0 = w * 0.26f;
          float y0 = h * 0.52f;
          float x1 = w * 0.43f;
          float y1 = h * 0.69f;
          float x2 = w * 0.74f;
          float y2 = h * 0.33f;

          checkPath.reset();
          checkPath.moveTo(x0, y0);
          if (drawT <= FIRST_SEGMENT_FRACTION) {
            float seg = drawT / FIRST_SEGMENT_FRACTION;
            checkPath.lineTo(x0 + (x1 - x0) * seg, y0 + (y1 - y0) * seg);
          } else {
            float seg = (drawT - FIRST_SEGMENT_FRACTION) / (1f - FIRST_SEGMENT_FRACTION);
            checkPath.lineTo(x1, y1);
            checkPath.lineTo(x1 + (x2 - x1) * seg, y1 + (y2 - y1) * seg);
          }
          checkPaint.setAlpha(fillAlpha);
          canvas.drawPath(checkPath, checkPaint);
        }
      }
    }
  }

  private static final class SavedState extends BaseSavedState {
    boolean checked;
    boolean bounceEnabled;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      checked = in.readInt() == 1;
      bounceEnabled = in.readInt() == 1;
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(checked ? 1 : 0);
      out.writeInt(bounceEnabled ? 1 : 0);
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
