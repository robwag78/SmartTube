package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowDriveReader.GroupBackup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class TubeFlowSyncActivity extends Activity {
    private static final String DRIVE_SESSION = "tubeflow-tv-drive-session";

    public static boolean hasSavedConnection(Context context) {
        File session = new File(context.getNoBackupFilesDir(), DRIVE_SESSION);
        return session.isFile() || new File(session.getPath() + ".bak").isFile();
    }

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private TextView message;
    private Button connect;
    private Button close;
    private Button disconnect;
    private AtomicFile savedConnection;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        savedConnection = new AtomicFile(new File(getNoBackupFilesDir(), DRIVE_SESSION));
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(42, 24, 42, 24);
        message = new TextView(this);
        message.setTextSize(20);
        message.setText(savedConnection.getBaseFile().isFile()
                ? "Google Drive ist verbunden. Du kannst deine Gruppen erneut abgleichen."
                : "Verbinde dasselbe Google-Konto wie in Chrome. Der TV liest die Gruppen aus der Pilotdatei.");
        layout.addView(message);
        connect = new Button(this);
        connect.setOnClickListener(view -> startConnection());
        layout.addView(connect);
        close = new Button(this);
        close.setText(android.R.string.cancel);
        close.setOnClickListener(view -> finish());
        layout.addView(close);
        disconnect = new Button(this);
        disconnect.setText("Konto trennen");
        disconnect.setOnClickListener(view -> {
            savedConnection.delete();
            message.setText("Drive-Verbindung auf diesem TV getrennt.");
            showConnectionButtons();
            connect.requestFocus();
        });
        layout.addView(disconnect);
        setContentView(layout);
        showConnectionButtons();
        connect.requestFocus();
    }

    private void startConnection() {
        connect.setEnabled(false);
        disconnect.setEnabled(false);
        message.setText("Google Drive wird vorbereitet…");
        worker.execute(() -> {
            try {
                String settings = readSetting("tubeflow-tv-pilot-client");
                if (settings == null || !settings.contains("\n")) {
                    update("Die private Pilot-Konfiguration fehlt. Bitte die Test-APK am Mac vorbereiten.", true);
                    return;
                }
                String[] credentials = settings.split("\n", 2);
                String clientId = credentials[0].trim();
                TubeFlowDeviceAuth auth = new TubeFlowDeviceAuth(clientId, credentials[1].trim());
                JSONObject connection = readConnection();
                if (connection != null && clientId.equals(connection.optString("clientId"))) {
                    String accessToken = auth.refresh(connection.getString("refreshToken"));
                    if (accessToken != null) {
                        loadGroups(accessToken, connection.getString("accountId"));
                        return;
                    }
                    savedConnection.delete();
                    update("Die Google-Freigabe ist abgelaufen. Verbinde dein Konto erneut.", true);
                    return;
                }
                TubeFlowDeviceAuth.DeviceCode code = auth.begin();
                update("Öffne am Handy oder Computer:\n" + code.verificationUrl
                        + "\n\nCode: " + code.userCode + "\n\nWarte hier auf die Bestätigung.", false);
                TubeFlowDeviceAuth.TokenResult token = awaitAuthorization(auth, code);
                if (token == null) {
                    return;
                }
                String account = TubeFlowDriveReader.accountId(token.accessToken);
                saveConnection(new JSONObject().put("clientId", clientId)
                        .put("accountId", account).put("refreshToken", token.refreshToken));
                loadGroups(token.accessToken, account);
            } catch (Exception error) {
                update("Die Verbindung oder der Drive-Abruf ist fehlgeschlagen. Prüfe das Konto und versuche es erneut.", true);
            }
        });
    }

    private void loadGroups(String accessToken, String account) throws Exception {
        update("Gruppenstände in Google Drive werden gesucht…", false);
        List<GroupBackup> backups = TubeFlowDriveReader.listGroupBackups(accessToken, account);
        if (backups.isEmpty()) {
            loadPilotGroups(accessToken, account);
            return;
        }
        runOnUiThread(() -> chooseGroupBackup(backups, accessToken, account));
    }

    private void chooseGroupBackup(List<GroupBackup> backups, String accessToken, String account) {
        if (isFinishing() || isDestroyed()) return;
        String[] labels = new String[backups.size() + 1];
        for (int i = 0; i < backups.size(); i++) {
            GroupBackup backup = backups.get(i);
            String device = "Home".equals(backup.device) ? "Zuhause" : "Arbeit";
            String date = backup.createdTime.length() >= 10 ? " · " + backup.createdTime.substring(0, 10) : "";
            labels[i] = device + date;
        }
        labels[backups.size()] = "Bisherige TV-Pilotdatei";
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Gruppenstand auswählen")
                .setItems(labels, (ignored, selected) -> {
                    update("Gruppen werden geladen…", false);
                    worker.execute(() -> {
                        try {
                            if (selected == backups.size()) {
                                loadPilotGroups(accessToken, account);
                            } else {
                                JSONObject snapshot = TubeFlowDriveReader.readGroupBackup(accessToken, backups.get(selected));
                                runOnUiThread(() -> showPreview(snapshot, labels[selected]));
                            }
                        } catch (Exception error) {
                            update("Dieser Gruppenstand konnte nicht geladen werden.", true);
                        }
                    });
                })
                .setNegativeButton(android.R.string.cancel, (ignored, button) -> restoreConnectionButtons())
                .create();
        dialog.setOnCancelListener(ignored -> restoreConnectionButtons());
        dialog.show();
    }

    private void restoreConnectionButtons() {
        showConnectionButtons();
        connect.setEnabled(true);
        connect.requestFocus();
    }

    private void loadPilotGroups(String accessToken, String account) throws Exception {
        JSONObject snapshot = TubeFlowDriveReader.readSnapshot(accessToken, account);
        if (snapshot == null) {
            update("Noch keine Pilotdatei gefunden. Prüfe das Google-Konto und die Übertragung aus Chrome.", true);
            return;
        }
        runOnUiThread(() -> showPreview(snapshot, "TV-Pilotdatei"));
    }

    private JSONObject readConnection() throws Exception {
        if (!savedConnection.getBaseFile().isFile()) {
            return null;
        }
        return new JSONObject(new String(savedConnection.readFully(), StandardCharsets.UTF_8));
    }

    private void saveConnection(JSONObject connection) throws IOException {
        FileOutputStream out = savedConnection.startWrite();
        try {
            out.write(connection.toString().getBytes(StandardCharsets.UTF_8));
            savedConnection.finishWrite(out);
        } catch (IOException error) {
            savedConnection.failWrite(out);
            throw error;
        }
    }

    private void showConnectionButtons() {
        boolean connected = savedConnection.getBaseFile().isFile();
        connect.setText(connected ? "Gruppen abgleichen" : "Google-Konto verbinden");
        disconnect.setVisibility(connected ? View.VISIBLE : View.GONE);
        disconnect.setEnabled(connected);
    }

    private TubeFlowDeviceAuth.TokenResult awaitAuthorization(TubeFlowDeviceAuth auth,
                                                               TubeFlowDeviceAuth.DeviceCode code) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + code.expiresInSeconds * 1000L;
        long delay = code.pollIntervalSeconds * 1000L;
        while (deadline - SystemClock.elapsedRealtime() > delay) {
            Thread.sleep(delay);
            TubeFlowDeviceAuth.TokenResult result = auth.poll(code);
            switch (result.state) {
                case CONNECTED: return result;
                case PENDING: break;
                case SLOW_DOWN: delay += 5000; break;
                case DENIED: update("Die Google-Freigabe wurde abgelehnt.", true); return null;
                case EXPIRED: update("Der Gerätecode ist abgelaufen.", true); return null;
            }
        }
        update("Der Gerätecode ist abgelaufen.", true);
        return null;
    }

    private void showPreview(JSONObject snapshot, String source) {
        if (isFinishing() || isDestroyed()) return;
        JSONArray groups = snapshot.optJSONArray("groups");
        JSONObject channels = snapshot.optJSONObject("channels");
        if (groups == null || channels == null) {
            update("Die Pilotdatei hat ein unbekanntes Format.", true);
            return;
        }
        StringBuilder preview = new StringBuilder().append(groups.length()).append(" Gruppen · ")
                .append(channels.length()).append(" Kanäle\n");
        for (int i = 0; i < Math.min(groups.length(), 12); i++) {
            JSONObject group = groups.optJSONObject(i);
            if (group != null) preview.append("\n").append(group.optString("name"));
        }
        if (groups.length() > 12) preview.append("\n…");
        message.setText(source + " gefunden. Neue Kanäle werden zu bestehenden Gruppen hinzugefügt.");
        AlertDialog previewDialog = new AlertDialog.Builder(this).setTitle("Gruppen aus Drive übernehmen?")
                .setMessage(preview).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Übernehmen", (dialog, button) -> applySnapshot(snapshot)).create();
        previewDialog.setOnDismissListener(dialog -> {
            if (connect.getVisibility() == View.VISIBLE) {
                restoreConnectionButtons();
            }
        });
        previewDialog.show();
    }

    private void applySnapshot(JSONObject snapshot) {
        try {
            ChannelGroupServiceWrapper service = ChannelGroupServiceWrapper.instance(this);
            TubeFlowGroupImport.Result result = TubeFlowGroupImport.mergeStream(
                    new ByteArrayInputStream(snapshot.toString().getBytes(StandardCharsets.UTF_8)), service);
            TubeFlowGroupImport.saveRules(this, result);
            BrowsePresenter presenter = BrowsePresenter.instance(this);
            for (ItemGroup group : result.groups) presenter.pinItem(Video.from(group));
            showImportResult(result);
        } catch (Exception error) {
            update("Die Gruppen konnten nicht übernommen werden.", true);
        }
    }

    private void showImportResult(TubeFlowGroupImport.Result result) {
        message.setText("Gruppenabgleich abgeschlossen\n\n"
                + "Neu übernommen: " + result.groups.size()
                + " · Aktualisiert: " + result.updated
                + " · Unverändert: " + result.existing
                + "\nNeue Kanäle in bestehenden Gruppen: " + result.addedChannels
                + "\nSmart Filters aus diesem Backup: " + result.activeRules
                + "\nLeere Gruppen: " + result.empty
                + " · Kanäle ohne gültige ID: " + result.unresolved
                + "\n\nDeine Gruppen findest du unter „Mein TV“.");
        connect.setVisibility(View.GONE);
        disconnect.setVisibility(View.GONE);
        close.setText("Fertig");
        close.requestFocus();
    }

    private String readSetting(String name) throws IOException {
        if (!getFileStreamPath(name).isFile()) return null;
        try (FileInputStream input = openFileInput(name);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[256];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (output.size() + count > 2048) throw new IOException("Invalid pilot configuration.");
                output.write(buffer, 0, count);
            }
            return output.toString("UTF-8").trim();
        }
    }

    private void update(String text, boolean enabled) {
        runOnUiThread(() -> {
            if (!isFinishing() && !isDestroyed()) {
                message.setText(text);
                connect.setEnabled(enabled);
                if (enabled) {
                    showConnectionButtons();
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
