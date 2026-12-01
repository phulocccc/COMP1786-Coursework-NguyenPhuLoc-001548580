package com.example.eventmanager;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Called on a background executor; credentials come from private device preferences. */
public final class CloudClient {
  private CloudClient() {}

  public static void upload(
      Context context, String url, String serviceToken, String uploadToken, JSONObject snapshot)
      throws Exception {
    ConnectivityManager manager =
        (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
    Network network = manager.getActiveNetwork();
    NetworkCapabilities caps = network == null ? null : manager.getNetworkCapabilities(network);
    if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
      throw new IllegalStateException(
          "No internet connection. Your local data is safe; reconnect and upload again.");
    URL endpoint = new URL(url.replaceAll("/+$", "") + "/api/sync");
    if (!"https".equals(endpoint.getProtocol()))
      throw new IllegalArgumentException("Cloud URL must use HTTPS.");
    HttpURLConnection connection = (HttpURLConnection) endpoint.openConnection();
    try {
      connection.setRequestMethod("PUT");
      connection.setConnectTimeout(15000);
      connection.setReadTimeout(20000);
      connection.setInstanceFollowRedirects(false);
      connection.setDoOutput(true);
      connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
      connection.setRequestProperty("OAI-Sites-Authorization", "Bearer " + serviceToken);
      connection.setRequestProperty("X-Admin-Token", uploadToken);
      byte[] bytes = snapshot.toString().getBytes(StandardCharsets.UTF_8);
      connection.setFixedLengthStreamingMode(bytes.length);
      try (java.io.OutputStream out = connection.getOutputStream()) {
        out.write(bytes);
      }
      int status = connection.getResponseCode();
      if (status == 401 || status == 403)
        throw new IllegalStateException(
            "Cloud access denied. Pair this device again from the cloud setup page.");
      if (status != 200)
        throw new IllegalStateException(
            "Upload failed (HTTP " + status + "). Your local data has been kept.");
      try (InputStream in = connection.getInputStream();
          ByteArrayOutputStream out = new ByteArrayOutputStream()) {
        byte[] buffer = new byte[4096];
        int count;
        while ((count = in.read(buffer)) != -1) {
          if (out.size() + count > 65536)
            throw new IllegalStateException("Unexpected cloud response.");
          out.write(buffer, 0, count);
        }
        JSONObject result = new JSONObject(out.toString("UTF-8"));
        if (!result.optBoolean("ok"))
          throw new IllegalStateException("The server did not confirm this upload.");
      }
    } finally {
      connection.disconnect();
    }
  }
}
