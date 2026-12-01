package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.view.ViewCompat;
import androidx.core.widget.ImageViewCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Single-select dropdown component composing a non-editable {@link RoundedEditText} trigger with an
 * animated trailing chevron and a {@link RoundedBottomSheet} + {@link SimpleList} option picker.
 * Supports item lists, selected index/value callbacks, an optional search/filter toggle ({@code
 * app:inpsSearchEnabled}), custom corner radius ({@code app:inpsCornerRadius}), and {@link
 * SavedState} restoration.
 *
 * <pre>{@code
 * RoundedDropdown dropdown = findViewById(R.id.country_dropdown);
 * dropdown.setSearchEnabled(true);
 * dropdown.setItems(Arrays.asList("Philippines", "Japan", "Singapore"));
 * dropdown.setOnItemSelectedListener((index, value) -> handleSelection(index, value));
 * }</pre>
 */
public class RoundedDropdown extends FrameLayout {

  /** Sentinel index indicating no item is currently selected. */
  public static final int NO_SELECTION = -1;

  /** Callback invoked when an option is selected from {@link RoundedDropdown}. */
  public interface OnItemSelectedListener {
    /**
     * Called when an option is chosen.
     *
     * @param index zero-based index in the dropdown's item list
     * @param value string value of the selected option
     */
    void onItemSelected(int index, @NonNull String value);
  }

  private static final long CHEVRON_ANIMATION_MS = 180L;
  private static final float CHEVRON_COLLAPSED_ROTATION = 0f;
  private static final float CHEVRON_EXPANDED_ROTATION = 180f;
  private static final float LIST_MAX_HEIGHT_DP = 280f;

  private final RoundedEditText triggerEditText;
  private final ImageView chevronView;
  private final List<String> items = new ArrayList<>();
  private final List<Integer> filteredIndices = new ArrayList<>();
  private final List<String> filteredItems = new ArrayList<>();

  private boolean searchEnabled;
  private CharSequence dropdownTitle;
  private CharSequence searchHint;
  private int selectedIndex = NO_SELECTION;
  private int pendingRestoredIndex = NO_SELECTION;
  private boolean broadcasting;

  @Nullable private OnItemSelectedListener itemSelectedListener;
  @Nullable private RoundedBottomSheet activeSheet;
  @Nullable private SimpleList activeList;
  @Nullable private TextView activeEmptyView;
  @Nullable private RoundedEditText activeSearchInput;
  @Nullable private TextWatcher activeSearchWatcher;
  private String currentQuery = "";

  /**
   * Programmatic constructor creating a rounded dropdown trigger.
   *
   * @param context Android context
   */
  public RoundedDropdown(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsCornerRadius}, {@code app:inpsSearchEnabled},
   * {@code app:inpsDropdownTitle}, {@code app:inpsSearchHint}, and {@code android:hint}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public RoundedDropdown(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public RoundedDropdown(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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
  public RoundedDropdown(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setClickable(true);
    setFocusable(true);

    int minTouchPx = Math.round(RoundedViewHelper.dp(context, 48f));
    int startPad = Math.round(RoundedViewHelper.dp(context, 16f));
    int endPad = Math.round(RoundedViewHelper.dp(context, 44f));
    int verticalPad = Math.round(RoundedViewHelper.dp(context, 12f));

    int textPrimary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));
    int textSecondary =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorSecondary, Color.rgb(100, 116, 139));

    triggerEditText = new RoundedEditText(context);
    triggerEditText.setMinimumHeight(minTouchPx);
    triggerEditText.setPaddingRelative(startPad, verticalPad, endPad, verticalPad);
    triggerEditText.setSingleLine(true);
    triggerEditText.setEllipsize(TextUtils.TruncateAt.END);
    triggerEditText.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    triggerEditText.setTextColor(textPrimary);
    triggerEditText.setHintTextColor(textSecondary);
    triggerEditText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
    triggerEditText.setKeyListener(null);
    triggerEditText.setTextIsSelectable(false);
    triggerEditText.setLongClickable(false);
    triggerEditText.setCursorVisible(false);
    triggerEditText.setShowSoftInputOnFocus(false);
    triggerEditText.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    triggerEditText.setOnClickListener(v -> performClick());
    triggerEditText.setFocusable(false);
    triggerEditText.setFocusableInTouchMode(false);

    addView(
        triggerEditText, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

    chevronView = new ImageView(context);
    chevronView.setImageResource(R.drawable.inps_ic_chevron_down);
    ImageViewCompat.setImageTintList(chevronView, ColorStateList.valueOf(textSecondary));
    chevronView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    int iconSize = Math.round(RoundedViewHelper.dp(context, 20f));
    LayoutParams chevronParams =
        new LayoutParams(iconSize, iconSize, Gravity.END | Gravity.CENTER_VERTICAL);
    chevronParams.setMarginEnd(Math.round(RoundedViewHelper.dp(context, 14f)));
    addView(chevronView, chevronParams);

    searchHint = context.getString(R.string.inps_dropdown_search_hint);
    CharSequence initialHint = context.getString(R.string.inps_dropdown_default_hint);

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
              attrs, R.styleable.InpsRoundedDropdown, defStyleAttr, defStyleRes);
      try {
        searchEnabled = custom.getBoolean(R.styleable.InpsRoundedDropdown_inpsSearchEnabled, false);
        CharSequence xmlTitle = custom.getText(R.styleable.InpsRoundedDropdown_inpsDropdownTitle);
        if (xmlTitle != null) {
          dropdownTitle = xmlTitle;
        }
        CharSequence xmlSearchHint = custom.getText(R.styleable.InpsRoundedDropdown_inpsSearchHint);
        if (xmlSearchHint != null) {
          searchHint = xmlSearchHint;
        }
        if (custom.hasValue(R.styleable.InpsRoundedDropdown_inpsCornerRadius)) {
          float radiusPx =
              custom.getDimension(R.styleable.InpsRoundedDropdown_inpsCornerRadius, 0f);
          float radiusDp = radiusPx / context.getResources().getDisplayMetrics().density;
          triggerEditText.setCornerRadiusDp(radiusDp);
        }
      } finally {
        custom.recycle();
      }
    }

    triggerEditText.setHint(initialHint);
    syncAccessibilityState();
    syncEnabledState();
  }

  /**
   * Replaces the selectable option items. Clears any stale selection or restores a matching pending
   * state index from {@link #onRestoreInstanceState}.
   *
   * @param newItems collection of option labels, or {@code null} to clear
   */
  public void setItems(@Nullable Collection<String> newItems) {
    items.clear();
    if (newItems != null) {
      items.addAll(newItems);
    }

    if (pendingRestoredIndex >= 0 && pendingRestoredIndex < items.size()) {
      int restored = pendingRestoredIndex;
      pendingRestoredIndex = NO_SELECTION;
      applySelection(restored, false);
    } else if (selectedIndex >= items.size()) {
      applySelection(NO_SELECTION, false);
    } else if (selectedIndex >= 0) {
      triggerEditText.setText(items.get(selectedIndex));
      syncAccessibilityState();
    }

    if (activeSheet != null && activeSheet.isShowing()) {
      applyFilter(currentQuery);
    }
  }

  /**
   * Returns an unmodifiable snapshot of the dropdown option items.
   *
   * @return read-only list of options
   */
  @NonNull
  public List<String> getItems() {
    return Collections.unmodifiableList(items);
  }

  /**
   * Selects the option at {@code index}, or clears selection when passed {@link #NO_SELECTION}.
   *
   * @param index zero-based option index, or {@link #NO_SELECTION}
   * @throws IndexOutOfBoundsException if {@code index < NO_SELECTION || index >= items.size()}
   */
  public void setSelectedIndex(int index) {
    setSelectedIndex(index, false);
  }

  /**
   * Selects the option at {@code index} and optionally invokes {@link OnItemSelectedListener}.
   *
   * @param index zero-based option index, or {@link #NO_SELECTION}
   * @param notifyListener {@code true} to notify the registered listener when selection changes
   * @throws IndexOutOfBoundsException if {@code index < NO_SELECTION || index >= items.size()}
   */
  public void setSelectedIndex(int index, boolean notifyListener) {
    if (index < NO_SELECTION || index >= items.size()) {
      throw new IndexOutOfBoundsException("Index: " + index + ", Size: " + items.size());
    }
    pendingRestoredIndex = NO_SELECTION;
    applySelection(index, notifyListener);
  }

  /**
   * Selects the first option whose text matches {@code value}, or clears selection when {@code
   * null} or not found.
   *
   * @param value option text to select, or {@code null} to clear
   */
  public void setSelectedValue(@Nullable String value) {
    if (value == null) {
      clearSelection();
      return;
    }
    int idx = items.indexOf(value);
    applySelection(idx, false);
  }

  /** Clears the current selection so the trigger shows the hint text. */
  public void clearSelection() {
    pendingRestoredIndex = NO_SELECTION;
    applySelection(NO_SELECTION, false);
  }

  /**
   * Returns the zero-based index of the selected item, or {@link #NO_SELECTION}.
   *
   * @return selected index or {@link #NO_SELECTION}
   */
  public int getSelectedIndex() {
    return selectedIndex;
  }

  /**
   * Returns the currently selected item string, or {@code null} if nothing is selected.
   *
   * @return selected item string, or {@code null}
   */
  @Nullable
  public String getSelectedValue() {
    if (selectedIndex >= 0 && selectedIndex < items.size()) {
      return items.get(selectedIndex);
    }
    return null;
  }

  /**
   * Registers a callback invoked when the user chooses an option.
   *
   * @param listener selection callback, or {@code null} to remove
   */
  public void setOnItemSelectedListener(@Nullable OnItemSelectedListener listener) {
    this.itemSelectedListener = listener;
  }

  /**
   * Sets the placeholder hint shown when no option is selected.
   *
   * @param hint hint text, or {@code null} to clear
   */
  public void setHint(@Nullable CharSequence hint) {
    triggerEditText.setHint(hint);
    syncAccessibilityState();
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
   * Returns the trigger hint text.
   *
   * @return hint {@link CharSequence}, or {@code null}
   */
  @Nullable
  public CharSequence getHint() {
    return triggerEditText.getHint();
  }

  /**
   * Sets the title displayed in the selection {@link RoundedBottomSheet}. When {@code null}, falls
   * back to {@link #getHint()} or a default title.
   *
   * @param title sheet title, or {@code null}
   */
  public void setDropdownTitle(@Nullable CharSequence title) {
    this.dropdownTitle = title;
  }

  /**
   * Sets the selection sheet title from a string resource.
   *
   * @param resId string resource identifier
   */
  public void setDropdownTitle(@StringRes int resId) {
    setDropdownTitle(getContext().getString(resId));
  }

  /**
   * Returns the explicit selection sheet title if set.
   *
   * @return configured title, or {@code null}
   */
  @Nullable
  public CharSequence getDropdownTitle() {
    return dropdownTitle;
  }

  /**
   * Enables or disables the search/filter input inside the option selection sheet.
   *
   * @param enabled {@code true} to display a filter input above the option list
   */
  public void setSearchEnabled(boolean enabled) {
    this.searchEnabled = enabled;
  }

  /**
   * Returns whether option search/filtering is currently enabled.
   *
   * @return {@code true} if search input is enabled
   */
  public boolean isSearchEnabled() {
    return searchEnabled;
  }

  /**
   * Sets the hint displayed in the search input when {@link #isSearchEnabled()} is {@code true}.
   *
   * @param hint search input hint text
   */
  public void setSearchHint(@Nullable CharSequence hint) {
    this.searchHint =
        hint != null ? hint : getContext().getString(R.string.inps_dropdown_search_hint);
    if (activeSearchInput != null) {
      activeSearchInput.setHint(this.searchHint);
    }
  }

  /**
   * Sets the search input hint from a string resource.
   *
   * @param resId string resource identifier
   */
  public void setSearchHint(@StringRes int resId) {
    setSearchHint(getContext().getString(resId));
  }

  /**
   * Updates the corner radius of the composed {@link RoundedEditText} trigger in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    triggerEditText.setCornerRadiusDp(dp);
  }

  /**
   * Opens the selection {@link RoundedBottomSheet} and rotates the trailing chevron 180 degrees.
   */
  public void openDropdown() {
    if (!isEnabled() || (activeSheet != null && activeSheet.isShowing())) {
      return;
    }

    Context context = getContext();
    LinearLayout sheetBody = new LinearLayout(context);
    sheetBody.setOrientation(LinearLayout.VERTICAL);

    currentQuery = "";
    activeSearchInput = null;
    activeSearchWatcher = null;

    if (searchEnabled) {
      RoundedEditText searchInput = new RoundedEditText(context);
      int searchHPad = Math.round(RoundedViewHelper.dp(context, 16f));
      int searchVPad = Math.round(RoundedViewHelper.dp(context, 10f));
      searchInput.setPaddingRelative(searchHPad, searchVPad, searchHPad, searchVPad);
      searchInput.setMinimumHeight(Math.round(RoundedViewHelper.dp(context, 48f)));
      searchInput.setHint(searchHint);
      searchInput.setSingleLine(true);
      searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
      searchInput.setCornerRadiusDp(14f);

      LinearLayout.LayoutParams searchParams =
          new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
      int marginH = Math.round(RoundedViewHelper.dp(context, 24f));
      searchParams.setMargins(
          marginH,
          Math.round(RoundedViewHelper.dp(context, 4f)),
          marginH,
          Math.round(RoundedViewHelper.dp(context, 8f)));
      sheetBody.addView(searchInput, searchParams);

      TextWatcher watcher =
          new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
              applyFilter(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
          };
      searchInput.addTextChangedListener(watcher);
      activeSearchInput = searchInput;
      activeSearchWatcher = watcher;
    }

    SimpleList optionList = new SimpleList(context);
    optionList.setItemPadding(24, 14, 24, 14);
    optionList.setOnItemClickListener(
        pos -> {
          if (pos >= 0 && pos < filteredIndices.size()) {
            int originalIndex = filteredIndices.get(pos);
            applySelection(originalIndex, true);
            dismissDropdown();
          }
        });
    activeList = optionList;

    TextView emptyView = new TextView(context);
    emptyView.setText(R.string.inps_dropdown_empty);
    emptyView.setGravity(Gravity.CENTER);
    emptyView.setTextColor(
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorSecondary, Color.GRAY));
    emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
    int emptyPad = Math.round(RoundedViewHelper.dp(context, 24f));
    emptyView.setPadding(emptyPad, emptyPad, emptyPad, emptyPad);
    emptyView.setVisibility(View.GONE);
    activeEmptyView = emptyView;

    MaxHeightFrameLayout listContainer =
        new MaxHeightFrameLayout(
            context, Math.round(RoundedViewHelper.dp(context, LIST_MAX_HEIGHT_DP)));
    listContainer.addView(
        optionList,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    listContainer.addView(
        emptyView,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    sheetBody.addView(
        listContainer,
        new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    applyFilter("");

    CharSequence resolvedTitle = dropdownTitle;
    if (TextUtils.isEmpty(resolvedTitle)) {
      resolvedTitle = triggerEditText.getHint();
    }
    if (TextUtils.isEmpty(resolvedTitle)) {
      resolvedTitle = context.getString(R.string.inps_dropdown_default_title);
    }

    RoundedBottomSheet sheet =
        new RoundedBottomSheet(context).setTitle(resolvedTitle).addView(sheetBody);
    sheet.setOnDismissListener(d -> onSheetDismissed());
    activeSheet = sheet;

    animateChevron(true);
    sheet.show();
  }

  /** Dismisses the option selection sheet if it is currently open. */
  public void dismissDropdown() {
    if (activeSheet != null && activeSheet.isShowing()) {
      activeSheet.dismiss();
    }
  }

  /**
   * Returns whether the selection sheet is currently open.
   *
   * @return {@code true} if showing
   */
  public boolean isDropdownShowing() {
    return activeSheet != null && activeSheet.isShowing();
  }

  /**
   * Returns the internal non-editable {@link RoundedEditText} trigger view.
   *
   * @return trigger input view
   */
  @NonNull
  public RoundedEditText getTriggerEditText() {
    return triggerEditText;
  }

  /**
   * Returns the trailing chevron {@link ImageView}.
   *
   * @return trailing chevron view
   */
  @NonNull
  public ImageView getChevronView() {
    return chevronView;
  }

  @Override
  public boolean performClick() {
    boolean handled = super.performClick();
    if (isEnabled()) {
      openDropdown();
      return true;
    }
    return handled;
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    syncEnabledState();
    if (!enabled) {
      dismissDropdown();
    }
  }

  @Override
  public CharSequence getAccessibilityClassName() {
    return "android.widget.Spinner";
  }

  @Override
  public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
    super.onInitializeAccessibilityNodeInfo(info);
    info.setClickable(isEnabled());
    if (TextUtils.isEmpty(info.getContentDescription())) {
      CharSequence value = getSelectedValue();
      CharSequence hint = triggerEditText.getHint();
      info.setContentDescription(value != null ? value : hint);
    }
  }

  @Override
  protected void onDetachedFromWindow() {
    detachSheetResources();
    RoundedViewHelper.clearViewAnimation(chevronView);
    chevronView.setRotation(CHEVRON_COLLAPSED_ROTATION);
    if (activeSheet != null) {
      activeSheet.setOnDismissListener(null);
      activeSheet.dismissImmediately();
      activeSheet = null;
    }
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.selectedIndex = selectedIndex;
    state.searchEnabled = searchEnabled;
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
    searchEnabled = saved.searchEnabled;
    if (saved.selectedIndex >= 0 && saved.selectedIndex < items.size()) {
      pendingRestoredIndex = NO_SELECTION;
      applySelection(saved.selectedIndex, false);
    } else if (saved.selectedIndex >= 0 && items.isEmpty()) {
      pendingRestoredIndex = saved.selectedIndex;
    } else {
      pendingRestoredIndex = NO_SELECTION;
      applySelection(NO_SELECTION, false);
    }
  }

  private void applySelection(int index, boolean notifyListener) {
    boolean changed = this.selectedIndex != index;
    this.selectedIndex = index;
    if (index >= 0 && index < items.size()) {
      triggerEditText.setText(items.get(index));
    } else {
      triggerEditText.setText(null);
    }
    syncAccessibilityState();
    if (notifyListener && changed && index >= 0 && !broadcasting && itemSelectedListener != null) {
      broadcasting = true;
      try {
        itemSelectedListener.onItemSelected(index, items.get(index));
      } finally {
        broadcasting = false;
      }
    }
  }

  private void applyFilter(String rawQuery) {
    currentQuery = rawQuery != null ? rawQuery : "";
    String needle = currentQuery.trim().toLowerCase(Locale.ROOT);
    filteredIndices.clear();
    filteredItems.clear();
    for (int i = 0; i < items.size(); i++) {
      String item = items.get(i);
      if (needle.isEmpty() || (item != null && item.toLowerCase(Locale.ROOT).contains(needle))) {
        filteredIndices.add(i);
        filteredItems.add(item);
      }
    }
    if (activeList != null) {
      activeList.setItems(filteredItems);
    }
    if (activeEmptyView != null) {
      activeEmptyView.setVisibility(filteredItems.isEmpty() ? View.VISIBLE : View.GONE);
    }
  }

  private void onSheetDismissed() {
    detachSheetResources();
    activeSheet = null;
    animateChevron(false);
  }

  private void detachSheetResources() {
    if (activeSearchInput != null && activeSearchWatcher != null) {
      activeSearchInput.removeTextChangedListener(activeSearchWatcher);
    }
    activeSearchInput = null;
    activeSearchWatcher = null;
    activeList = null;
    activeEmptyView = null;
  }

  private void animateChevron(boolean expand) {
    float targetRotation = expand ? CHEVRON_EXPANDED_ROTATION : CHEVRON_COLLAPSED_ROTATION;
    chevronView.animate().cancel();
    if (!isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      chevronView.setRotation(targetRotation);
      return;
    }
    chevronView
        .animate()
        .rotation(targetRotation)
        .setDuration(CHEVRON_ANIMATION_MS)
        .setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR)
        .start();
  }

  private void syncAccessibilityState() {
    String selected = getSelectedValue();
    CharSequence hint = triggerEditText.getHint();
    ViewCompat.setStateDescription(this, selected != null ? selected : hint);
  }

  private void syncEnabledState() {
    boolean enabled = isEnabled();
    triggerEditText.setEnabled(enabled);
    chevronView.setAlpha(enabled ? 1f : 0.45f);
  }

  /**
   * Lightweight container capping the embedded {@link SimpleList} height for ScrollView hosting.
   */
  private static final class MaxHeightFrameLayout extends FrameLayout {
    private final int maxHeightPx;

    MaxHeightFrameLayout(@NonNull Context context, int maxHeightPx) {
      super(context);
      this.maxHeightPx = maxHeightPx;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
      int mode = MeasureSpec.getMode(heightMeasureSpec);
      int size = MeasureSpec.getSize(heightMeasureSpec);
      int constrainedSpec;
      if (mode == MeasureSpec.UNSPECIFIED || size > maxHeightPx) {
        constrainedSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST);
      } else {
        constrainedSpec = heightMeasureSpec;
      }
      super.onMeasure(widthMeasureSpec, constrainedSpec);
    }
  }

  private static final class SavedState extends BaseSavedState {
    int selectedIndex;
    boolean searchEnabled;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      selectedIndex = in.readInt();
      searchEnabled = in.readInt() == 1;
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(selectedIndex);
      out.writeInt(searchEnabled ? 1 : 0);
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
