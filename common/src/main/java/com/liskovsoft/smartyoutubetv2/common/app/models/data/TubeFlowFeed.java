package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import com.liskovsoft.youtubeapi.service.data.YouTubeMediaItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.Locale;
import java.util.regex.Pattern;

/** Filters the metadata supplied with the existing group feed. */
public final class TubeFlowFeed {
    private static final long HOUR_MS = 3_600_000L;
    private static final Pattern BADGE = Pattern.compile("(?:[0-9]{1,3}:)?[0-9]{1,2}:[0-9]{2}");
    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");

    public int hours;
    public boolean unwatched;
    public boolean shortOnly;
    // 0 uses the view's default, 1 means newest, 2 means most viewed, 3 preserves the mix.
    public int sort;
    public JSONObject rule;

    public void apply(List<Video> videos, boolean mix) {
        List<Entry> matching = new ArrayList<>();
        List<Video> continuation = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        long now = System.currentTimeMillis();
        for (Video video : videos) {
            if (video.isContinuation()) {
                continuation.add(video);
                continue;
            }
            Entry entry = new Entry(video, now);
            long duration = durationMs(video);
            if ((hours > 0 && (entry.age < 0 || entry.age >= hours * HOUR_MS))
                    || (unwatched && video.percentWatched >= 90)
                    || (shortOnly && (duration <= 0 || duration >= 600_000))
                    || (rule != null && !matchesRule(video.getTitle(), duration, rule))) {
                continue;
            }
            if (video.videoId == null || seen.add(video.videoId)) matching.add(entry);
        }
        int order = sort != 0 ? sort : hours > 0 ? 2 : mix ? 3 : 1;
        if (order != 3) {
            Collections.sort(matching, (left, right) -> {
                if (order == 2) {
                    int popularity = Long.compare(right.views, left.views);
                    if (popularity != 0) return popularity;
                }
                return Long.compare(left.age < 0 ? Long.MAX_VALUE : left.age,
                        right.age < 0 ? Long.MAX_VALUE : right.age);
            });
        }
        videos.clear();
        for (Entry entry : matching) videos.add(entry.video);
        videos.addAll(continuation);
    }

    private static final class Entry {
        final Video video;
        final long age;
        final long views;

        Entry(Video video, long now) {
            this.video = video;
            long published = video.mediaItem == null ? 0 : video.mediaItem.getPublishedDate();
            age = published > 0 && published <= now ? now - published : -1;
            int count = video.mediaItem instanceof YouTubeMediaItem
                    ? ((YouTubeMediaItem) video.mediaItem).getViewCount() : -1;
            // The core leaves the count at zero when the feed has no statistics.
            views = count > 0 ? count : -1;
        }
    }

    private static long durationMs(Video video) {
        long duration = video.getDurationMs();
        if (duration > 0) return duration;
        String badge = video.badge;
        if (badge == null || !BADGE.matcher(badge).matches()) return -1;
        long seconds = 0;
        for (String part : badge.split(":")) seconds = seconds * 60 + Integer.parseInt(part);
        return seconds * 1000;
    }

    static boolean matchesRule(String title, long duration, JSONObject rule) {
        boolean smart = rule.optBoolean("smart");
        String text = smart ? phrase(title) : normalize(title);
        JSONArray include = rule.optJSONArray("include");
        if (include != null && include.length() > 0
                && !termsMatch(text, include, smart, "all".equals(rule.optString("match")))) return false;
        if (termsMatch(text, rule.optJSONArray("exclude"), smart, false)) return false;
        JSONArray groups = rule.optJSONArray("groups");
        if (groups != null) {
            for (int i = 0; i < groups.length(); i++) {
                JSONArray terms = groups.optJSONArray(i);
                if (terms != null && terms.length() > 0 && !termsMatch(text, terms, smart, false)) return false;
            }
        }
        long min = rule.optLong("minSeconds", -1);
        long max = rule.optLong("maxSeconds", -1);
        long seconds = duration / 1000;
        return (min < 0 && max < 0) || (duration > 0 && (min < 0 || seconds >= min)
                && (max < 0 || seconds <= max));
    }

    private static boolean termsMatch(String title, JSONArray terms, boolean smart, boolean all) {
        if (terms == null || terms.length() == 0) return false;
        for (int i = 0; i < terms.length(); i++) {
            String term = terms.optString(i);
            boolean found = !term.trim().isEmpty() && title.contains(smart ? phrase(term) : normalize(term));
            if (found != all) return found;
        }
        return all;
    }

    private static String normalize(CharSequence text) {
        return text == null ? "" : Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }

    private static String phrase(String text) {
        return " " + WORDS.matcher(normalize(text)).replaceAll(" ").trim() + " ";
    }
}
