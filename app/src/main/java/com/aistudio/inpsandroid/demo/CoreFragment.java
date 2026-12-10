package com.aistudio.inpsandroid.demo;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.core.app.NotificationManagerCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.aistudio.inpsandroid.demo.databinding.FragmentCoreBinding;
import com.isaiahnoelpulidosalazar.inpsandroid.core.convert.Converters;
import com.isaiahnoelpulidosalazar.inpsandroid.core.network.WebRequest;
import com.isaiahnoelpulidosalazar.inpsandroid.core.notification.EasyNotification;
import com.isaiahnoelpulidosalazar.inpsandroid.core.time.TimeLeft;
import com.isaiahnoelpulidosalazar.inpsandroid.core.validation.EmailDomainAllowList;
import com.isaiahnoelpulidosalazar.inpsandroid.core.validation.StringChecks;
import java.util.Date;
import java.util.function.Function;

/**
 * Interactive playground tab for {@code ...inpsandroid.core} utilities: {@link Converters}, {@link
 * EmailDomainAllowList}, {@link StringChecks}, {@link WebRequest}, {@link TimeLeft}, {@code
 * EasySQL}, and {@link EasyNotification}.
 */
public class CoreFragment extends Fragment {

  static final String DEMO_GET_URL = "https://jsonplaceholder.typicode.com/todos/1";

  private static final String STATE_CORE_OUTPUT = "state_core_output";
  private static final String STATE_WEB_OUTPUT = "state_web_output";
  private static final String STATE_TIME_OUTPUT = "state_time_output";
  private static final String STATE_NOTIF_OUTPUT = "state_notif_output";
  private static final String STATE_NOTIF_SETTINGS_VISIBLE = "state_notif_settings_visible";

  private FragmentCoreBinding binding;
  private NotesViewModel notesViewModel;
  private EasyNotification easyNotification;
  private Runnable pendingNotificationAction;
  private WebRequest.Call activeWebCall;
  private Function<String, WebRequest> webRequestFactory =
      url -> WebRequest.get(url).timeoutMs(8000);

  private final ActivityResultLauncher<String> notificationPermissionLauncher =
      registerForActivityResult(
          new ActivityResultContracts.RequestPermission(), this::handlePermissionResult);

  private final EmailDomainAllowList emailAllowList =
      new EmailDomainAllowList.Builder()
          .addDomain("gmail.com")
          .addDomain("outlook.com")
          .addDomain("yahoo.com")
          .useFullDomain(true)
          .build();

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentCoreBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    NavigationHost.applyBottomBarPadding(binding.coreScroll);
    notesViewModel = new ViewModelProvider(requireActivity()).get(NotesViewModel.class);

    easyNotification =
        new EasyNotification(requireContext())
            .createChannel(
                "demo_alerts",
                getString(R.string.core_notif_channel_name),
                getString(R.string.core_notif_channel_desc),
                NotificationManagerCompat.IMPORTANCE_HIGH,
                true,
                true);

    restoreOutputState(savedInstanceState);
    setupValidationAndDbButtons();
    setupWebAndTimeButtons();
    setupNotificationButtons();

    notesViewModel
        .getNotes()
        .observe(
            getViewLifecycleOwner(),
            notes ->
                binding.coreDbStatus.setText(
                    getString(R.string.core_db_status_format, notes.size())));
  }

  @Override
  public void onSaveInstanceState(@NonNull Bundle outState) {
    super.onSaveInstanceState(outState);
    if (binding != null) {
      outState.putCharSequence(STATE_CORE_OUTPUT, binding.coreOutputText.getText());
      outState.putCharSequence(STATE_WEB_OUTPUT, binding.coreWebOutput.getText());
      outState.putCharSequence(STATE_TIME_OUTPUT, binding.coreTimeOutput.getText());
      outState.putCharSequence(STATE_NOTIF_OUTPUT, binding.coreNotificationOutput.getText());
      outState.putBoolean(
          STATE_NOTIF_SETTINGS_VISIBLE,
          binding.btnOpenNotificationSettings.getVisibility() == View.VISIBLE);
    }
  }

  @Override
  public void onDestroyView() {
    if (activeWebCall != null) {
      activeWebCall.cancel();
      activeWebCall = null;
    }
    binding = null;
    super.onDestroyView();
  }

  private void restoreOutputState(@Nullable Bundle savedInstanceState) {
    if (savedInstanceState == null) {
      return;
    }
    CharSequence coreOut = savedInstanceState.getCharSequence(STATE_CORE_OUTPUT);
    if (coreOut != null) binding.coreOutputText.setText(coreOut);
    CharSequence webOut = savedInstanceState.getCharSequence(STATE_WEB_OUTPUT);
    if (webOut != null) binding.coreWebOutput.setText(webOut);
    CharSequence timeOut = savedInstanceState.getCharSequence(STATE_TIME_OUTPUT);
    if (timeOut != null) binding.coreTimeOutput.setText(timeOut);
    CharSequence notifOut = savedInstanceState.getCharSequence(STATE_NOTIF_OUTPUT);
    if (notifOut != null) binding.coreNotificationOutput.setText(notifOut);
    binding.btnOpenNotificationSettings.setVisibility(
        savedInstanceState.getBoolean(STATE_NOTIF_SETTINGS_VISIBLE, false)
            ? View.VISIBLE
            : View.GONE);
  }

  private void setupValidationAndDbButtons() {
    binding.btnBase64.setOnClickListener(
        v -> {
          String text = readInputOrDefault(getString(R.string.core_default_input_text));
          String cap = Converters.capitalize(text);
          String b64 = Converters.toBase64(text);
          binding.coreOutputText.setText(getString(R.string.core_output_base64_format, cap, b64));
        });

    binding.btnValidateEmail.setOnClickListener(
        v -> {
          String text = readInputOrDefault(getString(R.string.core_default_email));
          boolean valid = emailAllowList.isValid(text);
          boolean hasDigits = StringChecks.hasNumbers(text);
          binding.coreOutputText.setText(
              getString(R.string.core_output_email_format, text, valid, hasDigits));
        });

    binding.btnAddNote.setOnClickListener(
        v -> {
          String defaultNote =
              getString(R.string.core_default_note_format, Converters.toMonthDayYear(new Date()));
          String note = readInputOrDefault(defaultNote);
          binding.coreInputText.setText("");
          notesViewModel.add(
              note,
              () -> {
                if (binding != null) {
                  binding.coreOutputText.setText(
                      getString(R.string.core_output_note_saved_format, note));
                }
              });
        });
  }

  private void setupWebAndTimeButtons() {
    binding.btnWebGetExample.setOnClickListener(v -> runWebGetExample());

    binding.btnTimeLeft.setOnClickListener(
        v -> {
          long now = System.currentTimeMillis();
          double secs = TimeLeft.seconds(now, now + 90_000L);
          double mins = TimeLeft.minutes(now, now + 90_000L);
          double hrs = TimeLeft.hours(now, now + 8_100_000L);
          binding.coreTimeOutput.setText(
              getString(R.string.core_output_time_format, secs, mins, hrs));
        });
  }

  private void runWebGetExample() {
    if (activeWebCall != null) {
      activeWebCall.cancel();
    }
    binding.btnWebGetExample.setEnabled(false);
    binding.coreWebOutput.setText(getString(R.string.core_web_loading_format, DEMO_GET_URL));
    activeWebCall =
        webRequestFactory
            .apply(DEMO_GET_URL)
            .enqueue(
                new WebRequest.Callback() {
                  @Override
                  public void onSuccess(WebRequest.Response response) {
                    if (binding == null) {
                      return;
                    }
                    binding.btnWebGetExample.setEnabled(true);
                    String body = response.body.trim();
                    if (body.length() > 180) {
                      body = body.substring(0, 180) + "…";
                    }
                    int formatRes =
                        response.isSuccessful()
                            ? R.string.core_web_success_format
                            : R.string.core_web_http_error_format;
                    binding.coreWebOutput.setText(getString(formatRes, response.code, body));
                  }

                  @Override
                  public void onError(Exception error) {
                    if (binding == null) {
                      return;
                    }
                    binding.btnWebGetExample.setEnabled(true);
                    String message = error.getMessage() != null ? error.getMessage() : "";
                    binding.coreWebOutput.setText(
                        getString(
                            R.string.core_web_error_format,
                            error.getClass().getSimpleName(),
                            message));
                  }
                });
  }

  private void setupNotificationButtons() {
    String version = getString(R.string.docs_version);

    binding.btnSendNotification.setOnClickListener(
        v ->
            runWithNotificationPermission(
                () -> {
                  String body =
                      readInputOrDefault(
                          getString(R.string.core_notif_default_body_format, version));
                  int id =
                      easyNotification
                          .prepare("demo_alerts")
                          .title(getString(R.string.core_notif_title))
                          .message(body)
                          .tapActivity(MainActivity.class)
                          .show();
                  updateNotificationStatus(id, "demo_alerts");
                }));

    binding.btnSendBigTextNotification.setOnClickListener(
        v ->
            runWithNotificationPermission(
                () -> {
                  String body =
                      readInputOrDefault(getString(R.string.core_notif_bigtext_default_body));
                  int id =
                      easyNotification
                          .prepare("demo_alerts")
                          .title(getString(R.string.core_notif_bigtext_title))
                          .message(body)
                          .bigText(
                              getString(R.string.core_notif_bigtext_expanded_format, body, version))
                          .subText(getString(R.string.docs_version_badge))
                          .tapActivity(MainActivity.class)
                          .show();
                  updateNotificationStatus(id, getString(R.string.core_notif_bigtext_label));
                }));

    binding.btnCancelNotifications.setOnClickListener(
        v -> {
          easyNotification.cancelAll();
          binding.coreNotificationOutput.setText(R.string.core_notif_cancelled);
        });

    binding.btnOpenNotificationSettings.setOnClickListener(v -> openNotificationSettings());
  }

  private void runWithNotificationPermission(Runnable action) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        && !easyNotification.hasPostNotificationPermission()) {
      pendingNotificationAction = action;
      binding.coreNotificationOutput.setText(R.string.core_notif_requesting);
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
      return;
    }
    binding.btnOpenNotificationSettings.setVisibility(View.GONE);
    action.run();
  }

  @VisibleForTesting
  void handlePermissionResult(boolean granted) {
    if (granted) {
      if (binding != null) {
        binding.btnOpenNotificationSettings.setVisibility(View.GONE);
      }
      if (pendingNotificationAction != null) {
        Runnable action = pendingNotificationAction;
        pendingNotificationAction = null;
        action.run();
      }
      return;
    }

    pendingNotificationAction = null;
    if (binding == null) {
      return;
    }
    boolean canAskAgain =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS);
    if (canAskAgain) {
      binding.coreNotificationOutput.setText(R.string.core_notif_denied);
      binding.btnOpenNotificationSettings.setVisibility(View.GONE);
    } else {
      binding.coreNotificationOutput.setText(R.string.core_notif_denied_permanent);
      binding.btnOpenNotificationSettings.setVisibility(View.VISIBLE);
    }
  }

  private void openNotificationSettings() {
    String pkg = requireContext().getPackageName();
    Intent detailsIntent =
        new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", pkg, null));
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      Intent notifIntent =
          new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
              .putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
      try {
        startActivity(notifIntent);
        return;
      } catch (android.content.ActivityNotFoundException ignored) {
        // Fall through to app details settings.
      }
    }
    startActivity(detailsIntent);
  }

  private void updateNotificationStatus(int id, String channelLabel) {
    if (id == EasyNotification.RESULT_BLOCKED) {
      binding.coreNotificationOutput.setText(R.string.core_notif_blocked);
      binding.btnOpenNotificationSettings.setVisibility(View.VISIBLE);
    } else {
      binding.btnOpenNotificationSettings.setVisibility(View.GONE);
      binding.coreNotificationOutput.setText(
          getString(R.string.core_notif_dispatched_format, id, channelLabel));
    }
  }

  @VisibleForTesting
  void setWebRequestFactory(@NonNull Function<String, WebRequest> factory) {
    this.webRequestFactory = factory;
  }

  private String readInputOrDefault(String fallback) {
    CharSequence cs = binding.coreInputText.getText();
    String s = cs == null ? "" : cs.toString().trim();
    return s.isEmpty() ? fallback : s;
  }
}
