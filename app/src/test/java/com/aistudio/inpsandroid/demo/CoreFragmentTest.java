package com.aistudio.inpsandroid.demo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.TextView;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.test.core.app.ApplicationProvider;
import com.isaiahnoelpulidosalazar.inpsandroid.core.network.WebRequest;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class CoreFragmentTest {

  public static class HostTestActivity extends FragmentActivity implements NavigationHost {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
      setTheme(R.style.Theme_InpsAndroidDemo);
      super.onCreate(savedInstanceState);
      if (savedInstanceState == null) {
        getSupportFragmentManager()
            .beginTransaction()
            .replace(android.R.id.content, new CoreFragment(), "core")
            .commitNow();
      }
    }

    @Override
    public void selectTab(DocsTab tab) {}

    @Override
    public void toggleFullscreen() {}

    @Override
    public double playMidiNote(int midi) {
      return 0;
    }
  }

  public static class RationaleTrackingActivity extends HostTestActivity {
    boolean rationale;

    @Override
    public boolean shouldShowRequestPermissionRationale(String permission) {
      return rationale;
    }
  }

  @Test
  public void notificationPermissionBranchingHandlesRationalePermanentDenialAndGrant() {
    try (ActivityController<RationaleTrackingActivity> controller =
        Robolectric.buildActivity(RationaleTrackingActivity.class).setup()) {
      RationaleTrackingActivity activity = controller.get();
      CoreFragment fragment =
          (CoreFragment) activity.getSupportFragmentManager().findFragmentByTag("core");
      assertNotNull(fragment);

      View settingsBtn = fragment.requireView().findViewById(R.id.btn_open_notification_settings);
      TextView output = fragment.requireView().findViewById(R.id.core_notification_output);

      // 1. Recoverable denial (shouldShowRequestPermissionRationale = true)
      activity.rationale = true;
      fragment.handlePermissionResult(false);
      assertEquals(activity.getString(R.string.core_notif_denied), output.getText().toString());
      assertEquals(View.GONE, settingsBtn.getVisibility());

      // 2. Permanent denial / "don't ask again" (rationale = false)
      activity.rationale = false;
      fragment.handlePermissionResult(false);
      assertEquals(
          activity.getString(R.string.core_notif_denied_permanent), output.getText().toString());
      assertEquals(View.VISIBLE, settingsBtn.getVisibility());

      settingsBtn.performClick();
      ShadowActivity shadowActivity = Shadows.shadowOf(activity);
      Intent launched = shadowActivity.getNextStartedActivity();
      assertNotNull(launched);
      assertTrue(
          Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(launched.getAction())
              || Settings.ACTION_APPLICATION_DETAILS_SETTINGS.equals(launched.getAction()));

      // 3. Granted hides the Open Settings button and dispatches the notification
      Shadows.shadowOf((Application) ApplicationProvider.getApplicationContext())
          .grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
      fragment.requireView().findViewById(R.id.btn_send_notification).performClick();
      assertEquals(View.GONE, settingsBtn.getVisibility());
      assertTrue(output.getText().toString().contains("Dispatched notification"));
    }
  }

  @Test
  public void webGetExampleShowsSuccessAndErrorAndPreservesOutputAcrossRotation() throws Exception {
    ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
    ExecutorService serverPool = Executors.newSingleThreadExecutor();
    serverPool.submit(
        () -> {
          while (!server.isClosed()) {
            try (Socket client = server.accept();
                BufferedReader reader =
                    new BufferedReader(
                        new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                OutputStream out = client.getOutputStream()) {
              String line;
              while ((line = reader.readLine()) != null && !line.isEmpty()) {
                // Consume request headers
              }
              byte[] body = "{\"id\":1,\"title\":\"demo\"}".getBytes(StandardCharsets.UTF_8);
              String headers =
                  "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: "
                      + body.length
                      + "\r\nConnection: close\r\n\r\n";
              out.write(headers.getBytes(StandardCharsets.US_ASCII));
              out.write(body);
              out.flush();
            } catch (IOException ignored) {
              break;
            }
          }
        });

    try (ActivityController<HostTestActivity> controller =
        Robolectric.buildActivity(HostTestActivity.class).setup()) {
      HostTestActivity activity = controller.get();
      CoreFragment fragment =
          (CoreFragment) activity.getSupportFragmentManager().findFragmentByTag("core");
      assertNotNull(fragment);

      int port = server.getLocalPort();
      fragment.setWebRequestFactory(
          ignored -> WebRequest.get("http://127.0.0.1:" + port + "/todo"));

      View getBtn = fragment.requireView().findViewById(R.id.btn_web_get_example);
      TextView webOut = fragment.requireView().findViewById(R.id.core_web_output);

      getBtn.performClick();
      long deadline = System.currentTimeMillis() + 3000L;
      while (!webOut.getText().toString().contains("HTTP 200")
          && System.currentTimeMillis() < deadline) {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(20L);
      }
      assertTrue(webOut.getText().toString().contains("HTTP 200"));
      assertTrue(webOut.getText().toString().contains("demo"));
      assertTrue(getBtn.isEnabled());

      // Recreate activity to verify output TextView preservation across rotation
      controller.recreate();
      Shadows.shadowOf(Looper.getMainLooper()).idle();
      Fragment recreated = controller.get().getSupportFragmentManager().findFragmentByTag("core");
      assertNotNull(recreated);
      TextView restoredWebOut = recreated.requireView().findViewById(R.id.core_web_output);
      assertTrue(restoredWebOut.getText().toString().contains("HTTP 200"));

      // Verify error state when connecting to a closed port
      server.close();
      CoreFragment recreatedCore = (CoreFragment) recreated;
      recreatedCore.setWebRequestFactory(
          ignored -> WebRequest.get("http://127.0.0.1:" + port + "/todo"));
      View recreatedBtn = recreated.requireView().findViewById(R.id.btn_web_get_example);
      recreatedBtn.performClick();
      long errDeadline = System.currentTimeMillis() + 3000L;
      while (!restoredWebOut.getText().toString().contains("Request failed")
          && System.currentTimeMillis() < errDeadline) {
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        Thread.sleep(20L);
      }
      assertTrue(restoredWebOut.getText().toString().contains("Request failed"));
      assertTrue(recreatedBtn.isEnabled());
    } finally {
      server.close();
      serverPool.shutdownNow();
    }
  }
}
