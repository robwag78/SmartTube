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
import java.util.ArrayList;
import java.util.List;

public final class TubeFlowDriveReader {
    private static final String DRIVE = "https://www.googleapis.com/drive/v3/";
    private static final String FILE = "TubeFlow TV Sync Pilot.json";
    private static final String MARKER = "tv-sync-v1";
    private static final int LIMIT = 1024 * 1024;
    private static final int GROUP_BACKUP_LIMIT = 4 * LIMIT;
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

    public static List<GroupBackup> listGroupBackups(String accessToken, String expectedAccountId)
            throws IOException, JSONException {
        requireAccount(accessToken, expectedAccountId);
        List<GroupBackup> backups = new ArrayList<>();
        for (String device : new String[]{"Home", "Work"}) {
            String query = "trashed = false"
                    + " and appProperties has { key='tubeflow' and value='device-backup-v1' }"
                    + " and appProperties has { key='kind' and value='groups' }"
                    + " and appProperties has { key='device' and value='" + device + "' }";
            JSONArray files = get("files?spaces=drive&pageSize=1&orderBy=" + encode("createdTime desc")
                    + "&fields=" + encode("files(id,size,createdTime)") + "&q=" + encode(query), accessToken)
                    .getJSONArray("files");
            if (files.length() == 0) {
                continue;
            }
            JSONObject file = files.getJSONObject(0);
            backups.add(new GroupBackup(file.getString("id"), device, file.optString("createdTime"),
                    file.optLong("size", -1)));
        }
        return backups;
    }

    public static JSONObject readGroupBackup(String accessToken, GroupBackup backup)
            throws IOException, JSONException {
        if (backup.size <= 0 || backup.size > GROUP_BACKUP_LIMIT) {
            throw new IOException("The groups backup exceeds the supported size.");
        }
        return groupSnapshot(get("files/" + encode(backup.id) + "?alt=media", accessToken, GROUP_BACKUP_LIMIT));
    }

    static JSONObject groupSnapshot(JSONObject envelope) throws JSONException {
        if (!"tubeflow-full-v1".equals(envelope.optString("format"))
                || !"groups".equals(envelope.optString("kind"))) {
            throw new JSONException("Unsupported TubeFlow groups backup.");
        }
        JSONObject data = envelope.getJSONObject("data");
        JSONObject state = data.getJSONObject("tubeflow");
        return new JSONObject().put("format", "tubeflow-groups-v1")
                .put("groups", state.getJSONArray("groups"))
                .put("channels", state.getJSONObject("channels"))
                .put("tfLabsRulesV1", data.optJSONObject("tfLabsRulesV1"));
    }

    private static void requireAccount(String accessToken, String expectedAccountId) throws IOException, JSONException {
        if (expectedAccountId == null || !expectedAccountId.equals(accountId(accessToken))) {
            throw new IOException("The connected Google account has changed.");
        }
    }

    public static final class GroupBackup {
        private final String id;
        public final String device;
        public final String createdTime;
        private final long size;

        private GroupBackup(String id, String device, String createdTime, long size) {
            this.id = id;
            this.device = device;
            this.createdTime = createdTime;
            this.size = size;
        }
    }

    /** Returns the existing TubeFlow import payload, or null if the browser has not published it yet. */
    public static JSONObject readSnapshot(String accessToken, String expectedAccountId)
            throws IOException, JSONException {
        requireAccount(accessToken, expectedAccountId);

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
        return get(path, token, LIMIT);
    }

    private static JSONObject get(String path, String token, int limit) throws IOException, JSONException {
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
                    if (output.size() + count > limit) {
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
