package com.aistudio.inpsandroid.demo;

import android.view.View;
import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Minimal host navigation and activity-chrome contract for demo tabs. */
public interface NavigationHost {

  /** Switches the top-level documentation pager to {@code tab}. */
  void selectTab(@NonNull DocsTab tab);

  /** Toggles immersive fullscreen state driven by live window insets. */
  void toggleFullscreen();

  /** Synthesizes and plays the given MIDI pitch, returning its frequency in Hertz. */
  double playMidiNote(int midi);

  /** Preserves bottom navigation-bar spacing inside scrollable tab content during edge-to-edge. */
  static void applyBottomBarPadding(@NonNull View scrollView) {
    final int baseBottom = scrollView.getPaddingBottom();
    ViewCompat.setOnApplyWindowInsetsListener(
        scrollView,
        (v, windowInsets) -> {
          Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars());
          v.setPadding(
              v.getPaddingLeft(),
              v.getPaddingTop(),
              v.getPaddingRight(),
              baseBottom + insets.bottom);
          return windowInsets;
        });
    ViewCompat.requestApplyInsets(scrollView);
  }
}
