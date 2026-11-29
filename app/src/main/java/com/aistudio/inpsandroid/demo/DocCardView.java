package com.aistudio.inpsandroid.demo;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;

/**
 * Reusable documentation card container rendering an optional badge, accessible heading title, body
 * description, monospace code block, and any nested XML child views.
 */
public class DocCardView extends LinearLayout {

  private final TextView badgeView;
  private final TextView badgeTealView;
  private final TextView titleView;
  private final TextView descriptionView;
  private final TextView codeView;

  public DocCardView(@NonNull Context context) {
    this(context, null);
  }

  public DocCardView(@NonNull Context context, @Nullable AttributeSet attrs) {
    this(context, attrs, 0);
  }

  public DocCardView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    setOrientation(VERTICAL);
    setBackgroundResource(R.drawable.bg_doc_card);
    int pad = Math.round(18f * getResources().getDisplayMetrics().density);
    setPadding(pad, pad, pad, pad);

    LayoutInflater.from(context).inflate(R.layout.view_doc_card, this, true);
    badgeView = findViewById(R.id.doc_card_badge);
    badgeTealView = findViewById(R.id.doc_card_badge_teal);
    titleView = findViewById(R.id.doc_card_title);
    descriptionView = findViewById(R.id.doc_card_description);
    codeView = findViewById(R.id.doc_card_code);
    ViewCompat.setAccessibilityHeading(titleView, true);

    if (attrs != null) {
      TypedArray a =
          context.obtainStyledAttributes(attrs, R.styleable.DocCardView, defStyleAttr, 0);
      try {
        boolean teal = a.getBoolean(R.styleable.DocCardView_docBadgeTeal, false);
        setBadge(a.getString(R.styleable.DocCardView_docBadge), teal);
        setTitle(a.getString(R.styleable.DocCardView_docTitle));
        setDescription(a.getString(R.styleable.DocCardView_docDescription));
        setCode(a.getString(R.styleable.DocCardView_docCode));
      } finally {
        a.recycle();
      }
    }
  }

  public void setBadge(@Nullable CharSequence badge, boolean teal) {
    if (TextUtils.isEmpty(badge)) {
      badgeView.setVisibility(View.GONE);
      badgeTealView.setVisibility(View.GONE);
      return;
    }
    TextView active = teal ? badgeTealView : badgeView;
    TextView inactive = teal ? badgeView : badgeTealView;
    inactive.setVisibility(View.GONE);
    active.setText(badge);
    active.setVisibility(View.VISIBLE);
  }

  public void setTitle(@Nullable CharSequence title) {
    bindText(titleView, title);
  }

  public void setDescription(@Nullable CharSequence description) {
    bindText(descriptionView, description);
  }

  public void setCode(@Nullable CharSequence code) {
    bindText(codeView, code);
  }

  private static void bindText(TextView view, @Nullable CharSequence text) {
    if (TextUtils.isEmpty(text)) {
      view.setVisibility(View.GONE);
    } else {
      view.setText(text);
      view.setVisibility(View.VISIBLE);
    }
  }
}
