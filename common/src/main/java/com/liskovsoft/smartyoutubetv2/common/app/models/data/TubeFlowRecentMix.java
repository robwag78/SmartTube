package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public final class TubeFlowRecentMix {
    public static List<Video> mix(List<List<Video>> sources, int limit) {
        List<Video> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<Iterator<Video>> remaining = new ArrayList<>();
        for (List<Video> source : sources) {
            remaining.add(source.iterator());
        }
        while (!remaining.isEmpty() && result.size() < limit) {
            Iterator<Iterator<Video>> feeds = remaining.iterator();
            while (feeds.hasNext() && result.size() < limit) {
                Iterator<Video> feed = feeds.next();
                while (feed.hasNext()) {
                    Video video = feed.next();
                    if (video.videoId != null && !video.videoId.isEmpty() && seen.add(video.videoId)) {
                        result.add(video);
                        break;
                    }
                }
                if (!feed.hasNext()) {
                    feeds.remove();
                }
            }
        }
        return result;
    }

    private TubeFlowRecentMix() {}
}
