package com.liskovsoft.smartyoutubetv2.common.utils;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TubeFlowNoticeFeed {
    private static final String FEED = "https://robwagner.org/wp-json/wp/v2/pages?slug=tubeflow-notifications&_fields=excerpt";
    private static final Pattern MARKER = Pattern.compile("TFNEWS1:([A-Za-z0-9_-]+)");
    private static final Pattern VERSION = Pattern.compile("[0-9]{1,6}(?:\\.[0-9]{1,6}){0,3}");
    private static final int MAX_BYTES = 128 * 1024;

    private TubeFlowNoticeFeed() {}

    public static List<Notice> fetch(String version, String language) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(FEED).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(8000);
        connection.setReadTimeout(8000);
        connection.setRequestProperty("Accept", "application/json");
        try {
            if (connection.getResponseCode() != 200) throw new IOException("Feed unavailable");
            try (InputStream input = connection.getInputStream(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int size;
                while ((size = input.read(buffer)) != -1) {
                    if (output.size() + size > MAX_BYTES) throw new IOException("Feed too large");
                    output.write(buffer, 0, size);
                }
                return parsePage(new String(output.toByteArray(), StandardCharsets.UTF_8), version, language,
                        System.currentTimeMillis());
            }
        } finally {
            connection.disconnect();
        }
    }

    static List<Notice> parsePage(String page, String version, String language, long now) throws Exception {
        JSONArray pages = new JSONArray(page);
        Matcher marker = MARKER.matcher(pages.getJSONObject(0).getJSONObject("excerpt").getString("rendered"));
        if (!marker.find() || !VERSION.matcher(version).matches()) throw new IOException("Unsupported feed");
        JSONObject data = new JSONObject(new String(Base64.decode(marker.group(1), Base64.URL_SAFE), StandardCharsets.UTF_8));
        if (data.optInt("schema") != 1) throw new IOException("Unsupported feed schema");
        JSONArray messages = data.getJSONArray("messages");
        List<Notice> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = messages.length() - 1; i >= 0; i--) {
            JSONObject item = messages.optJSONObject(i);
            if (item == null || !targetsTv(item.optJSONArray("platforms"))) continue;
            String id = item.optString("id");
            String title = localized(item.optJSONObject("title"), language);
            long start = parseTime(item.optString("start"));
            String endValue = item.isNull("end") ? "" : item.optString("end");
            long end = endValue.isEmpty() ? Long.MAX_VALUE : parseTime(endValue);
            String min = item.isNull("minVersion") ? "" : item.optString("minVersion");
            String max = item.isNull("maxVersion") ? "" : item.optString("maxVersion");
            boolean update = "update".equals(item.optString("type"));
            if (id.isEmpty() || title.isEmpty() || start < 0 || start > now || end <= now
                    || !inRange(version, min, max) || (update && max.isEmpty()) || !seen.add(id)) continue;
            result.add(new Notice(id, title, localized(item.optJSONObject("body"), language),
                    safeLink(item.isNull("link") ? "" : item.optString("link"), update), start, end, update));
        }
        Collections.sort(result, (left, right) -> Long.compare(right.start, left.start));
        return result;
    }

    private static boolean targetsTv(JSONArray platforms) {
        if (platforms == null) return false;
        for (int i = 0; i < platforms.length(); i++) {
            if ("tv".equals(platforms.optString(i))) return true;
        }
        return false;
    }

    private static String localized(JSONObject text, String language) {
        if (text == null) return "";
        String value = text.optString(language).trim();
        if (value.isEmpty()) value = text.optString("en").trim();
        return value.isEmpty() ? text.optString("de").trim() : value;
    }

    private static long parseTime(String value) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        ParsePosition position = new ParsePosition(0);
        Date parsed = format.parse(value, position);
        return parsed != null && position.getIndex() == value.length() ? parsed.getTime() : -1;
    }

    private static boolean inRange(String version, String min, String max) {
        return (min.isEmpty() || (VERSION.matcher(min).matches() && compare(version, min) >= 0))
                && (max.isEmpty() || (VERSION.matcher(max).matches() && compare(version, max) <= 0));
    }

    private static int compare(String left, String right) {
        String[] a = left.split("\\.");
        String[] b = right.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int order = Integer.compare(i < a.length ? Integer.parseInt(a[i]) : 0,
                    i < b.length ? Integer.parseInt(b[i]) : 0);
            if (order != 0) return order;
        }
        return 0;
    }

    private static String safeLink(String link, boolean update) {
        try {
            URI uri = URI.create(link);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
                    || uri.getUserInfo() != null || uri.getPort() != -1) return null;
            if (update && (!"github.com".equalsIgnoreCase(uri.getHost()) || uri.getPath() == null
                    || !uri.getPath().matches("(?i)/robwag78/SmartTube/releases(?:/tag/[A-Za-z0-9._-]+|/latest|/)?"))) return null;
            return uri.toASCIIString();
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static final class Notice {
        public final String id, title, body, link;
        public final boolean update;
        final long start;
        public final long end;

        Notice(String id, String title, String body, String link, long start, long end, boolean update) {
            this.id = id;
            this.title = title;
            this.body = body;
            this.link = link;
            this.start = start;
            this.end = end;
            this.update = update;
        }
    }
}
