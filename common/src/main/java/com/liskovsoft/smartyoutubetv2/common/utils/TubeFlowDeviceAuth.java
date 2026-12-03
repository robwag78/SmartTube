package com.liskovsoft.smartyoutubetv2.common.utils;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class TubeFlowDeviceAuth {
    private static final String GOOGLE = "https://oauth2.googleapis.com/";
    private static final String SCOPE = "https://www.googleapis.com/auth/drive.file";
    private final String clientId;
    private final String clientSecret;

    public TubeFlowDeviceAuth(String clientId, String clientSecret) {
        if (clientId == null || clientId.isEmpty() || clientSecret == null || clientSecret.isEmpty()) {
            throw new IllegalArgumentException("The private TV pilot configuration is missing.");
        }
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    public DeviceCode begin() throws IOException, JSONException {
        JSONObject data = post("device/code", "client_id=" + enc(clientId) + "&scope=" + enc(SCOPE));
        rejectError(data);
        return new DeviceCode(data.getString("device_code"), data.getString("user_code"),
                data.getString("verification_url"), data.getInt("expires_in"), Math.max(1, data.optInt("interval", 5)));
    }

    public TokenResult poll(DeviceCode code) throws IOException, JSONException {
        JSONObject data = post("token", "client_id=" + enc(clientId) + "&client_secret=" + enc(clientSecret)
                + "&device_code=" + enc(code.deviceCode)
                + "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code"));
        switch (data.optString("error")) {
            case "authorization_pending": return new TokenResult(State.PENDING, null, null);
            case "slow_down": return new TokenResult(State.SLOW_DOWN, null, null);
            case "access_denied": return new TokenResult(State.DENIED, null, null);
            case "expired_token": return new TokenResult(State.EXPIRED, null, null);
            default:
                rejectError(data);
                String access = data.getString("access_token");
                String refresh = data.getString("refresh_token");
                if (access.isEmpty() || refresh.isEmpty()) {
                    throw new IOException("Google returned an incomplete device authorization.");
                }
                return new TokenResult(State.CONNECTED, access, refresh);
        }
    }

    public String refresh(String refreshToken) throws IOException, JSONException {
        JSONObject data = post("token", "client_id=" + enc(clientId)
                + "&client_secret=" + enc(clientSecret) + "&refresh_token=" + enc(refreshToken)
                + "&grant_type=refresh_token");
        if ("invalid_grant".equals(data.optString("error"))) {
            return null;
        }
        rejectError(data);
        return data.getString("access_token");
    }

    private static JSONObject post(String endpoint, String parameters) throws IOException, JSONException {
        HttpURLConnection connection = (HttpURLConnection) new URL(GOOGLE + endpoint).openConnection();
        connection.setRequestMethod("POST");
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(15_000);
        connection.setReadTimeout(15_000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        try {
            byte[] body = parameters.getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(body.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(body);
            }
            int status = connection.getResponseCode();
            if (status >= 300 && status < 400) {
                throw new IOException("Unexpected redirect from Google authorization.");
            }
            try (InputStream input = status < 300 ? connection.getInputStream() : connection.getErrorStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                if (input == null) {
                    throw new IOException("Google authorization returned HTTP " + status + ".");
                }
                byte[] chunk = new byte[4096];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    if (output.size() + count > 32768) {
                        throw new IOException("Google authorization response is too large.");
                    }
                    output.write(chunk, 0, count);
                }
                JSONObject data = new JSONObject(output.toString("UTF-8"));
                if (status >= 300 && !data.has("error")) {
                    throw new IOException("Google authorization returned HTTP " + status + ".");
                }
                return data;
            }
        } finally {
            connection.disconnect();
        }
    }

    private static void rejectError(JSONObject data) throws IOException {
        if (data.has("error")) {
            throw new IOException("Google authorization failed.");
        }
    }

    private static String enc(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }

    public enum State { PENDING, SLOW_DOWN, DENIED, EXPIRED, CONNECTED }

    public static final class DeviceCode {
        private final String deviceCode;
        public final String userCode;
        public final String verificationUrl;
        public final int expiresInSeconds;
        public final int pollIntervalSeconds;

        private DeviceCode(String deviceCode, String userCode, String verificationUrl, int expiresInSeconds,
                           int pollIntervalSeconds) {
            this.deviceCode = deviceCode;
            this.userCode = userCode;
            this.verificationUrl = verificationUrl;
            this.expiresInSeconds = expiresInSeconds;
            this.pollIntervalSeconds = pollIntervalSeconds;
        }
    }

    public static final class TokenResult {
        public final State state;
        public final String accessToken;
        public final String refreshToken;

        private TokenResult(State state, String accessToken, String refreshToken) {
            this.state = state;
            this.accessToken = accessToken;
            this.refreshToken = refreshToken;
        }
    }
}
