package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.core.view.ViewCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.util.ArrayList;
import java.util.List;

/**
 * Configurable N-digit verification code input composed of {@link RoundedEditText} cells with
 * automatic focus advancement, backspace navigation across cells, clipboard paste distribution,
 * completion callbacks, and a subtle horizontal shake animation (200ms) on invalid state.
 *
 * <pre>{@code
 * OtpInputView otp = findViewById(R.id.otp_input);
 * otp.setDigitCount(6);
 * otp.setOnCodeCompleteListener(code -> verifyOtp(code));
 * }</pre>
 */
public class OtpInputView extends LinearLayout {

  /** Callback invoked whenever any verification digit cell changes. */
  public interface OnCodeChangeListener {
    /**
     * Called with the concatenated characters currently entered across cells.
     *
     * @param code current partial or full code (never {@code null})
     */
    void onCodeChanged(@NonNull String code);
  }

  /** Callback invoked when all {@code N} verification digit cells are filled. */
  public interface OnCodeCompleteListener {
    /**
     * Called with the completed {@code N}-character code.
     *
     * @param code complete verification code
     */
    void onCodeComplete(@NonNull String code);
  }

  /** Default number of verification digit cells. */
  public static final int DEFAULT_DIGIT_COUNT = 6;

  private static final int MIN_DIGITS = 1;
  private static final int MAX_DIGITS = 12;
  private static final long SHAKE_DURATION_MS = 200L;
  private static final float DEFAULT_CORNER_RADIUS_DP = 10f;
  private static final float DEFAULT_CELL_SPACING_DP = 8f;

  private final List<OtpCellEditText> cells = new ArrayList<>();
  private final int errorStrokeWidthPx;
  private final int errorStrokeColor;
  private final int textPrimaryColor;

  private int digitCount = DEFAULT_DIGIT_COUNT;
  private float cornerRadiusDp = DEFAULT_CORNER_RADIUS_DP;
  private int cellSpacingPx;
  private int cellWidthPx;
  private int cellHeightPx;
  private boolean numericOnly = true;
  private boolean maskInput;
  private boolean invalid;
  private boolean suppressWatchers;
  private String lastDispatchedCompleteCode = "";

  @Nullable private ObjectAnimator shakeAnimator;
  @Nullable private OnCodeChangeListener codeChangeListener;
  @Nullable private OnCodeCompleteListener codeCompleteListener;

  /**
   * Programmatic constructor creating a 6-digit {@link OtpInputView}.
   *
   * @param context Android context
   */
  public OtpInputView(@NonNull Context context) {
    this(context, null);
  }

  /**
   * XML inflation constructor reading {@code app:inpsDigitCount}, {@code app:inpsCornerRadius},
   * {@code app:inpsCellSpacing}, and {@code app:inpsMaskOtp}.
   *
   * @param context Android context
   * @param attrs XML attribute set
   */
  public OtpInputView(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  /**
   * Styled XML inflation constructor.
   *
   * @param context Android context
   * @param attrs XML attribute set
   * @param defStyleAttr default theme style attribute
   */
  public OtpInputView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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
  public OtpInputView(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    setOrientation(HORIZONTAL);
    setGravity(Gravity.CENTER);

    float density = context.getResources().getDisplayMetrics().density;
    cellSpacingPx = Math.round(RoundedViewHelper.dp(context, DEFAULT_CELL_SPACING_DP));
    cellWidthPx = Math.round(RoundedViewHelper.dp(context, 48f));
    cellHeightPx = Math.round(RoundedViewHelper.dp(context, 52f));
    errorStrokeWidthPx = Math.max(1, Math.round(RoundedViewHelper.dp(context, 1.5f)));
    errorStrokeColor =
        RoundedViewHelper.resolveThemeColor(
            context, androidx.appcompat.R.attr.colorError, Color.rgb(220, 38, 38));
    textPrimaryColor =
        RoundedViewHelper.resolveThemeColor(
            context, android.R.attr.textColorPrimary, Color.rgb(15, 23, 42));

    if (attrs != null) {
      TypedArray custom =
          context.obtainStyledAttributes(
              attrs, R.styleable.InpsOtpInputView, defStyleAttr, defStyleRes);
      try {
        digitCount =
            clampDigitCount(
                custom.getInt(R.styleable.InpsOtpInputView_inpsDigitCount, DEFAULT_DIGIT_COUNT));
        if (custom.hasValue(R.styleable.InpsOtpInputView_inpsCornerRadius)) {
          float radiusPx = custom.getDimension(R.styleable.InpsOtpInputView_inpsCornerRadius, 0f);
          cornerRadiusDp = Math.max(0f, radiusPx / density);
        }
        if (custom.hasValue(R.styleable.InpsOtpInputView_inpsCellSpacing)) {
          cellSpacingPx =
              Math.max(
                  0,
                  custom.getDimensionPixelSize(
                      R.styleable.InpsOtpInputView_inpsCellSpacing, cellSpacingPx));
        }
        maskInput = custom.getBoolean(R.styleable.InpsOtpInputView_inpsMaskOtp, false);
      } finally {
        custom.recycle();
      }
    }

    rebuildCells();
  }

  /**
   * Configures the number of verification code cells (clamped to {@code [1, 12]}) and preserves as
   * much of the current code as fits.
   *
   * @param count number of cells
   */
  public void setDigitCount(int count) {
    int clamped = clampDigitCount(count);
    if (this.digitCount == clamped) {
      return;
    }
    String previousCode = getCode();
    this.digitCount = clamped;
    rebuildCells();
    if (!previousCode.isEmpty()) {
      setCodeInternal(previousCode, false);
    }
  }

  /**
   * Returns the configured number of verification code cells.
   *
   * @return cell count
   */
  public int getDigitCount() {
    return digitCount;
  }

  /**
   * Updates the corner radius of all cells in dp.
   *
   * @param dp corner radius in density-independent pixels
   */
  public void setCornerRadiusDp(float dp) {
    this.cornerRadiusDp = Math.max(0f, dp);
    for (int i = 0; i < cells.size(); i++) {
      cells.get(i).setCornerRadiusDp(this.cornerRadiusDp);
    }
  }

  /**
   * Updates the horizontal gap between verification cells in dp.
   *
   * @param dp spacing in density-independent pixels
   */
  public void setCellSpacingDp(float dp) {
    this.cellSpacingPx = Math.max(0, Math.round(RoundedViewHelper.dp(getContext(), dp)));
    for (int i = 0; i < cells.size(); i++) {
      LayoutParams lp = (LayoutParams) cells.get(i).getLayoutParams();
      lp.setMarginEnd(i < cells.size() - 1 ? cellSpacingPx : 0);
      cells.get(i).setLayoutParams(lp);
    }
    requestLayout();
  }

  /**
   * Restricts input to ASCII digits ({@code 0-9}) when {@code true}, or allows alphanumeric
   * verification characters when {@code false}.
   *
   * @param numericOnly {@code true} for numeric digits only
   */
  public void setNumericOnly(boolean numericOnly) {
    this.numericOnly = numericOnly;
    for (int i = 0; i < cells.size(); i++) {
      configureCellInputType(cells.get(i));
    }
  }

  /**
   * Returns whether cells restrict input to numeric digits only.
   *
   * @return {@code true} when numeric-only
   */
  public boolean isNumericOnly() {
    return numericOnly;
  }

  /**
   * Masks entered characters with password dots when {@code true}.
   *
   * @param maskInput {@code true} to mask OTP characters visually
   */
  public void setMaskInput(boolean maskInput) {
    this.maskInput = maskInput;
    for (int i = 0; i < cells.size(); i++) {
      configureCellInputType(cells.get(i));
    }
  }

  /**
   * Returns whether entered characters are masked visually.
   *
   * @return {@code true} when masked
   */
  public boolean isMaskInput() {
    return maskInput;
  }

  /**
   * Programmatically fills the cells starting at index 0 with valid characters from {@code code},
   * notifying {@link OnCodeCompleteListener} if the code fills all cells.
   *
   * @param code code string or {@code null} to clear
   */
  public void setCode(@Nullable CharSequence code) {
    setCodeInternal(code, true);
  }

  /**
   * Returns the concatenated verification characters currently present across all cells.
   *
   * @return current code string (never {@code null})
   */
  @NonNull
  public String getCode() {
    StringBuilder sb = new StringBuilder(cells.size());
    for (int i = 0; i < cells.size(); i++) {
      Editable text = cells.get(i).getText();
      if (text != null && text.length() > 0) {
        sb.append(text.charAt(0));
      }
    }
    return sb.toString();
  }

  /** Clears all digit cells, resets invalid error styling, and moves focus to the first cell. */
  public void clear() {
    lastDispatchedCompleteCode = "";
    setInvalid(false);
    setCodeInternal("", true);
    if (!cells.isEmpty()) {
      cells.get(0).requestFocus();
    }
  }

  /**
   * Marks the verification input as valid or invalid. Setting {@code invalid = true} applies an
   * error border across cells and triggers a subtle 200ms horizontal shake animation when attached.
   *
   * @param invalid {@code true} for invalid error state, {@code false} to clear error state
   */
  public void setInvalid(boolean invalid) {
    this.invalid = invalid;
    applyInvalidVisualState();
    if (invalid) {
      triggerErrorShake();
    }
  }

  /**
   * Returns whether the OTP input is currently in an invalid/error state.
   *
   * @return {@code true} if invalid
   */
  public boolean isInvalid() {
    return invalid;
  }

  /**
   * Registers a callback invoked whenever any cell changes.
   *
   * @param listener code change listener, or {@code null} to remove
   */
  public void setOnCodeChangeListener(@Nullable OnCodeChangeListener listener) {
    this.codeChangeListener = listener;
  }

  /**
   * Registers a callback invoked when all {@code N} cells are filled.
   *
   * @param listener completion listener, or {@code null} to remove
   */
  public void setOnCodeCompleteListener(@Nullable OnCodeCompleteListener listener) {
    this.codeCompleteListener = listener;
  }

  /**
   * Returns the total number of instantiated digit cells.
   *
   * @return cell count
   */
  public int getCellCount() {
    return cells.size();
  }

  /**
   * Returns the {@link RoundedEditText} cell at {@code index}.
   *
   * @param index zero-based cell index
   * @return cell {@link RoundedEditText}
   */
  @NonNull
  public RoundedEditText getCellAt(int index) {
    return cells.get(index);
  }

  @Override
  public void setEnabled(boolean enabled) {
    super.setEnabled(enabled);
    for (int i = 0; i < cells.size(); i++) {
      cells.get(i).setEnabled(enabled);
    }
  }

  @Override
  protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    int count = cells.size();
    if (count > 0 && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
      int availW =
          Math.max(0, MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight());
      int totalGaps = Math.max(0, count - 1) * cellSpacingPx;
      int desiredTotal = count * cellWidthPx + totalGaps;
      int resolvedCellW =
          availW > 0 && desiredTotal > availW
              ? Math.max(1, (availW - totalGaps) / count)
              : cellWidthPx;
      for (int i = 0; i < count; i++) {
        LayoutParams lp = (LayoutParams) cells.get(i).getLayoutParams();
        if (lp.width != resolvedCellW) {
          lp.width = resolvedCellW;
        }
      }
    }
    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
  }

  @Override
  protected void onDetachedFromWindow() {
    if (shakeAnimator != null) {
      shakeAnimator.cancel();
    }
    setTranslationX(0f);
    super.onDetachedFromWindow();
  }

  @Override
  protected Parcelable onSaveInstanceState() {
    Parcelable superState = super.onSaveInstanceState();
    SavedState state = new SavedState(superState);
    state.digitCount = digitCount;
    state.code = getCode();
    state.invalid = invalid;
    state.numericOnly = numericOnly;
    state.maskInput = maskInput;
    state.cornerRadiusDp = cornerRadiusDp;
    state.cellSpacingPx = cellSpacingPx;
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
    digitCount = clampDigitCount(saved.digitCount);
    numericOnly = saved.numericOnly;
    maskInput = saved.maskInput;
    cornerRadiusDp = Math.max(0f, saved.cornerRadiusDp);
    cellSpacingPx = Math.max(0, saved.cellSpacingPx);
    rebuildCells();
    setCodeInternal(saved.code, false);
    this.invalid = saved.invalid;
    applyInvalidVisualState();
  }

  private void rebuildCells() {
    removeAllViews();
    cells.clear();
    Context context = getContext();

    for (int i = 0; i < digitCount; i++) {
      final int cellIndex = i;
      OtpCellEditText cell = new OtpCellEditText(context, cellIndex);
      cell.setSaveEnabled(false);
      cell.setCornerRadiusDp(cornerRadiusDp);
      cell.setMinimumHeight(cellHeightPx);
      cell.setMinimumWidth(cellWidthPx);
      cell.setPadding(0, 0, 0, 0);
      cell.setGravity(Gravity.CENTER);
      cell.setSingleLine(true);
      cell.setTextColor(textPrimaryColor);
      cell.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
      cell.setTypeface(cell.getTypeface(), Typeface.BOLD);
      cell.setContentDescription(
          context.getString(R.string.inps_otp_digit_content_description, i + 1, digitCount));
      cell.setImeOptions(
          i == digitCount - 1 ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
      cell.setEnabled(isEnabled());
      configureCellInputType(cell);

      cell.addTextChangedListener(
          new TextWatcher() {
            private String beforeText = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
              beforeText = s != null ? s.toString() : "";
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
              if (suppressWatchers) {
                return;
              }
              String raw = s != null ? s.toString() : "";
              if (raw.equals(beforeText)) {
                return;
              }
              if (invalid) {
                invalid = false;
                applyInvalidVisualState();
              }
              if (raw.isEmpty()) {
                lastDispatchedCompleteCode = "";
                notifyCodeState();
                return;
              }
              if (raw.length() == 1) {
                if (isAcceptedChar(raw.charAt(0))) {
                  focusNextCell(cellIndex);
                } else {
                  suppressWatchers = true;
                  try {
                    s.clear();
                  } finally {
                    suppressWatchers = false;
                  }
                }
                notifyCodeState();
                return;
              }

              // Either replacement of an existing 1-char cell or multi-character paste/autofill.
              String extracted = extractNewlyEntered(beforeText, raw);
              distributeText(cellIndex, extracted);
            }
          });

      cell.setOnKeyListener(
          (v, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_DEL && event.getAction() == KeyEvent.ACTION_DOWN) {
              return handleBackspaceOnCell(cellIndex);
            }
            return false;
          });

      LayoutParams lp = new LayoutParams(cellWidthPx, cellHeightPx);
      if (i < digitCount - 1) {
        lp.setMarginEnd(cellSpacingPx);
      }
      cells.add(cell);
      addView(cell, lp);
    }
    applyInvalidVisualState();
  }

  private void setCodeInternal(@Nullable CharSequence code, boolean notify) {
    suppressWatchers = true;
    try {
      for (int i = 0; i < cells.size(); i++) {
        cells.get(i).setText("");
      }
      if (code != null && code.length() > 0) {
        int writeIdx = 0;
        for (int i = 0; i < code.length() && writeIdx < cells.size(); i++) {
          char c = code.charAt(i);
          if (isAcceptedChar(c)) {
            cells.get(writeIdx).setText(String.valueOf(c));
            cells.get(writeIdx).setSelection(1);
            writeIdx++;
          }
        }
      }
    } finally {
      suppressWatchers = false;
    }
    if (notify) {
      notifyCodeState();
    }
  }

  private void distributeText(int startCellIndex, @NonNull CharSequence raw) {
    List<Character> accepted = new ArrayList<>();
    for (int i = 0; i < raw.length(); i++) {
      char c = raw.charAt(i);
      if (isAcceptedChar(c)) {
        accepted.add(c);
      }
    }

    suppressWatchers = true;
    int lastFilled = startCellIndex;
    try {
      if (accepted.isEmpty()) {
        cells.get(startCellIndex).setText("");
        lastDispatchedCompleteCode = "";
      } else {
        int writeIdx = startCellIndex;
        for (int i = 0; i < accepted.size() && writeIdx < cells.size(); i++) {
          OtpCellEditText target = cells.get(writeIdx);
          target.setText(String.valueOf(accepted.get(i)));
          target.setSelection(1);
          lastFilled = writeIdx;
          writeIdx++;
        }
      }
    } finally {
      suppressWatchers = false;
    }

    if (!accepted.isEmpty()) {
      focusNextCell(lastFilled);
    }
    notifyCodeState();
  }

  private boolean handleBackspaceOnCell(int cellIndex) {
    OtpCellEditText current = cells.get(cellIndex);
    Editable text = current.getText();
    if (text != null && text.length() > 0) {
      return false;
    }
    if (cellIndex > 0) {
      OtpCellEditText prev = cells.get(cellIndex - 1);
      suppressWatchers = true;
      try {
        prev.setText("");
      } finally {
        suppressWatchers = false;
      }
      if (invalid) {
        invalid = false;
        applyInvalidVisualState();
      }
      lastDispatchedCompleteCode = "";
      prev.requestFocus();
      notifyCodeState();
      return true;
    }
    return false;
  }

  private void focusNextCell(int fromIndex) {
    int next = fromIndex + 1;
    if (next < cells.size()) {
      cells.get(next).requestFocus();
    } else if (fromIndex >= 0 && fromIndex < cells.size()) {
      Editable e = cells.get(fromIndex).getText();
      if (e != null) {
        cells.get(fromIndex).setSelection(e.length());
      }
    }
  }

  private void notifyCodeState() {
    String code = getCode();
    if (codeChangeListener != null) {
      codeChangeListener.onCodeChanged(code);
    }
    if (code.length() == digitCount && allCellsFilled()) {
      if (!code.equals(lastDispatchedCompleteCode)) {
        lastDispatchedCompleteCode = code;
        if (codeCompleteListener != null) {
          codeCompleteListener.onCodeComplete(code);
        }
      }
    } else {
      lastDispatchedCompleteCode = "";
    }
  }

  private boolean allCellsFilled() {
    for (int i = 0; i < cells.size(); i++) {
      Editable t = cells.get(i).getText();
      if (t == null || t.length() == 0) {
        return false;
      }
    }
    return true;
  }

  private void configureCellInputType(OtpCellEditText cell) {
    int base = numericOnly ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT;
    if (maskInput) {
      base |=
          numericOnly
              ? InputType.TYPE_NUMBER_VARIATION_PASSWORD
              : InputType.TYPE_TEXT_VARIATION_PASSWORD;
      cell.setTransformationMethod(PasswordTransformationMethod.getInstance());
    } else {
      cell.setTransformationMethod(null);
    }
    cell.setInputType(base);
  }

  private boolean isAcceptedChar(char c) {
    if (numericOnly) {
      return c >= '0' && c <= '9';
    }
    return Character.isLetterOrDigit(c);
  }

  private static String extractNewlyEntered(String beforeText, String afterText) {
    if (beforeText.length() == 1 && afterText.length() == 2) {
      if (afterText.charAt(0) == beforeText.charAt(0)) {
        return afterText.substring(1);
      }
      if (afterText.charAt(1) == beforeText.charAt(0)) {
        return afterText.substring(0, 1);
      }
    }
    return afterText;
  }

  private void applyInvalidVisualState() {
    ViewCompat.setStateDescription(
        this, invalid ? getContext().getString(R.string.inps_otp_invalid_error) : null);
    for (int i = 0; i < cells.size(); i++) {
      OtpCellEditText cell = cells.get(i);
      if (cell.getBackground() instanceof GradientDrawable) {
        GradientDrawable bg = (GradientDrawable) cell.getBackground().mutate();
        if (invalid) {
          bg.setStroke(errorStrokeWidthPx, ColorUtils.setAlphaComponent(errorStrokeColor, 220));
        } else {
          bg.setStroke(0, Color.TRANSPARENT);
        }
      }
    }
  }

  private void triggerErrorShake() {
    if (shakeAnimator != null) {
      shakeAnimator.cancel();
    }
    if (!isAttachedToWindow() || !RoundedViewHelper.areAnimatorsEnabled()) {
      setTranslationX(0f);
      return;
    }
    float d = RoundedViewHelper.dp(getContext(), 7f);
    if (shakeAnimator == null) {
      shakeAnimator = new ObjectAnimator();
      shakeAnimator.setTarget(this);
      shakeAnimator.setPropertyName("translationX");
      shakeAnimator.setDuration(SHAKE_DURATION_MS);
      shakeAnimator.setInterpolator(RoundedViewHelper.DECELERATE_INTERPOLATOR);
    }
    shakeAnimator.setFloatValues(0f, -d, d, -d * 0.6f, d * 0.6f, 0f);
    shakeAnimator.start();
  }

  private static int clampDigitCount(int count) {
    return Math.max(MIN_DIGITS, Math.min(MAX_DIGITS, count));
  }

  private final class OtpCellEditText extends RoundedEditText {
    private final int cellIndex;

    OtpCellEditText(@NonNull Context context, int cellIndex) {
      super(context);
      this.cellIndex = cellIndex;
    }

    @Override
    protected void onFocusChanged(
        boolean focused, int direction, @Nullable Rect previouslyFocusedRect) {
      super.onFocusChanged(focused, direction, previouslyFocusedRect);
      if (invalid) {
        applyInvalidVisualState();
      }
      if (focused && getText() != null) {
        setSelection(getText().length());
      }
    }

    @Override
    public boolean onTextContextMenuItem(int id) {
      if (id == android.R.id.paste || id == android.R.id.pasteAsPlainText) {
        ClipboardManager clipboard =
            (ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null && clipboard.hasPrimaryClip()) {
          ClipData clip = clipboard.getPrimaryClip();
          if (clip != null && clip.getItemCount() > 0) {
            CharSequence pasted = clip.getItemAt(0).coerceToText(getContext());
            if (pasted != null) {
              distributeText(cellIndex, pasted);
              return true;
            }
          }
        }
      }
      return super.onTextContextMenuItem(id);
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
      InputConnection base = super.onCreateInputConnection(outAttrs);
      if (base == null) {
        return null;
      }
      return new InputConnectionWrapper(base, true) {
        @Override
        public boolean deleteSurroundingText(int beforeLength, int afterLength) {
          if (beforeLength > 0 && getText() != null && getText().length() == 0) {
            if (handleBackspaceOnCell(cellIndex)) {
              return true;
            }
          }
          return super.deleteSurroundingText(beforeLength, afterLength);
        }

        @Override
        public boolean sendKeyEvent(KeyEvent event) {
          if (event.getAction() == KeyEvent.ACTION_DOWN
              && event.getKeyCode() == KeyEvent.KEYCODE_DEL
              && handleBackspaceOnCell(cellIndex)) {
            return true;
          }
          return super.sendKeyEvent(event);
        }
      };
    }
  }

  private static final class SavedState extends BaseSavedState {
    int digitCount;
    String code;
    boolean invalid;
    boolean numericOnly;
    boolean maskInput;
    float cornerRadiusDp;
    int cellSpacingPx;

    SavedState(Parcelable superState) {
      super(superState);
    }

    private SavedState(Parcel in) {
      super(in);
      digitCount = in.readInt();
      code = in.readString();
      invalid = in.readInt() == 1;
      numericOnly = in.readInt() == 1;
      maskInput = in.readInt() == 1;
      cornerRadiusDp = in.readFloat();
      cellSpacingPx = in.readInt();
    }

    @Override
    public void writeToParcel(Parcel out, int flags) {
      super.writeToParcel(out, flags);
      out.writeInt(digitCount);
      out.writeString(code);
      out.writeInt(invalid ? 1 : 0);
      out.writeInt(numericOnly ? 1 : 0);
      out.writeInt(maskInput ? 1 : 0);
      out.writeFloat(cornerRadiusDp);
      out.writeInt(cellSpacingPx);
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
