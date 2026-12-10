package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.Objects;

/**
 * Non-blocking floating toast/banner overlay supporting top or bottom placement ({@link
 * Placement#TOP} / {@link Placement#BOTTOM}), {@code app:inpsIsTranslucent}, luminance-aware text
 * contrast, an optional action {@link RoundedButton}, swipe-to-dismiss gestures, and subtle 200ms
 * slide/fade entrance and auto-dismiss transitions.
 *
 * <pre>{@code
 * new RoundedBanner(context)
 *     .setMessage("Note saved")
 *     .setPlacement(RoundedBanner.Placement.TOP)
 *     .setTranslucent(true)
 *     .setAction("Undo", v -> undoSave())
 *     .showIn(activity);
 * }</pre>
 */
public class RoundedBanner extends LinearLayout {

  /** Screen-edge anchor position for {@link RoundedBanner}. */
  public enum Placement {
    /** Anchored near the top edge (slides down on entrance, up on dismiss). */
    TOP,
    /** Anchored near the bottom edge (slides up on entrance, down on dismiss). */
    BOTTOM
  }

  /** Listener invoked when a {@link RoundedBanner} finishes dismissing. */
  public interface OnDismissListener {
    /**
     * Called when the banner has been dismissed.
     *
     * @param banner the dismissed banner instance
     */
    void onDismiss(@NonNull RoundedBanner banner);
  }

  /** Default auto-dismiss delay in milliseconds. */
  public static final long DEFAULT_AUTO_DISMISS_MS = 3500L;

  /** Duration used when persistent banners should stay visible until dismissed manually. */
  public static final long DURATION_PERSISTENT = 0L;

  private static final long TRANSITION_DURATION_MS = 200L;
  private static final long SNAP_BACK_DURATION_MS = 180L;
  private static final float DEFAULT_CORNER_RADIUS_DP = 16f;
  private static final float SWIPE_DISMISS_FRACTION = 0.28f;
  private static final float SWIPE_VELOCITY_THRESHOLD_PX = 1000f;

  private static final int DRAG_NONE = 0;
  private static final int DRAG_HORIZONTAL = 1;
  private static final int DRAG_VERTICAL = 2;

  private final AppCompatTextView messageView;
  private final RoundedButton actionButton;
  private final int touchSlop;
  private final int horizontalMarginPx;
  private final int edgeMarginPx;
  private final Runnable autoDismissRunnable = this::dismiss;

  private Placement placement = Placement.TOP;
  private boolean translucent;
  private float cornerRadiusPx;
  private long autoDismissDurationMs = DEFAULT_AUTO_DISMISS_MS;
  private boolean swipeToDismissEnabled = true;

  private boolean showing;
  private boolean dismissing;
  private boolean attachedProgrammatically;

  private int dragAxis = DRAG_NONE;
  private float downRawX;
  private float downRawY;
  @Nullable private VelocityTracker velocityTracker;
  @Nullable private OnDismissListener dismissListener;

  /**
   * Programmatic constructor creating a floating {@link RoundedBanner}.
   *
   * @param context Android context
   */
  public RoundedBanner(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius}, {@code app:inpsIsTranslucent},
   * {@code app:inpsBannerPlacement}, and {@code android:text}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedBanner(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedBanner(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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
  public RoundedBanner(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setOrientation(HORIZONTAL);
    setGravity(Gravity.CENTER_VERTICAL);
    setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 52f)));
    setElevation(RoundedViewHelper.dp(context, 8f));
    setOutlineProvider(ViewOutlineProvider.BACKGROUND);
    setClipToOutline(true);
    setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);

    int hPadStart = Math.round(RoundedViewHelper.dp(context, 16f));
    int hPadEnd = Math.round(RoundedViewHelper.dp(context, 12f));
    int vPad = Math.round(RoundedViewHelper.dp(context, 10f));
    setPaddingRelative(hPadStart, vPad, hPadEnd, vPad);

    touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    horizontalMarginPx = Math.round(RoundedViewHelper.dp(context, 16f));
    edgeMarginPx = Math.round(RoundedViewHelper.dp(context, 12f));
    cornerRadiusPx = RoundedViewHelper.dp(context, DEFAULT_CORNER_RADIUS_DP);

    messageView = new AppCompatTextView(context);
    messageView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
    messageView.setMaxLines(3);
    messageView.setEllipsize(TextUtils.TruncateAt.END);
    messageView.setLineSpacing(RoundedViewHelper.dp(context, 2f), 1f);
    LayoutParams msgParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
    addView(messageView, msgParams);

    actionButton = new RoundedButton(context);
    actionButton.setAllCaps(false);
    actionButton.setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 48f)));
    actionButton.setMinimumWidth(Math.round(RoundedViewHelper.dp(context, 48f)));
    int btnHPad = Math.round(RoundedViewHelper.dp(context, 12f));
    int btnVPad = Math.round(RoundedViewHelper.dp(context, 8f));
    actionButton.setPaddingRelative(btnHPad, btnVPad, btnHPad, btnVPad);
    actionButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
    actionButton.setVisibility(View.GONE);
    LayoutParams btnParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    btnParams.setMarginStart(Math.round(RoundedViewHelper.dp(context, 12f)));
    addView(actionButton, btnParams);

    if (attrs != null) {
      TypedArray std =
          context.obtainStyledAttributes(
              attrs, new int[] {android.R.attr.text}, defStyleAttr, defStyleRes);
      try {
        CharSequence xmlText = std.getText(0);
        if (xmlText != null) {
          messageView.setText(xmlText);
        }
      } finally {
        std.recycle();
      }

      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsRoundedBanner, defStyleAttr, defStyleRes);
      try {
        translucent = custom.getBoolean(R.styleable.InpsRoundedBanner_inpsIsTranslucent, false);
        cornerRadiusPx =
            Math.max(
                0f,
                custom.getDimension(
                    R.styleable.InpsRoundedBanner_inpsCornerRadius, cornerRadiusPx));
        Placement[] values = Placement.values();
        int idx =
            custom.getInt(
                R.styleable.InpsRoundedBanner_inpsBannerPlacement, Placement.TOP.ordinal());
        placement = values[Math.max(0, Math.min(idx, values.length - 1))];
      } finally {
        custom.recycle();
      }
    }

    applySurfaceStyling();
    installEdgeInsetsListener();
  }

  /**
   * Sets the banner message text.
   *
   * @param message message text to display
   * @return this banner for chaining
   */
  public RoundedBanner setMessage(@Nullable CharSequence message) {
    messageView.setText(message);
    return this;
  }

  /**
   * Sets the banner message from a string resource.
   *
   * @param resId string resource identifier
   * @return this banner for chaining
   */
  public RoundedBanner setMessage(@StringRes int resId) {
    return setMessage(getContext().getString(resId));
  }

  /**
   * Returns the current banner message text.
   *
   * @return message {@link CharSequence}
   */
  public CharSequence getMessage() {
    return messageView.getText();
  }

  /**
   * Configures an optional action {@link RoundedButton}; passing {@code null} or empty hides it.
   *
   * @param text action button caption, or {@code null} to hide
   * @param listener click listener invoked when the action button is tapped
   * @return this banner for chaining
   */
  public RoundedBanner setAction(@Nullable CharSequence text, @Nullable OnClickListener listener) {
    if (text == null || text.length() == 0) {
      actionButton.setText(null);
      actionButton.setOnClickListener(null);
      actionButton.setVisibility(View.GONE);
    } else {
      actionButton.setText(text);
      actionButton.setOnClickListener(listener);
      actionButton.setVisibility(View.VISIBLE);
    }
    return this;
  }

  /**
   * Sets top or bottom placement for the banner overlay.
   *
   * @param placement {@link Placement#TOP} or {@link Placement#BOTTOM}
   * @return this banner for chaining
   */
  public RoundedBanner setPlacement(@NonNull Placement placement) {
    this.placement = Objects.requireNonNull(placement, "placement");
    updateOverlayLayoutParamsGravity();
    ViewCompat.requestApplyInsets(this);
    return this;
  }

  /**
   * Returns the configured placement edge.
   *
   * @return active {@link Placement}
   */
  @NonNull
  public Placement getPlacement() {
    return placement;
  }

  /**
   * Toggles translucent tinted surface styling with luminance-aware foreground contrast.
   *
   * @param translucent {@code true} for translucent surface styling, {@code false} for solid
   *     primary
   * @return this banner for chaining
   */
  public RoundedBanner setTranslucent(boolean translucent) {
    this.translucent = translucent;
    applySurfaceStyling();
    return this;
  }

  /**
   * Returns whether translucent surface styling is active.
   *
   * @return {@code true} if translucent
   */
  public boolean isTranslucent() {
    return translucent;
  }

  /**
   * Updates the corner radius of the banner surface in dp.
   *
   * @param dp corner radius in density-independent pixels
   * @return this banner for chaining
   */
  public RoundedBanner setCornerRadiusDp(float dp) {
    cornerRadiusPx = Math.max(0f, RoundedViewHelper.dp(getContext(), dp));
    applySurfaceStyling();
    invalidateOutline();
    return this;
  }

  /**
   * Configures how long the banner remains visible before auto-dismissing. Pass {@link
   * #DURATION_PERSISTENT} ({@code <= 0}) to keep it visible until dismissed manually or swiped.
   *
   * @param durationMs auto-dismiss delay in milliseconds
   * @return this banner for chaining
   */
  public RoundedBanner setAutoDismissDurationMs(long durationMs) {
    this.autoDismissDurationMs = Math.max(0L, durationMs);
    if (showing && !dismissing) {
      scheduleAutoDismiss();
    }
    return this;
  }

  /**
   * Returns the configured auto-dismiss delay in milliseconds ({@code 0} when persistent).
   *
   * @return auto-dismiss duration in ms
   */
  public long getAutoDismissDurationMs() {
    return autoDismissDurationMs;
  }

  /**
   * Enables or disables swipe-to-dismiss gestures on the banner.
   *
   * @param enabled {@code true} to allow horizontal or edge-ward swipe dismissal
   * @return this banner for chaining
   */
  public RoundedBanner setSwipeToDismissEnabled(boolean enabled) {
    this.swipeToDismissEnabled = enabled;
    return this;
  }

  /**
   * Returns whether swipe-to-dismiss gestures are enabled.
   *
   * @return {@code true} if swipe-to-dismiss is active
   */
  public boolean isSwipeToDismissEnabled() {
    return swipeToDismissEnabled;
  }

  /**
   * Registers a callback invoked when the banner finishes dismissing.
   *
   * @param listener dismiss callback, or {@code null} to remove
   * @return this banner for chaining
   */
  public RoundedBanner setOnDismissListener(@Nullable OnDismissListener listener) {
    this.dismissListener = listener;
    return this;
  }

  /**
   * Returns the internal message {@link TextView}.
   *
   * @return message text view
   */
  @NonNull
  public TextView getMessageView() {
    return messageView;
  }

  /**
   * Returns the optional action {@link RoundedButton}.
   *
   * @return action button view
   */
  @NonNull
  public RoundedButton getActionButton() {
    return actionButton;
  }

  /**
   * Attaches the banner non-blockingly to {@code activity}'s content root and displays it.
   *
   * @param activity host activity
   */
  public void showIn(@NonNull Activity activity) {
    Objects.requireNonNull(activity, "activity");
    ViewGroup contentRoot = activity.findViewById(android.R.id.content);
    if (contentRoot != null) {
      showIn(contentRoot);
    }
  }

  /**
   * Attaches the banner non-blockingly as an overlay child of {@code container} and displays it.
   *
   * @param container host {@link ViewGroup} (typically a {@link FrameLayout})
   */
  public void showIn(@NonNull ViewGroup container) {
    Objects.requireNonNull(container, "container");
    if (getParent() != container) {
      if (getParent() instanceof ViewGroup) {
        ((ViewGroup) getParent()).removeView(this);
      }
      attachedProgrammatically = true;
      container.addView(this, buildOverlayLayoutParams(container));
      ViewCompat.requestApplyInsets(this);
    }
    show();
  }

  /**
   * Displays the banner with a subtle 200ms slide and fade entrance. If unparented and backed by an
   * {@link Activity} context, automatically overlays {@code android.R.id.content}.
   */
  public void show() {
    if (getParent() == null) {
      Activity host = findActivity(getContext());
      if (host != null) {
        showIn(host);
        return;
      }
    }

    removeCallbacks(autoDismissRunnable);
    dismissing = false;
    showing = true;
    animate().cancel();
    setTranslationX(0f);
    setVisibility(View.VISIBLE);

    if (!isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      setTranslationY(0f);
      setAlpha(1f);
      scheduleAutoDismiss();
      return;
    }

    if (getHeight() > 0) {
      startEnterAnimation();
    } else {
      setAlpha(0f);
      post(
          () -> {
            if (showing && !dismissing && isAttachedToWindow()) {
              startEnterAnimation();
            } else if (showing && !dismissing) {
              setTranslationY(0f);
              setAlpha(1f);
            }
          });
    }
    scheduleAutoDismiss();
  }

  /**
   * Returns whether the banner is currently showing.
   *
   * @return {@code true} if visible and not dismissed
   */
  public boolean isShowing() {
    return showing && getVisibility() == View.VISIBLE;
  }

  /** Dismisses the banner with a subtle 200ms slide/fade exit transition. */
  public void dismiss() {
    if (!showing || dismissing) {
      return;
    }
    removeCallbacks(autoDismissRunnable);
    if (!isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled() || getHeight() <= 0) {
      dismissImmediately();
      return;
    }
    float targetY = getHiddenTranslationY();
    dismissWithAnimation(0f, targetY);
  }

  /** Dismisses immediately without animating, detaching if attached programmatically. */
  public void dismissImmediately() {
    removeCallbacks(autoDismissRunnable);
    animate().cancel();
    RoundedViewHelper.clearViewAnimation(actionButton);
    recycleVelocityTracker();
    finishDismiss();
  }

  @Override
  public boolean onInterceptTouchEvent(MotionEvent ev) {
    if (!swipeToDismissEnabled || !showing || dismissing) {
      return false;
    }
    switch (ev.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        dragAxis = DRAG_NONE;
        downRawX = ev.getRawX();
        downRawY = ev.getRawY();
        removeCallbacks(autoDismissRunnable);
        initTracker(ev);
        return false;

      case MotionEvent.ACTION_MOVE:
        float dx = ev.getRawX() - downRawX;
        float dy = ev.getRawY() - downRawY;
        if (Math.abs(dx) > touchSlop && Math.abs(dx) >= Math.abs(dy)) {
          dragAxis = DRAG_HORIZONTAL;
          animate().cancel();
          return true;
        }
        boolean edgeWardVertical =
            (placement == Placement.TOP && dy < -touchSlop)
                || (placement == Placement.BOTTOM && dy > touchSlop);
        if (edgeWardVertical && Math.abs(dy) > Math.abs(dx)) {
          dragAxis = DRAG_VERTICAL;
          animate().cancel();
          return true;
        }
        return false;

      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        if (dragAxis == DRAG_NONE && showing && !dismissing) {
          scheduleAutoDismiss();
        }
        recycleVelocityTracker();
        return false;

      default:
        return false;
    }
  }

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (!swipeToDismissEnabled || !showing || dismissing) {
      return super.onTouchEvent(event);
    }
    switch (event.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        dragAxis = DRAG_NONE;
        downRawX = event.getRawX();
        downRawY = event.getRawY();
        removeCallbacks(autoDismissRunnable);
        initTracker(event);
        return true;

      case MotionEvent.ACTION_MOVE:
        if (velocityTracker != null) {
          velocityTracker.addMovement(event);
        }
        float dx = event.getRawX() - downRawX;
        float dy = event.getRawY() - downRawY;
        if (dragAxis == DRAG_NONE) {
          if (Math.abs(dx) > touchSlop && Math.abs(dx) >= Math.abs(dy)) {
            dragAxis = DRAG_HORIZONTAL;
          } else if ((placement == Placement.TOP && dy < -touchSlop)
              || (placement == Placement.BOTTOM && dy > touchSlop)) {
            dragAxis = DRAG_VERTICAL;
          }
        }
        if (dragAxis == DRAG_HORIZONTAL) {
          setTranslationX(dx);
          float fraction = getWidth() > 0 ? Math.min(1f, Math.abs(dx) / getWidth()) : 0f;
          setAlpha(1f - 0.6f * fraction);
        } else if (dragAxis == DRAG_VERTICAL) {
          float clampedY = placement == Placement.TOP ? Math.min(0f, dy) : Math.max(0f, dy);
          setTranslationY(clampedY);
          float fraction = getHeight() > 0 ? Math.min(1f, Math.abs(clampedY) / getHeight()) : 0f;
          setAlpha(1f - 0.6f * fraction);
        }
        return true;

      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        float velX = 0f;
        float velY = 0f;
        if (velocityTracker != null) {
          velocityTracker.addMovement(event);
          velocityTracker.computeCurrentVelocity(1000);
          velX = velocityTracker.getXVelocity();
          velY = velocityTracker.getYVelocity();
          recycleVelocityTracker();
        }
        if (dragAxis == DRAG_HORIZONTAL) {
          boolean pastDist =
              getWidth() > 0 && Math.abs(getTranslationX()) > getWidth() * SWIPE_DISMISS_FRACTION;
          boolean pastVel = Math.abs(velX) > SWIPE_VELOCITY_THRESHOLD_PX;
          if (pastDist || pastVel) {
            float dir =
                getTranslationX() != 0f ? Math.signum(getTranslationX()) : Math.signum(velX);
            if (dir == 0f) dir = 1f;
            float exitX = dir * Math.max(getWidth(), RoundedViewHelper.dp(getContext(), 240f));
            dismissWithAnimation(exitX, 0f);
          } else {
            snapBackAfterDrag();
          }
        } else if (dragAxis == DRAG_VERTICAL) {
          boolean pastDist =
              getHeight() > 0 && Math.abs(getTranslationY()) > getHeight() * SWIPE_DISMISS_FRACTION;
          boolean edgeVel =
              (placement == Placement.TOP && velY < -SWIPE_VELOCITY_THRESHOLD_PX)
                  || (placement == Placement.BOTTOM && velY > SWIPE_VELOCITY_THRESHOLD_PX);
          if (pastDist || edgeVel) {
            dismissWithAnimation(0f, getHiddenTranslationY());
          } else {
            snapBackAfterDrag();
          }
        } else {
          performClick();
          scheduleAutoDismiss();
        }
        dragAxis = DRAG_NONE;
        return true;

      default:
        return super.onTouchEvent(event);
    }
  }

  @Override
  public boolean performClick() {
    return super.performClick();
  }

  @Override
  protected void onDetachedFromWindow() {
    removeCallbacks(autoDismissRunnable);
    animate().cancel();
    RoundedViewHelper.clearViewAnimation(actionButton);
    recycleVelocityTracker();
    setTranslationX(0f);
    setTranslationY(0f);
    setAlpha(1f);
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.translucent = translucent;
    state.placementOrdinal = placement.ordinal();
    state.showing = showing;
    state.autoDismissDurationMs = autoDismissDurationMs;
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
    translucent = saved.translucent;
    Placement[] values = Placement.values();
    placement = values[Math.max(0, Math.min(saved.placementOrdinal, values.length - 1))];
    autoDismissDurationMs = saved.autoDismissDurationMs;
    applySurfaceStyling();
    showing = saved.showing;
    setVisibility(showing ? View.VISIBLE : View.GONE);
    if (showing) {
      scheduleAutoDismiss();
    }
  }

  private void startEnterAnimation() {
    setTranslationY(getHiddenTranslationY());
    setAlpha(0f);
    animate()
        .translationY(0f)
        .alpha(1f)
        .setDuration(TRANSITION_DURATION_MS)
        .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
        .start();
  }

  private void dismissWithAnimation(float targetX, float targetY) {
    dismissing = true;
    removeCallbacks(autoDismissRunnable);
    animate().cancel();
    animate()
        .translationX(targetX)
        .translationY(targetY)
        .alpha(0f)
        .setDuration(TRANSITION_DURATION_MS)
        .setInterpolator(RoundedViewHelper.GENTLE_INTERPOLATOR)
        .withEndAction(this::finishDismiss)
        .start();
  }

  private void snapBackAfterDrag() {
    if (!isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      setTranslationX(0f);
      setTranslationY(0f);
      setAlpha(1f);
    } else {
      animate()
          .translationX(0f)
          .translationY(0f)
          .alpha(1f)
          .setDuration(SNAP_BACK_DURATION_MS)
          .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
          .start();
    }
    scheduleAutoDismiss();
  }

  private void finishDismiss() {
    boolean wasShowing = showing;
    showing = false;
    dismissing = false;
    setTranslationX(0f);
    setTranslationY(0f);
    setAlpha(1f);
    setVisibility(View.GONE);
    if (attachedProgrammatically && getParent() instanceof ViewGroup) {
      attachedProgrammatically = false;
      ((ViewGroup) getParent()).removeView(this);
    }
    if (wasShowing && dismissListener != null) {
      dismissListener.onDismiss(this);
    }
  }

  private void scheduleAutoDismiss() {
    removeCallbacks(autoDismissRunnable);
    if (autoDismissDurationMs > 0L) {
      postDelayed(autoDismissRunnable, autoDismissDurationMs);
    }
  }

  private float getHiddenTranslationY() {
    float distance =
        getHeight() > 0 ? getHeight() + edgeMarginPx : RoundedViewHelper.dp(getContext(), 64f);
    return placement == Placement.TOP ? -distance : distance;
  }

  private void applySurfaceStyling() {
    Context context = getContext();
    int primaryColor =
        RoundedViewHelper.resolveThemeColor(
            context, androidx.appcompat.R.attr.colorPrimary, Color.rgb(29, 78, 216));
    int surfaceBg =
        RoundedViewHelper.resolveThemeColor(context, android.R.attr.colorBackground, Color.WHITE);

    GradientDrawable bg = new GradientDrawable();
    bg.setCornerRadius(cornerRadiusPx);

    int effectiveOpaqueBg;
    if (translucent) {
      effectiveOpaqueBg =
          ColorUtils.compositeColors(ColorUtils.setAlphaComponent(primaryColor, 36), surfaceBg);
      bg.setColor(ColorUtils.setAlphaComponent(effectiveOpaqueBg, 232));
      int strokePx = Math.max(1, Math.round(RoundedViewHelper.dp(context, 1f)));
      bg.setStroke(strokePx, ColorUtils.setAlphaComponent(primaryColor, 72));
    } else {
      effectiveOpaqueBg = primaryColor;
      bg.setColor(primaryColor);
    }
    setBackground(bg);

    boolean isDarkSurface = ColorUtils.calculateLuminance(effectiveOpaqueBg) < 0.5;
    int contrastText = isDarkSurface ? Color.WHITE : Color.BLACK;
    messageView.setTextColor(contrastText);

    styleActionButton(isDarkSurface, contrastText);
  }

  private void styleActionButton(boolean isDarkBanner, int contrastText) {
    float buttonRadius = RoundedViewHelper.dp(getContext(), 12f);
    if (translucent) {
      GradientDrawable pill = RoundedViewHelper.createBackground(getContext(), false, buttonRadius);
      ColorStateList fill = pill.getColor();
      int fillColor = fill != null ? fill.getDefaultColor() : Color.BLACK;
      boolean isDarkBtn = ColorUtils.calculateLuminance(fillColor) < 0.5;
      int ripple = isDarkBtn ? Color.argb(64, 255, 255, 255) : Color.argb(31, 0, 0, 0);
      GradientDrawable mask =
          (GradientDrawable) Objects.requireNonNull(pill.getConstantState()).newDrawable().mutate();
      actionButton.setBackground(new RippleDrawable(ColorStateList.valueOf(ripple), pill, mask));
      actionButton.setTextColor(isDarkBtn ? Color.WHITE : Color.BLACK);
    } else {
      GradientDrawable translucentBtn = new GradientDrawable();
      translucentBtn.setCornerRadius(buttonRadius);
      translucentBtn.setColor(ColorUtils.setAlphaComponent(contrastText, 38));
      int ripple = isDarkBanner ? Color.argb(64, 255, 255, 255) : Color.argb(36, 0, 0, 0);
      GradientDrawable mask = new GradientDrawable();
      mask.setColor(Color.WHITE);
      mask.setCornerRadius(buttonRadius);
      actionButton.setBackground(
          new RippleDrawable(ColorStateList.valueOf(ripple), translucentBtn, mask));
      actionButton.setTextColor(contrastText);
    }
  }

  private ViewGroup.LayoutParams buildOverlayLayoutParams(ViewGroup container) {
    int gravity =
        (placement == Placement.TOP ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
    if (container instanceof FrameLayout) {
      FrameLayout.LayoutParams lp =
          new FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, gravity);
      lp.setMargins(horizontalMarginPx, edgeMarginPx, horizontalMarginPx, edgeMarginPx);
      return lp;
    }
    MarginLayoutParams lp =
        new MarginLayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.setMargins(horizontalMarginPx, edgeMarginPx, horizontalMarginPx, edgeMarginPx);
    return lp;
  }

  private void updateOverlayLayoutParamsGravity() {
    ViewGroup.LayoutParams lp = getLayoutParams();
    if (lp instanceof FrameLayout.LayoutParams) {
      FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) lp;
      flp.gravity =
          (placement == Placement.TOP ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL;
      setLayoutParams(flp);
    }
  }

  private void installEdgeInsetsListener() {
    ViewCompat.setOnApplyWindowInsetsListener(
        this,
        (v, insets) -> {
          if (!attachedProgrammatically) {
            return insets;
          }
          ViewGroup.LayoutParams rawLp = v.getLayoutParams();
          if (rawLp instanceof MarginLayoutParams) {
            MarginLayoutParams mlp = (MarginLayoutParams) rawLp;
            Insets topInsets =
                insets.getInsets(
                    WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
            Insets bottomInsets =
                insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.ime());
            int newTop = placement == Placement.TOP ? edgeMarginPx + topInsets.top : edgeMarginPx;
            int newBottom =
                placement == Placement.BOTTOM ? edgeMarginPx + bottomInsets.bottom : edgeMarginPx;
            if (mlp.topMargin != newTop || mlp.bottomMargin != newBottom) {
              mlp.topMargin = newTop;
              mlp.bottomMargin = newBottom;
              v.setLayoutParams(mlp);
            }
          }
          return insets;
        });
  }

  private void initTracker(MotionEvent event) {
    recycleVelocityTracker();
    velocityTracker = VelocityTracker.obtain();
    velocityTracker.addMovement(event);
  }

  private void recycleVelocityTracker() {
    if (velocityTracker != null) {
      velocityTracker.recycle();
      velocityTracker = null;
    }
  }

  @Nullable
  private static Activity findActivity(@Nullable Context context) {
    Context current = context;
    while (current instanceof ContextWrapper) {
      if (current instanceof Activity) {
        return (Activity) current;
      }
      current = ((ContextWrapper) current).getBaseContext();
    }
    return null;
  }

  private static final class SavedState extends BaseSavedState {
    boolean translucent;
    int placementOrdinal;
    boolean showing;
    long autoDismissDurationMs;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      translucent = in.readInt() == 1;
      placementOrdinal = in.readInt();
      showing = in.readInt() == 1;
      autoDismissDurationMs = in.readLong();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(translucent ? 1 : 0);
      out.writeInt(placementOrdinal);
      out.writeInt(showing ? 1 : 0);
      out.writeLong(autoDismissDurationMs);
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
