package com.aistudio.inpsandroid.demo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Immutable model representing a documentation card section rendered in a RecyclerView. */
public final class DocSection {

  @Nullable private final String badge;
  private final boolean badgeTeal;
  @NonNull private final String title;
  @Nullable private final String description;
  @Nullable private final String code;

  public DocSection(
      @Nullable String badge,
      boolean badgeTeal,
      @NonNull String title,
      @Nullable String description,
      @Nullable String code) {
    this.badge = badge;
    this.badgeTeal = badgeTeal;
    this.title = title;
    this.description = description;
    this.code = code;
  }

  @Nullable
  public String getBadge() {
    return badge;
  }

  public boolean isBadgeTeal() {
    return badgeTeal;
  }

  @NonNull
  public String getTitle() {
    return title;
  }

  @Nullable
  public String getDescription() {
    return description;
  }

  @Nullable
  public String getCode() {
    return code;
  }
}
