package com.isaiahnoelpulidosalazar.inpsandroid.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Looper;
import android.os.Parcelable;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import com.isaiahnoelpulidosalazar.inpsandroid.R;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class Phase4CompositeWidgetsTest {

  public static class HostActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(com.google.android.material.R.style.Theme_Material3_Light_NoActionBar);
      super.onCreate(savedInstanceState);
    }
  }

  @Test
  public void testExpandableCardChevronRotationHeightTransitionRapidTapGuardAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    ExpandableCard card = new ExpandableCard(activity);
    card.setTranslucent(true);
    card.setCornerRadiusDp(14f);
    card.setTitle("Privacy Policy");
    TextView body = new TextView(activity);
    body.setText("Details inside expandable body.");
    card.addView(body);

    assertEquals(card.getContentContainer(), body.getParent());
    assertFalse(card.isExpanded());
    assertEquals(View.GONE, card.getContentContainer().getVisibility());
    assertEquals(0f, card.getChevronView().getRotation(), 0.01f);
    assertEquals("Collapsed", ViewCompat.getStateDescription(card.getHeaderView()).toString());

    root.addView(
        card,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.measure(
        View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, 480, card.getMeasuredHeight());

    assertTrue(
        card.getHeaderView().getMeasuredHeight()
            >= Math.floor(RoundedViewHelper.dp(activity, 48f)));

    AtomicInteger toggleCount = new AtomicInteger(0);
    card.setOnExpandedChangeListener((c, exp) -> toggleCount.incrementAndGet());

    // Expand via header click
    card.getHeaderView().performClick();
    assertTrue(card.isExpanded());
    assertEquals(1, toggleCount.get());
    assertEquals("Expanded", ViewCompat.getStateDescription(card.getHeaderView()).toString());

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertEquals(View.VISIBLE, card.getContentContainer().getVisibility());
    assertEquals(180f, card.getChevronView().getRotation(), 0.5f);
    assertEquals(
        ViewGroup.LayoutParams.WRAP_CONTENT, card.getContentContainer().getLayoutParams().height);

    // Rapid-tap conflict test: collapse then expand immediately before animations settle
    card.getHeaderView().performClick();
    assertFalse(card.isExpanded());
    card.getHeaderView().performClick();
    assertTrue(card.isExpanded());
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertTrue(card.isExpanded());
    assertEquals(View.VISIBLE, card.getContentContainer().getVisibility());
    assertEquals(180f, card.getChevronView().getRotation(), 0.5f);
    assertEquals(
        ViewGroup.LayoutParams.WRAP_CONTENT, card.getContentContainer().getLayoutParams().height);

    // Detaching mid-collapse snaps cleanly without corrupting final state
    card.setExpanded(false);
    root.removeView(card);
    assertFalse(card.isExpanded());
    assertEquals(View.GONE, card.getContentContainer().getVisibility());
    assertEquals(0f, card.getChevronView().getRotation(), 0.01f);

    // SavedState restoration
    card.setExpanded(true, false);
    Parcelable saved = card.onSaveInstanceState();
    ExpandableCard restored = new ExpandableCard(activity);
    restored.onRestoreInstanceState(saved);
    assertTrue(restored.isExpanded());
    assertEquals("Privacy Policy", restored.getTitle().toString());
    assertEquals(View.VISIBLE, restored.getContentContainer().getVisibility());
  }

  @Test
  public void testRoundedSearchBarClearButtonAnimationDebounceAndSimpleListFiltering() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    RoundedSearchBar searchBar = new RoundedSearchBar(activity);
    searchBar.setCornerRadiusDp(20f);
    searchBar.setDebounceDelayMs(200L);
    searchBar.setHint("Filter items");

    SimpleList list = new SimpleList(activity);
    list.setItems(Arrays.asList("Alpha", "Alpine", "Beta", "Gamma"));
    searchBar.attachSimpleList(list);

    assertEquals(View.GONE, searchBar.getClearButton().getVisibility());
    assertEquals(0f, searchBar.getClearButton().getAlpha(), 0.01f);

    root.addView(
        searchBar,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.measure(
        View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(200, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, 500, searchBar.getMeasuredHeight());

    AtomicInteger queryEvents = new AtomicInteger(0);
    AtomicReference<String> lastQuery = new AtomicReference<>("");
    AtomicReference<String> submittedQuery = new AtomicReference<>();
    searchBar.setOnQueryChangeListener(
        q -> {
          queryEvents.incrementAndGet();
          lastQuery.set(q);
        });
    searchBar.setOnQuerySubmitListener(submittedQuery::set);

    // Rapid typing collapses into a single debounced update
    searchBar.getEditText().setText("a");
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80));
    searchBar.getEditText().setText("al");
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(80));
    searchBar.getEditText().setText("alp");
    assertEquals(0, queryEvents.get());

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(220));
    assertEquals(1, queryEvents.get());
    assertEquals("alp", lastQuery.get());
    assertEquals(Arrays.asList("Alpha", "Alpine"), list.getItems());

    // Animated clear button is visible & opaque at 150ms+
    assertEquals(View.VISIBLE, searchBar.getClearButton().getVisibility());
    assertEquals(1f, searchBar.getClearButton().getAlpha(), 0.01f);
    assertEquals(1f, searchBar.getClearButton().getScaleX(), 0.01f);

    // IME search submit fires immediately
    searchBar.getEditText().onEditorAction(EditorInfo.IME_ACTION_SEARCH);
    assertEquals("alp", submittedQuery.get());

    // Clicking clear empties query, hides clear button after 150ms, and restores full list
    searchBar.getClearButton().performClick();
    assertEquals("", searchBar.getQuery());
    assertEquals("", lastQuery.get());
    assertEquals(Arrays.asList("Alpha", "Alpine", "Beta", "Gamma"), list.getItems());

    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(180));
    assertEquals(View.GONE, searchBar.getClearButton().getVisibility());
    assertEquals(0f, searchBar.getClearButton().getAlpha(), 0.01f);

    // Detaching cancels any pending debounce callback cleanly
    int countBeforeDetach = queryEvents.get();
    searchBar.getEditText().setText("beta");
    root.removeView(searchBar);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300));
    assertEquals(countBeforeDetach, queryEvents.get());

    // SavedState restoration preserves query silently
    Parcelable saved = searchBar.onSaveInstanceState();
    RoundedSearchBar restored = new RoundedSearchBar(activity);
    restored.onRestoreInstanceState(saved);
    assertEquals("beta", restored.getQuery());
    assertEquals(200L, restored.getDebounceDelayMs());
  }

  @Test
  public void testOtpInputViewAutoAdvanceBackspacePasteCompletionShakeAndSavedState() {
    HostActivity activity = Robolectric.buildActivity(HostActivity.class).setup().get();
    FrameLayout root = new FrameLayout(activity);
    activity.setContentView(root);

    OtpInputView otp = new OtpInputView(activity);
    otp.setDigitCount(6);
    otp.setCornerRadiusDp(12f);
    otp.setCellSpacingDp(6f);
    assertEquals(6, otp.getCellCount());
    assertNotNull(otp.getCellAt(0).getContentDescription());

    root.addView(
        otp,
        new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    root.measure(
        View.MeasureSpec.makeMeasureSpec(640, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(160, View.MeasureSpec.AT_MOST));
    root.layout(0, 0, 640, otp.getMeasuredHeight());

    AtomicReference<String> lastChanged = new AtomicReference<>("");
    AtomicReference<String> completed = new AtomicReference<>();
    otp.setOnCodeChangeListener(lastChanged::set);
    otp.setOnCodeCompleteListener(completed::set);

    // Typing into cell 0 advances focus to cell 1; typing into cell 1 advances to cell 2
    otp.getCellAt(0).requestFocus();
    otp.getCellAt(0).setText("4");
    assertTrue(otp.getCellAt(1).isFocused());
    otp.getCellAt(1).setText("8");
    assertTrue(otp.getCellAt(2).isFocused());
    assertEquals("48", otp.getCode());
    assertEquals("48", lastChanged.get());
    assertNull(completed.get());

    // Backspace on empty cell 2 navigates back to cell 1 and clears cell 1
    boolean handled =
        otp.getCellAt(2).dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
    assertTrue(handled);
    assertTrue(otp.getCellAt(1).isFocused());
    assertEquals("4", otp.getCode());

    // Clipboard paste in cell 0 filters formatting and distributes across all 6 cells
    ClipboardManager clipboard =
        (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
    clipboard.setPrimaryClip(ClipData.newPlainText("otp", "91-82-73"));
    assertTrue(otp.getCellAt(0).onTextContextMenuItem(android.R.id.paste));
    assertEquals("918273", otp.getCode());
    assertEquals("918273", completed.get());

    // Invalid state triggers subtle horizontal shake and sets error state description
    otp.setInvalid(true);
    assertTrue(otp.isInvalid());
    assertEquals(
        activity.getString(R.string.inps_otp_invalid_error),
        String.valueOf(ViewCompat.getStateDescription(otp)));
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(240));
    assertEquals(0f, otp.getTranslationX(), 0.01f);

    // Editing a digit clears invalid state automatically
    otp.getCellAt(0).setText("5");
    assertFalse(otp.isInvalid());
    assertNull(ViewCompat.getStateDescription(otp));

    // SavedState restoration
    otp.setCode("123456");
    otp.setInvalid(true);
    Parcelable saved = otp.onSaveInstanceState();
    OtpInputView restored = new OtpInputView(activity);
    restored.onRestoreInstanceState(saved);
    assertEquals(6, restored.getDigitCount());
    assertEquals("123456", restored.getCode());
    assertTrue(restored.isInvalid());

    // Clear & detach safety
    otp.clear();
    assertEquals("", otp.getCode());
    assertFalse(otp.isInvalid());
    root.removeView(otp);
    assertEquals(0f, otp.getTranslationX(), 0.01f);
  }
}
