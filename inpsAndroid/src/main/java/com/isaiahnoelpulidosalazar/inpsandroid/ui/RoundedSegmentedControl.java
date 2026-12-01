package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Horizontal pill-shaped segmented control with an animated sliding selection indicator pill (180ms
 * smooth bounds transition and text contrast crossfade) for switching tabs or filter categories
 * without ViewPager boilerplate. Supports {@code app:inpsCornerRadius}, {@code app:inpsSegments},
 * {@link SavedState} restoration, and accessibility collection semantics.
 *
 * <pre>{@code
 * RoundedSegmentedControl tabs = findViewById(R.id.filter_tabs);
 * tabs.setSegments("All", "Active", "Archived");
 * tabs.setSelectedIndex(0);
 * tabs.setOnSegmentSelectedListener((index, label) -> applyFilter(index, label));
 * }</pre>
 */
public class RoundedSegmentedControl extends LinearLayout {

  /** Sentinel index indicating no segment is selected (when the segment list is empty). */
  public static final int NO_SELECTION = -1;

  /** Callback invoked when the active segment changes. */
  public interface OnSegmentSelectedListener {
    /**
     * Called when a segment becomes selected.
     *
     * @param index zero-based segment index
     * @param label text label of the selected segment
     */
    void onSegmentSelected(int index, @NonNull String label);
  }

  private static final long SLIDE_ANIMATION_MS = 180L;
  private static final float TRACK_PADDING_DP = 4f;
  private static final float DEFAULT_PILL_RADIUS_DP = 999f;

  private final List<String> segments = new ArrayList<>();
  private final List<AppCompatTextView> segmentViews = new ArrayList<>();
  private final Paint indicatorPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF indicatorRect = new RectF();
  private final GradientDrawable trackBackground = new GradientDrawable();

  private final int trackPaddingPx;
  private final int segmentMinHeightPx;
  private final int segmentHPadPx;
  private final int inactiveTextColor;
  private int indicatorColor;
  private int activeTextColor;

  private boolean hasExplicitCornerRadius;
  private float cornerRadiusPx;
  private int selectedIndex = NO_SELECTION;
  private int pendingRestoredIndex = NO_SELECTION;
  private boolean hasLaidOutIndicator;
  private boolean broadcasting;

  private float indicatorLeft;
  private float indicatorTop;
  private float indicatorRight;
  private float indicatorBottom;
  private float startLeft;
  private float startRight;
  private float targetLeft;
  private float targetRight;
  private int animatingFromIndex = NO_SELECTION;
  private int animatingToIndex = NO_SELECTION;
  private float slideProgress = 1f;

  @Nullable private ValueAnimator slideAnimator;
  @Nullable private OnSegmentSelectedListener segmentSelectedListener;

  /**
   * Programmatic constructor creating a pill-shaped horizontal segmented control.
   *
   * @param context Android context
   */
  public RoundedSegmentedControl(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius} and {@code app:inpsSegments}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedSegmentedControl(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedSegmentedControl(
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
  public RoundedSegmentedControl(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setOrientation(HORIZONTAL);
    setGravity(Gravity.CENTER_VERTICAL);
    setWillNotDraw(false);
    setClipChildren(true);
    setClipToPadding(true);

    trackPaddingPx = Math.round(RoundedViewHelper.dp(context, TRACK_PADDING_DP));
    segmentMinHeightPx = Math.round(RoundedViewHelper.dp(context, 40f));
    segmentHPadPx = Math.round(RoundedViewHelper.dp(context, 12f));
    setPadding(trackPaddingPx, trackPaddingPx, trackPaddingPx, trackPaddingPx);
    setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 48f)));

    cornerRadiusPx = RoundedViewHelper.dp(context, DEFAULT_PILL_RADIUS_DP);

    int textPrimary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int surfaceBg =
        RoundedViewHelper.resolveThemeColor(context, android.R.attr.colorBackground, Color.WHITE);
    indicatorColor =
        RoundedViewHelper.resolveThemeColor(
            context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));

    inactiveTextColor = ColorUtils.setAlphaComponent(textPrimary, 192);
    updateIndicatorColors();

    int trackFill =
        ColorUtils.compositeColors(ColorUtils.setAlphaComponent(textPrimary, 20), surfaceBg);
    int trackBorder = ColorUtils.setAlphaComponent(textPrimary, 36);
    trackBackground.setColor(trackFill);
    trackBackground.setStroke(
        Math.max(1, Math.round(RoundedViewHelper.dp(context, 1f))), trackBorder);
    trackBackground.setCornerRadius(cornerRadiusPx);
    setBackground(trackBackground);
    setOutlineProvider(ViewOutlineProvider.BACKGROUND);
    setClipToOutline(true);

    String[] initialSegments = null;
    if (attrs != null) {
      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsRoundedSegmentedControl, defStyleAttr, defStyleRes);
      try {
        if (custom.hasValue(R.styleable.InpsRoundedSegmentedControl_inpsCornerRadius)) {
          hasExplicitCornerRadius = true;
          cornerRadiusPx =
              Math.max(
                  0f,
                  custom.getDimension(
                      R.styleable.InpsRoundedSegmentedControl_inpsCornerRadius, cornerRadiusPx));
          trackBackground.setCornerRadius(cornerRadiusPx);
        }
        int arrayResId =
            custom.getResourceId(R.styleable.InpsRoundedSegmentedControl_inpsSegments, 0);
        if (arrayResId != 0) {
          initialSegments = context.getResources().getStringArray(arrayResId);
        }
      } finally {
        custom.recycle();
      }
    }

    if (initialSegments != null && initialSegments.length > 0) {
      setSegments(Arrays.asList(initialSegments));
    }
  }

  /**
   * Replaces the segment labels and rebuilds child views. Restores any pending saved selection or
   * defaults to index {@code 0} when non-empty.
   *
   * @param labels ordered collection of segment titles
   */
  public void setSegments(@Nullable Collection<String> labels) {
    cancelSlideAnimator();
    segments.clear();
    segmentViews.clear();
    removeAllViews();
    hasLaidOutIndicator = false;

    if (labels != null) {
      for (String label : labels) {
        if (label != null) {
          segments.add(label);
        }
      }
    }

    if (segments.isEmpty()) {
      selectedIndex = NO_SELECTION;
      pendingRestoredIndex = NO_SELECTION;
      invalidate();
      return;
    }

    for (int i = 0; i < segments.size(); i++) {
      final int index = i;
      AppCompatTextView segment = createSegmentView(segments.get(i), index);
      segment.setOnClickListener(v -> selectFromUser(index));
      segmentViews.add(segment);
      LayoutParams lp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
      addView(segment, lp);
    }

    int targetSelection = 0;
    if (pendingRestoredIndex >= 0 && pendingRestoredIndex < segments.size()) {
      targetSelection = pendingRestoredIndex;
      pendingRestoredIndex = NO_SELECTION;
    } else if (selectedIndex >= 0 && selectedIndex < segments.size()) {
      targetSelection = selectedIndex;
    }
    setSelectedIndex(targetSelection, false);
  }

  /**
   * Convenience overload replacing segment labels from varargs.
   *
   * @param labels segment titles
   */
  public void setSegments(@NonNull String... labels) {
    setSegments(Arrays.asList(labels));
  }

  /**
   * Returns an unmodifiable snapshot of the configured segment labels.
   *
   * @return read-only list of segment titles
   */
  @NonNull
  public List<String> getSegments() {
    return Collections.unmodifiableList(segments);
  }

  /**
   * Selects the segment at {@code index} immediately without animation (safe for {@link
   * androidx.recyclerview.widget.RecyclerView} item binding).
   *
   * @param index zero-based segment index
   * @throws IndexOutOfBoundsException if {@code index} is out of range for non-empty segments
   */
  public void setSelectedIndex(int index) {
    setSelectedIndex(index, false);
  }

  /**
   * Selects the segment at {@code index} and optionally animates the indicator pill over 180ms.
   *
   * @param index zero-based segment index
   * @param animate {@code true} to animate the sliding pill when laid out and attached
   * @throws IndexOutOfBoundsException if {@code index} is out of range
   */
  public void setSelectedIndex(int index, boolean animate) {
    setSelectedIndexInternal(index, animate, false);
  }

  /**
   * Returns the zero-based index of the active segment, or {@link #NO_SELECTION} when empty.
   *
   * @return active segment index or {@link #NO_SELECTION}
   */
  public int getSelectedIndex() {
    return selectedIndex;
  }

  /**
   * Returns the active segment label, or {@code null} when no segment exists.
   *
   * @return selected segment label or {@code null}
   */
  @Nullable
  public String getSelectedLabel() {
    if (selectedIndex >= 0 && selectedIndex < segments.size()) {
      return segments.get(selectedIndex);
    }
    return null;
  }

  /**
   * Registers a callback invoked when the selected segment changes.
   *
   * @param listener selection listener, or {@code null} to remove
   */
  public void setOnSegmentSelectedListener(@Nullable OnSegmentSelectedListener listener) {
    this.segmentSelectedListener = listener;
  }

  /**
   * Sets the outer track corner radius in dp; the inner indicator pill adapts proportionally.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    hasExplicitCornerRadius = true;
    cornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    trackBackground.setCornerRadius(cornerRadiusPx);
    invalidateOutline();
    invalidate();
  }

  /**
   * Customizes the active sliding indicator pill fill color and updates active text contrast.
   *
   * @param color ARGB fill color for the sliding indicator pill
   */
  public void setIndicatorColor(@ColorInt int color) {
    this.indicatorColor = color;
    updateIndicatorColors();
    applyStaticSegmentStyles();
    invalidate();
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return "android.widget.TabWidget";
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    AccessibilityNodeInfoCompat compat = AccessibilityNodeInfoCompat.wrap(info);
    compat.setCollectionInfo(
        AccessibilityNodeInfoCompat.CollectionInfoCompat.obtain(
            1,
            segments.size(),
            false,
            AccessibilityNodeInfoCompat.CollectionInfoCompat.SELECTION_MODE_SINGLE));
  }

  @Override
  protected void onLayout(boolean changed, int l, int t, int r, int b) {
    super.onLayout(changed, l, t, r, b);
    if (selectedIndex < 0 || selectedIndex >= segmentViews.size()) {
      return;
    }
    View target = segmentViews.get(selectedIndex);
    if (!hasLaidOutIndicator || (slideAnimator == null || !slideAnimator.isRunning())) {
      indicatorLeft = target.getLeft();
      indicatorTop = target.getTop();
      indicatorRight = target.getRight();
      indicatorBottom = target.getBottom();
      hasLaidOutIndicator = true;
    } else if (animatingToIndex >= 0 && animatingToIndex < segmentViews.size()) {
      View animTarget = segmentViews.get(animatingToIndex);
      targetLeft = animTarget.getLeft();
      targetRight = animTarget.getRight();
      indicatorTop = animTarget.getTop();
      indicatorBottom = animTarget.getBottom();
    }
  }

  @Override
  protected void onDraw(@NonNull Canvas canvas) {
    super.onDraw(canvas);
    if (segments.isEmpty() || indicatorRight <= indicatorLeft || indicatorBottom <= indicatorTop) {
      return;
    }
    float maxRadius = getHeight() / 2f;
    float outerRadius = hasExplicitCornerRadius ? Math.min(cornerRadiusPx, maxRadius) : maxRadius;
    float innerMaxRadius = (indicatorBottom - indicatorTop) / 2f;
    float innerRadius = Math.min(innerMaxRadius, Math.max(0f, outerRadius - trackPaddingPx));
    indicatorRect.set(indicatorLeft, indicatorTop, indicatorRight, indicatorBottom);
    canvas.drawRoundRect(indicatorRect, innerRadius, innerRadius, indicatorPaint);
  }

  @Override
  protected void onDetachedFromWindow() {
    cancelSlideAnimator();
    if (selectedIndex >= 0 && selectedIndex < segmentViews.size()) {
      View target = segmentViews.get(selectedIndex);
      indicatorLeft = target.getLeft();
      indicatorTop = target.getTop();
      indicatorRight = target.getRight();
      indicatorBottom = target.getBottom();
    }
    slideProgress = 1f;
    animatingFromIndex = NO_SELECTION;
    animatingToIndex = NO_SELECTION;
    applyStaticSegmentStyles();
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.selectedIndex = selectedIndex;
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
    if (segments.isEmpty() && saved.selectedIndex >= 0) {
      pendingRestoredIndex = saved.selectedIndex;
    } else if (saved.selectedIndex >= 0 && saved.selectedIndex < segments.size()) {
      pendingRestoredIndex = NO_SELECTION;
      setSelectedIndex(saved.selectedIndex, false);
    }
  }

  /** Package-private test helpers for verifying indicator geometry and animation progression. */
  float getIndicatorLeft() {
    return indicatorLeft;
  }

  float getIndicatorRight() {
    return indicatorRight;
  }

  float getSlideProgress() {
    return slideProgress;
  }

  private void selectFromUser(int index) {
    if (!isEnabled()) {
      return;
    }
    setSelectedIndexInternal(index, true, true);
  }

  private void setSelectedIndexInternal(int index, boolean animate, boolean notifyListener) {
    if (index < 0 || index >= segments.size()) {
      throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + segments.size());
    }
    int previous = this.selectedIndex;
    boolean changed = previous != index;
    this.selectedIndex = index;
    pendingRestoredIndex = NO_SELECTION;

    for (int i = 0; i < segmentViews.size(); i++) {
      boolean isSelected = i == index;
      segmentViews.get(i).setSelected(isSelected);
      segmentViews.get(i).setTypeface(null, isSelected ? Typeface.BOLD : Typeface.NORMAL);
    }

    View target = segmentViews.get(index);
    boolean canAnimate =
        animate
            && changed
            && previous >= 0
            && hasLaidOutIndicator
            && target.getWidth() > 0
            && isAttachedToWindow()
            && RoundedViewHelper.areAnimatorsEnabled();

    if (!canAnimate) {
      cancelSlideAnimator();
      animatingFromIndex = NO_SELECTION;
      animatingToIndex = NO_SELECTION;
      slideProgress = 1f;
      if (target.getWidth() > 0) {
        indicatorLeft = target.getLeft();
        indicatorTop = target.getTop();
        indicatorRight = target.getRight();
        indicatorBottom = target.getBottom();
        hasLaidOutIndicator = true;
      }
      applyStaticSegmentStyles();
      invalidate();
    } else {
      startSlideAnimation(previous, index, target);
    }

    if (changed) {
      segmentViews.get(index).sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
      if (notifyListener && !broadcasting && segmentSelectedListener != null) {
        broadcasting = true;
        try {
          segmentSelectedListener.onSegmentSelected(index, segments.get(index));
        } finally {
          broadcasting = false;
        }
      }
    }
  }

  private void startSlideAnimation(int fromIndex, int toIndex, View targetView) {
    if (slideAnimator == null) {
      slideAnimator = new ValueAnimator();
      slideAnimator.setDuration(SLIDE_ANIMATION_MS);
      slideAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
      slideAnimator.addUpdateListener(
          anim -> {
            slideProgress = (Float) anim.getAnimatedValue();
            indicatorLeft = startLeft + (targetLeft - startLeft) * slideProgress;
            indicatorRight = startRight + (targetRight - startRight) * slideProgress;
            applyAnimatedSegmentColors();
            invalidate();
          });
      slideAnimator.addListener(
          new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
              animatingFromIndex = NO_SELECTION;
              animatingToIndex = NO_SELECTION;
              slideProgress = 1f;
              applyStaticSegmentStyles();
            }
          });
    } else {
      slideAnimator.cancel();
    }

    animatingFromIndex = fromIndex;
    animatingToIndex = toIndex;
    startLeft = indicatorLeft;
    startRight = indicatorRight;
    targetLeft = targetView.getLeft();
    targetRight = targetView.getRight();
    indicatorTop = targetView.getTop();
    indicatorBottom = targetView.getBottom();
    slideProgress = 0f;

    slideAnimator.setFloatValues(0f, 1f);
    slideAnimator.start();
  }

  private void cancelSlideAnimator() {
    if (slideAnimator != null) {
      slideAnimator.cancel();
    }
  }

  private void applyStaticSegmentStyles() {
    for (int i = 0; i < segmentViews.size(); i++) {
      boolean active = i == selectedIndex;
      segmentViews.get(i).setTextColor(active ? activeTextColor : inactiveTextColor);
    }
  }

  private void applyAnimatedSegmentColors() {
    for (int i = 0; i < segmentViews.size(); i++) {
      TextView child = segmentViews.get(i);
      if (i == animatingToIndex) {
        child.setTextColor(ColorUtils.blendARGB(inactiveTextColor, activeTextColor, slideProgress));
      } else if (i == animatingFromIndex) {
        child.setTextColor(ColorUtils.blendARGB(activeTextColor, inactiveTextColor, slideProgress));
      } else {
        child.setTextColor(inactiveTextColor);
      }
    }
  }

  private void updateIndicatorColors() {
    indicatorPaint.setColor(indicatorColor);
    activeTextColor =
        ColorUtils.calculateLuminance(indicatorColor) < 0.5 ? Color.WHITE : Color.BLACK;
  }

  private AppCompatTextView createSegmentView(String label, final int index) {
    Context context = getContext();
    AppCompatTextView view = new AppCompatTextView(context);
    view.setText(label);
    view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
    view.setGravity(Gravity.CENTER);
    view.setSingleLine(true);
    view.setEllipsize(TextUtils.TruncateAt.END);
    view.setMinimumHeight(segmentMinHeightPx);
    view.setPadding(segmentHPadPx, 0, segmentHPadPx, 0);
    view.setClickable(true);
    view.setFocusable(true);
    view.setTextColor(inactiveTextColor);
    ViewCompat.setAccessibilityDelegate(
        view,
        new AccessibilityDelegateCompat() {
          @Override
          public void onInitializeAccessibilityNodeInfo(
              @NonNull View host, @NonNull AccessibilityNodeInfoCompat info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            boolean isSelected = index == selectedIndex;
            info.setSelected(isSelected);
            info.setCollectionItemInfo(
                AccessibilityNodeInfoCompat.CollectionItemInfoCompat.obtain(
                    0, 1, index, 1, false, isSelected));
          }
        });
    return view;
  }

  private static final class SavedState extends BaseSavedState {
    int selectedIndex;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      selectedIndex = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(selectedIndex);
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
