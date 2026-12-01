package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;

/**
 * Collapsible container extending {@link RoundedLinearLayout} with a clickable header, 180-degree
 * rotating chevron indicator (180ms), and smooth height expansion/collapse guarded against
 * rapid-tap animation conflicts. Supports {@code app:inpsCardTitle}, {@code app:inpsExpanded},
 * {@code app:inpsCornerRadius}, {@code app:inpsIsTranslucent}, accessibility state descriptions,
 * and {@link SavedState} restoration.
 *
 * <pre>{@code
 * ExpandableCard card = findViewById(R.id.details_card);
 * card.setTitle("Shipping Details");
 * card.setExpanded(true);
 * card.setOnExpandedChangeListener((c, expanded) -> logToggle(expanded));
 * }</pre>
 */
public class ExpandableCard extends RoundedLinearLayout {

  /** Callback invoked when {@link ExpandableCard} expands or collapses. */
  public interface OnExpandedChangeListener {
    /**
     * Called when expansion state changes.
     *
     * @param card the toggled {@link ExpandableCard}
     * @param expanded {@code true} when expanded, {@code false} when collapsed
     */
    void onExpandedChanged(@NonNull ExpandableCard card, boolean expanded);
  }

  private static final long EXPAND_ANIMATION_MS = 180L;
  private static final float CHEVRON_COLLAPSED_ROTATION = 0f;
  private static final float CHEVRON_EXPANDED_ROTATION = 180f;

  private final LinearLayout headerView;
  private final AppCompatTextView titleView;
  private final ImageView chevronView;
  private final LinearLayout contentContainer;
  private final boolean internalReady;

  private boolean translucent;
  private float cornerRadiusPx;
  private boolean expanded;
  private boolean transitionCanceled;

  @Nullable private ValueAnimator heightAnimator;
  @Nullable private OnExpandedChangeListener expandedChangeListener;

  /**
   * Programmatic constructor creating a collapsed {@link ExpandableCard}.
   *
   * @param context Android context
   */
  public ExpandableCard(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCardTitle}, {@code app:inpsExpanded}, {@code
   * app:inpsCornerRadius}, and {@code app:inpsIsTranslucent}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public ExpandableCard(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public ExpandableCard(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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
  public ExpandableCard(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setOrientation(VERTICAL);

    cornerRadiusPx = RoundedViewHelper.dp(context, RoundedViewHelper.DEFAULT_LAYOUT_RADIUS_DP);

    headerView = new LinearLayout(context);
    headerView.setOrientation(HORIZONTAL);
    headerView.setGravity(Gravity.CENTER_VERTICAL);
    headerView.setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 48f)));
    int hPad = Math.round(RoundedViewHelper.dp(context, 16f));
    int vPad = Math.round(RoundedViewHelper.dp(context, 12f));
    headerView.setPaddingRelative(hPad, vPad, hPad, vPad);
    headerView.setClickable(true);
    headerView.setFocusable(true);
    headerView.setOnClickListener(v -> toggle());

    titleView = new AppCompatTextView(context);
    titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
    titleView.setTypeface(titleView.getTypeface(), Typeface.BOLD);
    titleView.setMaxLines(2);
    titleView.setEllipsize(TextUtils.TruncateAt.END);
    headerView.addView(titleView, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

    chevronView = new ImageView(context);
    chevronView.setImageResource(R.drawable.inps_ic_chevron_down);
    chevronView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    int iconSize = Math.round(RoundedViewHelper.dp(context, 20f));
    LayoutParams chevronParams = new LayoutParams(iconSize, iconSize);
    chevronParams.setMarginStart(Math.round(RoundedViewHelper.dp(context, 12f)));
    headerView.addView(chevronView, chevronParams);

    contentContainer = new LinearLayout(context);
    contentContainer.setOrientation(VERTICAL);
    int contentBottomPad = Math.round(RoundedViewHelper.dp(context, 12f));
    contentContainer.setPaddingRelative(hPad, 0, hPad, contentBottomPad);

    super.addView(
        headerView, -1, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    super.addView(
        contentContainer,
        -1,
        new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    internalReady = true;

    CharSequence initialTitle = null;
    boolean initialExpanded = false;
    if (attrs != null) {
      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsExpandableCard, defStyleAttr, defStyleRes);
      try {
        translucent = custom.getBoolean(R.styleable.InpsExpandableCard_inpsIsTranslucent, false);
        cornerRadiusPx =
            Math.max(
                0f,
                custom.getDimension(
                    R.styleable.InpsExpandableCard_inpsCornerRadius, cornerRadiusPx));
        initialTitle = custom.getText(R.styleable.InpsExpandableCard_inpsCardTitle);
        initialExpanded = custom.getBoolean(R.styleable.InpsExpandableCard_inpsExpanded, false);
      } finally {
        custom.recycle();
      }
    }

    if (initialTitle != null) {
      titleView.setText(initialTitle);
    }
    applyHeaderContrast();
    setExpanded(initialExpanded, false);
  }

  @Override
  public void addView(View child, int index, ViewGroup.LayoutParams params) {
    if (!internalReady || child == headerView || child == contentContainer) {
      super.addView(child, index, params);
    } else {
      contentContainer.addView(child, index, params);
    }
  }

  @Override
  public void removeView(View view) {
    if (view != headerView && view != contentContainer && view.getParent() == contentContainer) {
      contentContainer.removeView(view);
    } else {
      super.removeView(view);
    }
  }

  /**
   * Sets the header title text.
   *
   * @param title header title text, or {@code null} to clear
   */
  public void setTitle(@Nullable CharSequence title) {
    titleView.setText(title);
    syncAccessibilityState();
  }

  /**
   * Sets the header title from a string resource.
   *
   * @param resId string resource identifier
   */
  public void setTitle(@StringRes int resId) {
    setTitle(getContext().getString(resId));
  }

  /**
   * Returns the current header title text.
   *
   * @return title {@link CharSequence}
   */
  @NonNull
  public CharSequence getTitle() {
    return titleView.getText();
  }

  /**
   * Replaces the collapsible body content with a single view, or clears existing content when
   * {@code null}.
   *
   * @param view body content view, or {@code null}
   */
  public void setContentView(@Nullable View view) {
    contentContainer.removeAllViews();
    if (view != null) {
      contentContainer.addView(view);
    }
  }

  /** Removes all child views from the collapsible content container. */
  public void clearContent() {
    contentContainer.removeAllViews();
  }

  /** Toggles between expanded and collapsed states with animation when attached. */
  public void toggle() {
    setExpanded(!expanded, true);
  }

  /**
   * Expands or collapses the card body, animating over 180ms when attached and animators are
   * enabled.
   *
   * @param expanded {@code true} to expand, {@code false} to collapse
   */
  public void setExpanded(boolean expanded) {
    setExpanded(expanded, true);
  }

  /**
   * Expands or collapses the card body, optionally animating the height and chevron transition.
   *
   * @param targetExpanded {@code true} to expand, {@code false} to collapse
   * @param animate {@code true} to animate over 180ms, {@code false} to snap immediately
   */
  public void setExpanded(boolean targetExpanded, boolean animate) {
    boolean changed = this.expanded != targetExpanded;
    this.expanded = targetExpanded;
    syncAccessibilityState();

    if (!animate || !isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      cancelHeightAnimator();
      chevronView.animate().cancel();
      chevronView.setRotation(
          targetExpanded ? CHEVRON_EXPANDED_ROTATION : CHEVRON_COLLAPSED_ROTATION);
      applyFinalBodyState(targetExpanded);
      if (changed && expandedChangeListener != null) {
        expandedChangeListener.onExpandedChanged(this, targetExpanded);
      }
      return;
    }

    ViewGroup.LayoutParams lp = contentContainer.getLayoutParams();
    int startHeight;
    if (contentContainer.getVisibility() == View.GONE) {
      startHeight = 0;
    } else {
      startHeight = Math.max(contentContainer.getHeight(), Math.max(0, lp.height));
    }

    int endHeight;
    if (targetExpanded) {
      contentContainer.setVisibility(View.VISIBLE);
      lp.height = LayoutParams.WRAP_CONTENT;
      int availW =
          getWidth() > 0 ? Math.max(0, getWidth() - getPaddingLeft() - getPaddingRight()) : 0;
      int wSpec =
          availW > 0
              ? MeasureSpec.makeMeasureSpec(availW, MeasureSpec.EXACTLY)
              : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
      contentContainer.measure(wSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
      endHeight = contentContainer.getMeasuredHeight();
    } else {
      endHeight = 0;
    }

    animateChevron(targetExpanded);

    if (startHeight == endHeight) {
      cancelHeightAnimator();
      applyFinalBodyState(targetExpanded);
      if (changed && expandedChangeListener != null) {
        expandedChangeListener.onExpandedChanged(this, targetExpanded);
      }
      return;
    }

    lp.height = startHeight;
    contentContainer.setLayoutParams(lp);
    startHeightTransition(startHeight, endHeight);

    if (changed && expandedChangeListener != null) {
      expandedChangeListener.onExpandedChanged(this, targetExpanded);
    }
  }

  /**
   * Returns whether the card body is currently expanded.
   *
   * @return {@code true} when expanded
   */
  public boolean isExpanded() {
    return expanded;
  }

  /**
   * Registers a callback invoked whenever expansion state changes.
   *
   * @param listener expansion state callback, or {@code null} to remove
   */
  public void setOnExpandedChangeListener(@Nullable OnExpandedChangeListener listener) {
    this.expandedChangeListener = listener;
  }

  /**
   * Switches between solid theme primary background and translucent tinted background, updating
   * header text and chevron contrast automatically.
   *
   * @param translucent {@code true} for translucent card surface, {@code false} for solid primary
   */
  public void setTranslucent(boolean translucent) {
    this.translucent = translucent;
    GradientDrawable bg =
        RoundedViewHelper.createBackground(getContext(), translucent, cornerRadiusPx);
    setBackground(bg);
    applyHeaderContrast();
  }

  /**
   * Updates the card background corner radius in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    cornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    if (getBackground() instanceof GradientDrawable) {
      ((GradientDrawable) getBackground().mutate()).setCornerRadius(cornerRadiusPx);
      invalidateOutline();
    }
  }

  /**
   * Returns the clickable header row container.
   *
   * @return header {@link LinearLayout}
   */
  @NonNull
  public LinearLayout getHeaderView() {
    return headerView;
  }

  /**
   * Returns the header title {@link AppCompatTextView}.
   *
   * @return header title view
   */
  @NonNull
  public AppCompatTextView getTitleView() {
    return titleView;
  }

  /**
   * Returns the rotating trailing chevron {@link ImageView}.
   *
   * @return chevron view
   */
  @NonNull
  public ImageView getChevronView() {
    return chevronView;
  }

  /**
   * Returns the collapsible body container holding child views.
   *
   * @return content {@link LinearLayout}
   */
  @NonNull
  public LinearLayout getContentContainer() {
    return contentContainer;
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelHeightAnimator();
    chevronView.animate().cancel();
    chevronView.setRotation(expanded ? CHEVRON_EXPANDED_ROTATION : CHEVRON_COLLAPSED_ROTATION);
    applyFinalBodyState(expanded);
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.expanded = expanded;
    CharSequence currentTitle = titleView.getText();
    state.title = currentTitle != null ? currentTitle.toString() : null;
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
    if (saved.title != null) {
      titleView.setText(saved.title);
    }
    setExpanded(saved.expanded, false);
  }

  private void startHeightTransition(int startHeight, int endHeight) {
    cancelHeightAnimator();
    if (heightAnimator == null) {
      heightAnimator = new ValueAnimator();
      heightAnimator.setDuration(EXPAND_ANIMATION_MS);
      heightAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
      heightAnimator.addUpdateListener(
          animation -> {
            int animatedHeight = (Integer) animation.getAnimatedValue();
            ViewGroup.LayoutParams lp = contentContainer.getLayoutParams();
            lp.height = animatedHeight;
            contentContainer.setLayoutParams(lp);
          });
      heightAnimator.addListener(
          new AnimatorListenerAdapter() {
            @Override
            public void onAnimationCancel(Animator animation) {
              transitionCanceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
              if (!transitionCanceled) {
                applyFinalBodyState(expanded);
              }
            }
          });
    }
    transitionCanceled = false;
    heightAnimator.setIntValues(startHeight, endHeight);
    heightAnimator.start();
  }

  private void cancelHeightAnimator() {
    if (heightAnimator != null && heightAnimator.isStarted()) {
      transitionCanceled = true;
      heightAnimator.cancel();
    }
  }

  private void applyFinalBodyState(boolean isExpanded) {
    ViewGroup.LayoutParams lp = contentContainer.getLayoutParams();
    lp.height = LayoutParams.WRAP_CONTENT;
    contentContainer.setLayoutParams(lp);
    contentContainer.setVisibility(isExpanded ? View.VISIBLE : View.GONE);
  }

  private void animateChevron(boolean expand) {
    float targetRotation = expand ? CHEVRON_EXPANDED_ROTATION : CHEVRON_COLLAPSED_ROTATION;
    chevronView.animate().cancel();
    chevronView
        .animate()
        .rotation(targetRotation)
        .setDuration(EXPAND_ANIMATION_MS)
        .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
        .start();
  }

  private void applyHeaderContrast() {
    Context context = getContext();
    int referenceBg =
        translucent
            ? RoundedViewHelper.resolveThemeColor(
                context, android.R.attr.colorBackground, Color.WHITE)
            : RoundedViewHelper.resolveThemeColor(
                context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    boolean darkBg = ColorUtils.calculateLuminance(referenceBg) < 0.5;
    int foregroundColor = darkBg ? Color.WHITE : Color.rgb(15, 23, 42);
    titleView.setTextColor(foregroundColor);
    ImageViewCompat.setImageTintList(chevronView, ColorStateList.valueOf(foregroundColor));
  }

  private void syncAccessibilityState() {
    String stateText =
        getContext()
            .getString(
                expanded
                    ? R.string.inps_expandable_state_expanded
                    : R.string.inps_expandable_state_collapsed);
    ViewCompat.setStateDescription(headerView, stateText);
  }

  private static final class SavedState extends BaseSavedState {
    boolean expanded;
    @Nullable String title;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      expanded = in.readInt() == 1;
      title = in.readString();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(expanded ? 1 : 0);
      out.writeString(title);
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
