package com.liskovsoft.smartyoutubetv2.common.utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public final class TubeFlowDriveReader {
    private static final String DRIVE = "https://www.googleapis.com/drive/v3/";
    private static final String FILE = "TubeFlow TV Sync Pilot.json";
    private static final String MARKER = "tv-sync-v1";
    private static final int LIMIT = 1024 * 1024;
    private static final int TIMEOUT_MS = 15_000;

    private TubeFlowDriveReader() {}

    public static String accountId(String accessToken) throws IOException, JSONException {
        JSONObject user = get("about?fields=" + encode("user(permissionId)"), accessToken).getJSONObject("user");
        String accountId = user.getString("permissionId");
        if (accountId.isEmpty()) {
            throw new IOException("Drive did not identify the account.");
        }
        return accountId;
    }

    /** Returns the existing TubeFlow import payload, or null if the browser has not published it yet. */
    public static JSONObject readSnapshot(String accessToken, String expectedAccountId)
            throws IOException, JSONException {
        if (expectedAccountId == null || !expectedAccountId.equals(accountId(accessToken))) {
            throw new IOException("The connected Google account has changed.");
        }

        JSONObject listing = get("files?spaces=drive&pageSize=2&fields="
                + encode("files(id),nextPageToken") + "&q="
                + encode("name = '" + FILE + "' and trashed = false"
                        + " and appProperties has { key='tubeflow' and value='" + MARKER + "' }"), accessToken);
        JSONArray files = listing.getJSONArray("files");
        if (files.length() > 1 || !listing.optString("nextPageToken").isEmpty()) {
            throw new IOException("More than one TubeFlow sync file exists.");
        }
        if (files.length() == 0) {
            return null;
        }

        String fileId = files.getJSONObject(0).getString("id");
        JSONObject envelope = get("files/" + encode(fileId) + "?alt=media", accessToken);
        JSONObject snapshot = envelope.getJSONObject("snapshot");
        if (envelope.getInt("version") != 1
                || envelope.getString("writer").isEmpty()
                || !"tubeflow-groups-v1".equals(snapshot.getString("format"))) {
            throw new JSONException("Unsupported TubeFlow sync format.");
        }
        snapshot.getJSONArray("groups");
        snapshot.getJSONObject("channels");
        return snapshot;
    }

    private static JSONObject get(String path, String token) throws IOException, JSONException {
        if (token == null || token.trim().isEmpty()) {
            throw new IOException("Connect your Google account first.");
        }
        HttpURLConnection connection = (HttpURLConnection) new URL(DRIVE + path).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setRequestProperty("Authorization", "Bearer " + token);
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Drive read failed (HTTP " + status + ").");
            }
            try (InputStream input = connection.getInputStream();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (output.size() + count > LIMIT) {
                        throw new IOException("The TubeFlow sync response is too large.");
                    }
                    output.write(buffer, 0, count);
                }
                return new JSONObject(output.toString("UTF-8"));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String encode(String value) throws IOException {
        return URLEncoder.encode(value, "UTF-8");
    }
}
