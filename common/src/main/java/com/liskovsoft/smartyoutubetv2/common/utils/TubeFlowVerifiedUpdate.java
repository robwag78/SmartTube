package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import com.liskovsoft.smartyoutubetv2.common.R;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import io.reactivex.Single;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;

public final class TubeFlowVerifiedUpdate {
    private static final String PACKAGE = "org.tubeflow.tv";
    private static final String RELEASES = "https://github.com/robwag78/SmartTube/releases/";
    private static final String SIGNER = "139f3a039cb91f32129da4e56478d767e83e65540cd6de79f098a7f2b89c9b1a";
    private static final int MAX_MANIFEST = 16 * 1024;
    private static final long MAX_APK = 160L * 1024 * 1024;
    private static final AtomicBoolean DOWNLOADING = new AtomicBoolean();

    private static boolean automaticCheckStarted;

    private TubeFlowVerifiedUpdate() {}

    public static void check(Context context) {
        check(context, true);
    }

    public static void checkOnBrowseResume(Context context) {
        if (context == null || automaticCheckStarted || !canShow(context)) return;
        automaticCheckStarted = true;
        check(context, false);
    }

    private static void check(Context context, boolean manual) {
        if (!PACKAGE.equals(context.getPackageName())) return;
        Single.fromCallable(TubeFlowVerifiedUpdate::readManifest)
                .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(value -> showOffer(context, value, manual), error -> {
                    if (manual) showMessage(context, R.string.tubeflow_update_check_failed);
                });
    }

    private static void showOffer(Context context, String manifest, boolean manual) {
        if (!canShow(context) || (!manual && !hasWindowFocus(context))) return;
        if (manifest.isEmpty()) {
            if (manual) showMessage(context, R.string.tubeflow_update_unavailable);
            return;
        }
        try {
            Release release = parseManifest(manifest, installedVersion(context));
            if (release == null) {
                if (manual) showMessage(context, R.string.update_not_found);
                return;
            }
            new AlertDialog.Builder(context)
                    .setTitle(context.getString(R.string.tubeflow_update_offer, release.versionName))
                    .setMessage(R.string.tubeflow_update_offer_details)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.tubeflow_update_download, (dialog, button) -> download(context, release))
                    .show();
        } catch (Exception error) {
            if (manual) showMessage(context, R.string.tubeflow_update_check_failed);
        }
    }

    private static void download(Context context, Release release) {
        if (!canShow(context)) return;
        if (Build.VERSION.SDK_INT >= 26 && !context.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(context).setMessage(R.string.tubeflow_update_permission)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.tubeflow_update_settings, (dialog, button) -> {
                        try {
                            context.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + PACKAGE)));
                        } catch (RuntimeException error) {
                            showMessage(context, R.string.tubeflow_update_install_failed);
                        }
                    }).show();
            return;
        }
        if (!DOWNLOADING.compareAndSet(false, true)) return;
        AlertDialog progress = new AlertDialog.Builder(context)
                .setMessage(R.string.tubeflow_update_downloading).setCancelable(false).show();
        Single.fromCallable(() -> downloadAndVerify(context.getApplicationContext(), release))
                .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(apk -> {
                    DOWNLOADING.set(false);
                    progress.dismiss();
                    offerInstaller(context, apk);
                }, error -> {
                    DOWNLOADING.set(false);
                    progress.dismiss();
                    showMessage(context, R.string.tubeflow_update_verification_failed);
                });
    }

    private static void offerInstaller(Context context, File apk) {
        if (!canShow(context)) return;
        try {
            Uri uri = FileProvider.getUriForFile(context, PACKAGE + ".updates", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(android.content.ClipData.newRawUri("TubeFlow TV", uri));
            context.startActivity(intent);
        } catch (RuntimeException error) {
            showMessage(context, R.string.tubeflow_update_install_failed);
        }
    }

    private static boolean hasWindowFocus(Context context) {
        Activity activity = findActivity(context);
        return activity != null && activity.hasWindowFocus();
    }

    private static boolean canShow(Context context) {
        Activity activity = findActivity(context);
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static Activity findActivity(Context context) {
        while (context instanceof ContextWrapper && !(context instanceof Activity)) {
            Context base = ((ContextWrapper) context).getBaseContext();
            if (base == context) return null;
            context = base;
        }
        return context instanceof Activity ? (Activity) context : null;
    }

    private static void showMessage(Context context, int message) {
        if (!canShow(context)) return;
        try {
            new AlertDialog.Builder(context).setMessage(message).setPositiveButton(android.R.string.ok, null).show();
        } catch (android.view.WindowManager.BadTokenException ignored) {
            // The requesting screen is gone.
        }
    }

    private static String readManifest() throws Exception {
        HttpURLConnection connection = connect(URI.create(RELEASES + "latest/download/tubeflow-tv-update.json"));
        try {
            if (connection.getResponseCode() == 404) return "";
            requireResponse(connection);
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int size;
                while ((size = input.read(buffer)) != -1) {
                    if (output.size() + size > MAX_MANIFEST) throw new IOException("Manifest too large");
                    output.write(buffer, 0, size);
                }
                return new String(output.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally {
            connection.disconnect();
        }
    }

    static Release parseManifest(String data, long installed) throws Exception {
        JSONObject item = new JSONObject(data);
        String version = item.getString("versionName");
        long code = item.getLong("versionCode");
        String hash = item.getString("sha256");
        String filename = "TubeFlow-TV-" + version + "-signed.apk";
        if (item.getInt("schema") != 1 || !PACKAGE.equals(item.getString("packageName"))
                || !"release".equals(item.getString("purpose")) || !version.matches("[0-9]{1,6}(\\.[0-9]{1,6}){2}")
                || code <= 0 || code > Integer.MAX_VALUE || !hash.matches("[0-9a-f]{64}")
                || !SIGNER.equals(item.getString("signingCertificateSha256"))
                || !filename.equals(item.getString("filename"))
                || !item.getString("sourceCommit").matches("[0-9a-f]{40}")
                || !item.getString("smartTubeCommit").matches("[0-9a-f]{40}")) throw new IOException("Invalid release metadata");
        return code > installed ? new Release(version, code, hash, filename) : null;
    }

    private static File downloadAndVerify(Context context, Release release) throws Exception {
        File directory = new File(context.getCacheDir(), "tubeflow-updates");
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("No update cache");
        File[] cached = directory.listFiles();
        if (cached != null) {
            long limit = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1);
            for (File file : cached) {
                if (file.isFile() && file.lastModified() < limit) file.delete();
            }
        }
        File apk = File.createTempFile("tubeflow-", ".apk", directory);
        boolean valid = false;
        try {
            URI url = URI.create(RELEASES + "download/tubeflow-tv-v" + release.versionName + "/" + release.filename);
            HttpURLConnection connection = connect(url);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try {
                requireResponse(connection);
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(apk)) {
                    byte[] buffer = new byte[32 * 1024];
                    long total = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > MAX_APK) throw new IOException("APK too large");
                        digest.update(buffer, 0, count);
                        output.write(buffer, 0, count);
                    }
                }
            } finally {
                connection.disconnect();
            }
            if (!release.hash.equals(hex(digest.digest()))) throw new IOException("APK hash mismatch");
            verifyArchive(context, apk, release);
            valid = true;
            return apk;
        } finally {
            if (!valid) apk.delete();
        }
    }

    @SuppressWarnings("deprecation")
    private static void verifyArchive(Context context, File apk, Release release) throws Exception {
        int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
        PackageManager manager = context.getPackageManager();
        PackageInfo archive = manager.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
        PackageInfo installed = manager.getPackageInfo(PACKAGE, flags);
        if (archive == null || !PACKAGE.equals(archive.packageName)
                || !release.versionName.equals(archive.versionName) || release.code != versionCode(archive)
                || release.code <= versionCode(installed)
                || !hasExpectedSigner(installed) || !hasExpectedSigner(archive)) throw new IOException("APK identity mismatch");
    }

    @SuppressWarnings("deprecation")
    private static boolean hasExpectedSigner(PackageInfo info) throws Exception {
        Signature[] signatures = Build.VERSION.SDK_INT >= 28
                ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
        return signatures != null && signatures.length == 1
                && SIGNER.equals(hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray())));
    }

    private static long installedVersion(Context context) throws PackageManager.NameNotFoundException {
        return versionCode(context.getPackageManager().getPackageInfo(PACKAGE, 0));
    }

    @SuppressWarnings("deprecation")
    private static long versionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
    }

    private static String hex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        String alphabet = "0123456789abcdef";
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 255;
            chars[i * 2] = alphabet.charAt(value >>> 4);
            chars[i * 2 + 1] = alphabet.charAt(value & 15);
        }
        return new String(chars);
    }

    private static HttpURLConnection connect(URI url) throws Exception {
        for (int i = 0; i < 5; i++) {
            if (!isTrustedEndpoint(url)) throw new IOException("Untrusted update endpoint");
            HttpURLConnection connection = (HttpURLConnection) url.toURL().openConnection();
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            try {
                int status = connection.getResponseCode();
                if (status != 301 && status != 302 && status != 303 && status != 307 && status != 308) return connection;
                String location = connection.getHeaderField("Location");
                if (location == null) throw new IOException("Missing redirect");
                url = url.resolve(location);
            } catch (Exception error) {
                connection.disconnect();
                throw error;
            }
            connection.disconnect();
        }
        throw new IOException("Too many redirects");
    }

    static boolean isTrustedEndpoint(URI url) {
        if (!"https".equals(url.getScheme()) || url.getPort() != -1 || url.getUserInfo() != null || url.getFragment() != null) return false;
        String host = url.getHost();
        return ("github.com".equals(host) && url.getPath() != null
                && url.getPath().startsWith("/robwag78/SmartTube/releases/"))
                || "release-assets.githubusercontent.com".equals(host) || "objects.githubusercontent.com".equals(host);
    }

    private static void requireResponse(HttpURLConnection connection) throws IOException {
        if (connection.getResponseCode() != 200) throw new IOException("Update unavailable");
    }

    static final class Release {
        final String versionName, hash, filename;
        final long code;

        Release(String versionName, long code, String hash, String filename) {
            this.versionName = versionName;
            this.code = code;
            this.hash = hash;
            this.filename = filename;
        }
    }
}
