package com.liskovsoft.smartyoutubetv2.common.app.presenters.settings;

import android.app.Activity;
import android.content.Context;
import android.text.TextUtils;
import android.util.Log;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.schedulers.Schedulers;

public final class TubeFlowFeedInspector {
    private static final String TAG = "TubeFlowFeedInspector";
    private static final int TIMEOUT_SECONDS = 12;
    private static final int MAX_CONTINUATIONS_PER_SOURCE = 2;
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private TubeFlowFeedInspector() {}

    public static void start(Context context) {
        YouTubeServiceManager serviceManager = YouTubeServiceManager.instance();
        ContentService service = serviceManager.getContentService();
        boolean signedIn = serviceManager.getSignInService().isSigned();
        if (!RUNNING.compareAndSet(false, true)) {
            MessageHelpers.showMessage(context, "Feed Inspector läuft bereits.");
            return;
        }

        MessageHelpers.showMessage(context, "Feed Inspector misst vier Quellen und lädt begrenzt nach.");
        Observable.fromCallable(() -> measure(service, signedIn))
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .doFinally(() -> RUNNING.set(false))
                .subscribe(report -> showReport(context, report),
                        error -> MessageHelpers.showMessage(context, "Feed Inspector konnte nicht abgeschlossen werden."));
    }

    private static List<String> measure(ContentService service, boolean signedIn) {
        List<String> report = new ArrayList<>();
        report.add(signedIn ? "YouTube angemeldet" : "Ohne YouTube-Anmeldung");
        Log.i(TAG, "signed_in=" + signedIn + " continuation_limit=" + MAX_CONTINUATIONS_PER_SOURCE);
        Set<String> initialIds = new HashSet<>();
        Set<String> continuationIds = new HashSet<>();
        Set<String> refreshedIds = new HashSet<>();
        int initialUniqueTotal = 0;
        int refreshedUniqueTotal = 0;
        int comparisons = 0;
        for (String source : new String[] {"Home", "Sports", "Music", "Trending"}) {
            Sample initial = read(service, source, true);
            Sample refreshed = read(service, source, false);
            Set<String> newIds = new HashSet<>(refreshed.ids);
            newIds.removeAll(initial.ids);
            Set<String> newPages = new HashSet<>(initial.continued);
            newPages.removeAll(initial.ids);

            initialIds.addAll(initial.ids);
            continuationIds.addAll(initial.continued);
            refreshedIds.addAll(refreshed.ids);
            initialUniqueTotal += initial.ids.size();
            refreshedUniqueTotal += refreshed.ids.size();
            if (initial.error == null && refreshed.error == null) {
                comparisons++;
            }

            report.add(source);
            report.add("Reihen: " + initial.rows.size() + " · Videos: " + initial.videoCount
                    + " · Eindeutig: " + initial.ids.size() + " · Duplikate: " + (initial.videoCount - initial.ids.size()));
            report.add("Nachladen: " + initial.pages + " von " + initial.attempts + " erfolgreich · "
                    + newPages.size() + " zusätzliche eindeutige Videos");
            report.add(initial.error == null && refreshed.error == null
                    ? "Erneuter Abruf: " + refreshed.ids.size() + " eindeutige Videos · " + newIds.size() + " neu"
                    : "Abruf unvollständig · Vergleich nicht verfügbar");
            report.add("Metadaten: Titel " + initial.titles + " · Kanal " + initial.channels + " · Bild "
                    + initial.images + " · Datum " + initial.published + " · Länge " + initial.durations
                    + " · Gesehen " + initial.watched + " · Untertitel " + initial.summaries);
            if (!initial.rows.isEmpty()) {
                report.add("Themenreihen: " + TextUtils.join(" · ", initial.rows));
            }
            Log.i(TAG, source + " rows=" + initial.rows.size() + " videos=" + initial.videoCount
                    + " unique=" + initial.ids.size() + " duplicate=" + (initial.videoCount - initial.ids.size())
                    + " pages=" + initial.pages + "/" + initial.attempts + " added=" + newPages.size()
                    + " refresh_unique=" + refreshed.ids.size() + " refresh_new=" + newIds.size()
                    + " metadata_title=" + initial.titles + " metadata_channel=" + initial.channels
                    + " metadata_image=" + initial.images + " metadata_date=" + initial.published
                    + " metadata_length=" + initial.durations + " metadata_watched=" + initial.watched
                    + " metadata_summary=" + initial.summaries + " initial_error=" + initial.error
                    + " refresh_error=" + refreshed.error);
        }

        continuationIds.removeAll(initialIds);
        Set<String> refreshNew = new HashSet<>(refreshedIds);
        refreshNew.removeAll(initialIds);
        report.add("Gesamt");
        report.add("Startabruf: " + initialIds.size() + " eindeutige Videos · "
                + (initialUniqueTotal - initialIds.size()) + " Überschneidungen zwischen Quellen");
        report.add("Nachladen: " + continuationIds.size() + " Videos zusätzlich zum gesamten Startabruf");
        report.add("Zweiter Abruf: " + refreshedIds.size() + " eindeutige Videos · "
                + (refreshedUniqueTotal - refreshedIds.size()) + " Überschneidungen · "
                + (comparisons == 4 ? refreshNew.size() + " neu" : "Vergleich unvollständig"));
        Log.i(TAG, "total_unique=" + initialIds.size() + " source_overlaps=" + (initialUniqueTotal - initialIds.size())
                + " extra=" + continuationIds.size() + " refresh_unique=" + refreshedIds.size()
                + " refresh_new=" + (comparisons == 4 ? refreshNew.size() : -1) + " comparisons=" + comparisons);
        return report;
    }

    private static Sample read(ContentService service, String source, boolean continuePages) {
        Sample sample = new Sample();
        try {
            List<MediaGroup> rows = source(service, source).timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .first(Collections.emptyList()).blockingGet();
            for (MediaGroup row : rows) {
                if (row == null) {
                    continue;
                }
                sample.rows.add(TextUtils.isEmpty(row.getTitle()) ? "Ohne Titel" : row.getTitle() + " (" + countItems(row) + ")");
                sample.add(row, false);
            }
            if (continuePages) {
                for (MediaGroup row : rows) {
                    if (sample.attempts == MAX_CONTINUATIONS_PER_SOURCE) {
                        break;
                    }
                    if (row == null || TextUtils.isEmpty(row.getNextPageKey())) {
                        continue;
                    }
                    sample.attempts++;
                    try {
                        MediaGroup next = service.continueGroupObserve(row).timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                                .take(1).singleElement().blockingGet();
                        if (next != null) {
                            sample.pages++;
                            sample.add(next, true);
                        }
                    } catch (RuntimeException error) {
                        // Other rows and sources are still measurable if one continuation fails.
                    }
                }
            }
        } catch (RuntimeException error) {
            sample.error = error.getClass().getSimpleName();
        }
        return sample;
    }

    private static Observable<List<MediaGroup>> source(ContentService service, String source) {
        switch (source) {
            case "Home": return service.getHomeObserve();
            case "Sports": return service.getSportsObserve();
            case "Music": return service.getMusicObserve();
            default: return service.getTrendingObserve();
        }
    }

    private static int countItems(MediaGroup row) {
        List<MediaItem> items = row.getMediaItems();
        return items == null ? 0 : items.size();
    }

    private static void showReport(Context context, List<String> lines) {
        if (context instanceof Activity && (((Activity) context).isFinishing() || ((Activity) context).isDestroyed())) {
            return;
        }
        List<OptionItem> options = new ArrayList<>();
        for (String line : lines) {
            options.add(UiOptionItem.from(line));
        }
        AppDialogPresenter presenter = AppDialogPresenter.instance(context);
        presenter.appendStringsCategory("Messung", options);
        presenter.showDialog("Feed Inspector");
    }

    private static final class Sample {
        final List<String> rows = new ArrayList<>();
        final Set<String> ids = new HashSet<>();
        final Set<String> continued = new HashSet<>();
        int videoCount;
        int attempts;
        int pages;
        int titles;
        int channels;
        int images;
        int published;
        int durations;
        int watched;
        int summaries;
        String error;

        void add(MediaGroup group, boolean continuation) {
            List<MediaItem> items = group.getMediaItems();
            if (items == null) {
                return;
            }
            for (MediaItem item : items) {
                if (item == null || TextUtils.isEmpty(item.getVideoId())) {
                    continue;
                }
                if (continuation) {
                    continued.add(item.getVideoId());
                } else {
                    videoCount++;
                    ids.add(item.getVideoId());
                    if (!TextUtils.isEmpty(item.getTitle())) titles++;
                    if (!TextUtils.isEmpty(item.getChannelId())) channels++;
                    if (!TextUtils.isEmpty(item.getCardImageUrl())) images++;
                    if (item.getPublishedDate() > 0) published++;
                    if (item.getDurationMs() > 0) durations++;
                    if (item.getPercentWatched() >= 0) watched++;
                    if (!TextUtils.isEmpty(item.getSecondTitle())) summaries++;
                }
            }
        }
    }
}
