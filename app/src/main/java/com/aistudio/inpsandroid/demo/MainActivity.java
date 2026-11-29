package com.aistudio.inpsandroid.demo;

import android.content.res.Configuration;
import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import com.aistudio.inpsandroid.demo.databinding.ActivityMainBinding;
import com.google.android.material.tabs.TabLayoutMediator;
import com.isaiahnoelpulidosalazar.inpsandroid.edu.SoundSynthesizer;
import com.isaiahnoelpulidosalazar.inpsandroid.ui.Fullscreen;

/**
 * Interactive tabbed documentation and playground activity demonstrating the {@code core}, {@code
 * ui}, and {@code edu} modules of {@code inpsAndroid}.
 */
public class MainActivity extends AppCompatActivity implements NavigationHost {

  private ActivityMainBinding binding;
  private SoundSynthesizer soundSynthesizer;

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    EdgeToEdge.enable(this);
    super.onCreate(savedInstanceState);
    binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());

    boolean isNightMode =
        (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    WindowInsetsControllerCompat insetsController =
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
    insetsController.setAppearanceLightStatusBars(!isNightMode);
    insetsController.setAppearanceLightNavigationBars(!isNightMode);

    ViewCompat.setAccessibilityHeading(binding.docsTitle, true);
    binding.docsVersionBadge.setContentDescription(
        getString(R.string.cd_version_badge_format, getString(R.string.docs_version)));

    ViewCompat.setOnApplyWindowInsetsListener(
        binding.docsHeader,
        (v, windowInsets) -> {
          Insets insets =
              windowInsets.getInsets(
                  WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout());
          v.setPadding(insets.left, insets.top, insets.right, 0);
          return windowInsets;
        });

    // Initialize shared activity-scoped DB ViewModel once across rotations.
    new ViewModelProvider(this).get(NotesViewModel.class);

    soundSynthesizer = new SoundSynthesizer();
    soundSynthesizer.prepare(60, 64, 67, 72);

    DocsPagerAdapter pagerAdapter = new DocsPagerAdapter(this);
    binding.docsPager.setAdapter(pagerAdapter);

    new TabLayoutMediator(
            binding.docsTabs,
            binding.docsPager,
            (tab, position) -> tab.setText(pagerAdapter.getTitleRes(position)))
        .attach();
  }

  @Override
  public void onWindowFocusChanged(boolean hasFocus) {
    super.onWindowFocusChanged(hasFocus);
    Fullscreen.reapplyOnWindowFocusChanged(this, hasFocus);
  }

  @Override
  public void selectTab(@NonNull DocsTab tab) {
    if (binding != null) {
      binding.docsPager.setCurrentItem(tab.ordinal(), true);
    }
  }

  @Override
  public void toggleFullscreen() {
    WindowInsetsCompat rootInsets = ViewCompat.getRootWindowInsets(getWindow().getDecorView());
    boolean systemBarsHidden =
        rootInsets != null
            && !rootInsets.isVisible(WindowInsetsCompat.Type.statusBars())
            && !rootInsets.isVisible(WindowInsetsCompat.Type.navigationBars());
    if (systemBarsHidden) {
      Fullscreen.disable(this);
    } else {
      Fullscreen.enable(this);
    }
  }

  @Override
  public double playMidiNote(int midi) {
    soundSynthesizer.playNote(midi);
    return SoundSynthesizer.frequencyOf(midi);
  }

  @Override
  protected void onDestroy() {
    if (soundSynthesizer != null) {
      soundSynthesizer.release();
    }
    super.onDestroy();
  }
}
