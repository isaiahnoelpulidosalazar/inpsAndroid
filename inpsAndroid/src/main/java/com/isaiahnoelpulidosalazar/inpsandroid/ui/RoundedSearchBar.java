package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Composite search input built around {@link RoundedEditText} with a leading search icon, an
 * animated trailing clear button (fade/scale in/out over 150ms when text is non-empty), and a
 * configurable debounce listener with built-in {@link SimpleList} filtering support.
 *
 * <pre>{@code
 * RoundedSearchBar searchBar = findViewById(R.id.search_bar);
 * searchBar.setDebounceDelayMs(200L);
 * searchBar.attachSimpleList(list, Arrays.asList("Alpha", "Beta", "Gamma"));
 * searchBar.setOnQueryChangeListener(query -> filterData(query));
 * }</pre>
 */
public class RoundedSearchBar extends FrameLayout {

  /** Callback invoked when the debounced search query changes. */
  public interface OnQueryChangeListener {
    /**
     * Called with the trimmed/raw current search text after the configured debounce delay.
     *
     * @param query current query string (never {@code null})
     */
    void onQueryChanged(@NonNull String query);
  }

  /** Callback invoked when the user presses the IME search/done action on the keyboard. */
  public interface OnQuerySubmitListener {
    /**
     * Called immediately when search is submitted from the keyboard.
     *
     * @param query current query string (never {@code null})
     */
    void onQuerySubmitted(@NonNull String query);
  }

  /** Default debounce interval in milliseconds before query changes are dispatched. */
  public static final long DEFAULT_DEBOUNCE_MS = 250L;

  private static final long CLEAR_ANIMATION_MS = 150L;
  private static final float CLEAR_HIDDEN_SCALE = 0.75f;

  private final RoundedEditText editText;
  private final ImageView searchIconView;
  private final ImageButton clearButton;
  private final Handler debounceHandler = new Handler(Looper.getMainLooper());
  private final List<String> filterSourceItems = new ArrayList<>();
  private final Runnable debounceRunnable = this::dispatchCurrentQuery;

  private long debounceDelayMs = DEFAULT_DEBOUNCE_MS;
  private boolean clearButtonVisible;
  private boolean suppressCallbacks;

  @Nullable private OnQueryChangeListener queryChangeListener;
  @Nullable private OnQuerySubmitListener querySubmitListener;
  @Nullable private SimpleList attachedSimpleList;

  /**
   * Programmatic constructor creating a pill-shaped {@link RoundedSearchBar}.
   *
   * @param context Android context
   */
  public RoundedSearchBar(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius}, {@code app:inpsDebounceMs}, and
   * {@code android:hint}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedSearchBar(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedSearchBar(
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
  public RoundedSearchBar(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);

    int minHeightPx = Math.round(RoundedViewHelper.dp(context, 48f));
    int startPad = Math.round(RoundedViewHelper.dp(context, 44f));
    int endPad = Math.round(RoundedViewHelper.dp(context, 48f));
    int vPad = Math.round(RoundedViewHelper.dp(context, 12f));

    int textPrimary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int textSecondary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorSecondary, Color.rgb(100, 116, 139));

    editText = new RoundedEditText(context);
    editText.setSaveEnabled(false);
    editText.setMinimumHeight(minHeightPx);
    editText.setPaddingRelative(startPad, vPad, endPad, vPad);
    editText.setSingleLine(true);
    editText.setEllipsize(TextUtils.TruncateAt.END);
    editText.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    editText.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    editText.setTextColor(textPrimary);
    editText.setHintTextColor(textSecondary);
    editText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
    addView(editText, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

    searchIconView = new ImageView(context);
    searchIconView.setImageResource(R.drawable.inps_ic_search);
    ImageViewCompat.setImageTintList(searchIconView, ColorStateList.valueOf(textSecondary));
    searchIconView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    int searchIconSize = Math.round(RoundedViewHelper.dp(context, 20f));
    LayoutParams searchIconParams =
        new LayoutParams(searchIconSize, searchIconSize, Gravity.START | Gravity.CENTER_VERTICAL);
    searchIconParams.setMarginStart(Math.round(RoundedViewHelper.dp(context, 14f)));
    addView(searchIconView, searchIconParams);

    clearButton = new ImageButton(context);
    clearButton.setImageResource(R.drawable.inps_ic_close);
    ImageViewCompat.setImageTintList(clearButton, ColorStateList.valueOf(textSecondary));
    clearButton.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    int iconPad = Math.round(RoundedViewHelper.dp(context, 14f));
    clearButton.setPadding(iconPad, iconPad, iconPad, iconPad);
    clearButton.setContentDescription(context.getString(R.string.inps_search_clear));
    applyBorderlessRipple(context, clearButton);
    clearButton.setVisibility(View.GONE);
    clearButton.setAlpha(0f);
    clearButton.setScaleX(CLEAR_HIDDEN_SCALE);
    clearButton.setScaleY(CLEAR_HIDDEN_SCALE);
    clearButton.setOnClickListener(
        v -> {
          editText.setText("");
          flushQueryNow();
        });
    addView(
        clearButton,
        new LayoutParams(minHeightPx, minHeightPx, Gravity.END | Gravity.CENTER_VERTICAL));

    CharSequence initialHint = context.getString(R.string.inps_search_default_hint);
    if (attrs != null) {
      TypedArray std =
          context.obtainStyledAttributes(
              attrs, new int[] {android.R.attr.hint}, defStyleAttr, defStyleRes);
      try {
        CharSequence xmlHint = std.getText(0);
        if (xmlHint != null) {
          initialHint = xmlHint;
        }
      } finally {
        std.recycle();
      }

      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsRoundedSearchBar, defStyleAttr, defStyleRes);
      try {
        if (custom.hasValue(R.styleable.InpsRoundedSearchBar_inpsCornerRadius)) {
          float radiusPx =
              custom.getDimension(R.styleable.InpsRoundedSearchBar_inpsCornerRadius, 0f);
          float radiusDp = radiusPx / context.getResources().getDisplayMetrics().density;
          editText.setCornerRadiusDp(radiusDp);
        }
        int debounceInt =
            custom.getInt(
                R.styleable.InpsRoundedSearchBar_inpsDebounceMs, (int) DEFAULT_DEBOUNCE_MS);
        debounceDelayMs = Math.max(0L, debounceInt);
      } finally {
        custom.recycle();
      }
    }
    editText.setHint(initialHint);

    editText.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            boolean hasText = s != null && s.length() > 0;
            updateClearButtonVisibility(hasText, true);
            if (!suppressCallbacks) {
              scheduleDebouncedQuery();
            }
          }
        });

    editText.setOnEditorActionListener(
        (v, actionId, event) -> {
          if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
            flushQueryNow();
            if (querySubmitListener != null) {
              querySubmitListener.onQuerySubmitted(getQuery());
            }
            return true;
          }
          return false;
        });
  }

  /**
   * Sets the search text programmatically and optionally fires debounce/filter notifications.
   *
   * @param query text to place in the search bar, or {@code null} to clear
   */
  public void setQuery(@Nullable CharSequence query) {
    setQuery(query, true);
  }

  /**
   * Sets the search text programmatically.
   *
   * @param query text to place in the search bar, or {@code null} to clear
   * @param notify {@code true} to trigger debounce/filter updates, {@code false} to set silently
   */
  public void setQuery(@Nullable CharSequence query, boolean notify) {
    debounceHandler.removeCallbacks(debounceRunnable);
    suppressCallbacks = !notify;
    try {
      editText.setText(query != null ? query : "");
      if (editText.getText() != null) {
        editText.setSelection(editText.getText().length());
      }
    } finally {
      suppressCallbacks = false;
    }
    updateClearButtonVisibility(!TextUtils.isEmpty(query), false);
    if (notify && debounceDelayMs <= 0L) {
      dispatchCurrentQuery();
    }
  }

  /**
   * Returns the current search text (never {@code null}).
   *
   * @return current search string
   */
  @NonNull
  public String getQuery() {
    Editable editable = editText.getText();
    return editable != null ? editable.toString() : "";
  }

  /**
   * Sets the placeholder hint shown when the search input is empty.
   *
   * @param hint hint text
   */
  public void setHint(@Nullable CharSequence hint) {
    editText.setHint(hint);
  }

  /**
   * Sets the placeholder hint from a string resource.
   *
   * @param resId string resource identifier
   */
  public void setHint(@StringRes int resId) {
    setHint(getContext().getString(resId));
  }

  /**
   * Returns the current placeholder hint.
   *
   * @return hint {@link CharSequence}, or {@code null}
   */
  @Nullable
  public CharSequence getHint() {
    return editText.getHint();
  }

  /**
   * Updates the corner radius of the inner {@link RoundedEditText} in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    editText.setCornerRadiusDp(dp);
  }

  /**
   * Configures the debounce interval in milliseconds before query changes notify listeners or
   * filter an attached {@link SimpleList}. Pass {@code 0} for immediate updates.
   *
   * @param delayMs debounce interval in milliseconds (clamped to {@code >= 0})
   */
  public void setDebounceDelayMs(long delayMs) {
    this.debounceDelayMs = Math.max(0L, delayMs);
  }

  /**
   * Returns the configured debounce interval in milliseconds.
   *
   * @return debounce delay in ms
   */
  public long getDebounceDelayMs() {
    return debounceDelayMs;
  }

  /**
   * Registers a debounced query change callback.
   *
   * @param listener query change listener, or {@code null} to remove
   */
  public void setOnQueryChangeListener(@Nullable OnQueryChangeListener listener) {
    this.queryChangeListener = listener;
  }

  /**
   * Registers an IME search/submit callback.
   *
   * @param listener query submit listener, or {@code null} to remove
   */
  public void setOnQuerySubmitListener(@Nullable OnQuerySubmitListener listener) {
    this.querySubmitListener = listener;
  }

  /**
   * Attaches a {@link SimpleList} for automatic case-insensitive filtering using its current items
   * as the filterable dataset, or detaches when passed {@code null}.
   *
   * @param list target {@link SimpleList}, or {@code null} to detach
   */
  public void attachSimpleList(@Nullable SimpleList list) {
    if (list == null) {
      this.attachedSimpleList = null;
      this.filterSourceItems.clear();
      return;
    }
    attachSimpleList(list, list.getItems());
  }

  /**
   * Attaches a {@link SimpleList} and snapshots {@code sourceItems} as the full filterable dataset.
   *
   * @param list target {@link SimpleList}
   * @param sourceItems master list of items to filter
   */
  public void attachSimpleList(@NonNull SimpleList list, @NonNull Collection<String> sourceItems) {
    this.attachedSimpleList = list;
    setFilterSourceItems(sourceItems);
  }

  /**
   * Replaces the backing dataset used when filtering an attached {@link SimpleList} and applies the
   * current query immediately.
   *
   * @param sourceItems updated master list of items
   */
  public void setFilterSourceItems(@NonNull Collection<String> sourceItems) {
    filterSourceItems.clear();
    filterSourceItems.addAll(sourceItems);
    applyFilterToAttachedList(getQuery());
  }

  /**
   * Returns an unmodifiable snapshot of the backing items used for {@link SimpleList} filtering.
   *
   * @return read-only master item list
   */
  @NonNull
  public List<String> getFilterSourceItems() {
    return Collections.unmodifiableList(filterSourceItems);
  }

  /**
   * Returns the internal {@link RoundedEditText} view.
   *
   * @return internal search input view
   */
  @NonNull
  public RoundedEditText getEditText() {
    return editText;
  }

  /**
   * Returns the leading magnifying-glass {@link ImageView}.
   *
   * @return search icon view
   */
  @NonNull
  public ImageView getSearchIconView() {
    return searchIconView;
  }

  /**
   * Returns the trailing animated clear {@link ImageButton}.
   *
   * @return clear button view
   */
  @NonNull
  public ImageButton getClearButton() {
    return clearButton;
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    editText.setEnabled(enabled);
    clearButton.setEnabled(enabled);
    float alpha = enabled ? 1f : 0.45f;
    searchIconView.setAlpha(alpha);
  }

  @Override
  protected void onDetachedFromWindow() {
    debounceHandler.removeCallbacks(debounceRunnable);
    clearButton.animate().cancel();
    clearButton.setVisibility(clearButtonVisible ? View.VISIBLE : View.GONE);
    clearButton.setAlpha(clearButtonVisible ? 1f : 0f);
    float scale = clearButtonVisible ? 1f : CLEAR_HIDDEN_SCALE;
    clearButton.setScaleX(scale);
    clearButton.setScaleY(scale);
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.query = getQuery();
    state.debounceDelayMs = debounceDelayMs;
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
    debounceDelayMs = Math.max(0L, saved.debounceDelayMs);
    setQuery(saved.query, false);
  }

  private void scheduleDebouncedQuery() {
    debounceHandler.removeCallbacks(debounceRunnable);
    if (debounceDelayMs <= 0L) {
      dispatchCurrentQuery();
    } else {
      debounceHandler.postDelayed(debounceRunnable, debounceDelayMs);
    }
  }

  private void flushQueryNow() {
    debounceHandler.removeCallbacks(debounceRunnable);
    dispatchCurrentQuery();
  }

  private void dispatchCurrentQuery() {
    String query = getQuery();
    applyFilterToAttachedList(query);
    if (queryChangeListener != null) {
      queryChangeListener.onQueryChanged(query);
    }
  }

  private void applyFilterToAttachedList(String rawQuery) {
    if (attachedSimpleList == null) {
      return;
    }
    String needle = rawQuery.trim().toLowerCase(Locale.ROOT);
    if (needle.isEmpty()) {
      attachedSimpleList.setItems(filterSourceItems);
      return;
    }
    List<String> filtered = new ArrayList<>();
    for (int i = 0; i < filterSourceItems.size(); i++) {
      String item = filterSourceItems.get(i);
      if (item != null && item.toLowerCase(Locale.ROOT).contains(needle)) {
        filtered.add(item);
      }
    }
    attachedSimpleList.setItems(filtered);
  }

  private void updateClearButtonVisibility(boolean show, boolean animate) {
    if (clearButtonVisible == show) {
      if (!animate) {
        clearButton.setVisibility(show ? View.VISIBLE : View.GONE);
        clearButton.setAlpha(show ? 1f : 0f);
        float scale = show ? 1f : CLEAR_HIDDEN_SCALE;
        clearButton.setScaleX(scale);
        clearButton.setScaleY(scale);
      }
      return;
    }
    clearButtonVisible = show;
    clearButton.animate().cancel();
    if (!animate || !isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      clearButton.setVisibility(show ? View.VISIBLE : View.GONE);
      clearButton.setAlpha(show ? 1f : 0f);
      float scale = show ? 1f : CLEAR_HIDDEN_SCALE;
      clearButton.setScaleX(scale);
      clearButton.setScaleY(scale);
      return;
    }

    if (show) {
      clearButton.setVisibility(View.VISIBLE);
      clearButton
          .animate()
          .alpha(1f)
          .scaleX(1f)
          .scaleY(1f)
          .setDuration(CLEAR_ANIMATION_MS)
          .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
          .withEndAction(null)
          .start();
    } else {
      clearButton
          .animate()
          .alpha(0f)
          .scaleX(CLEAR_HIDDEN_SCALE)
          .scaleY(CLEAR_HIDDEN_SCALE)
          .setDuration(CLEAR_ANIMATION_MS)
          .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
          .withEndAction(
              () -> {
                if (!clearButtonVisible) {
                  clearButton.setVisibility(View.GONE);
                }
              })
          .start();
    }
  }

  private static void applyBorderlessRipple(Context context, ImageButton button) {
    TypedValue tv = new TypedValue();
    if (context
            .getTheme()
            .resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)
        && tv.resourceId != 0) {
      button.setBackground(ContextCompat.getDrawable(context, tv.resourceId));
    } else {
      button.setBackground(null);
    }
  }

  private static final class SavedState extends BaseSavedState {
    String query;
    long debounceDelayMs;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      query = in.readString();
      debounceDelayMs = in.readLong();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeString(query);
      out.writeLong(debounceDelayMs);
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
