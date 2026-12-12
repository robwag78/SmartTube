package com.liskovsoft.smartyoutubetv2.common.app.presenters;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowNoticeFeed;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowNoticeFeed.Notice;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowVerifiedUpdate;
import io.reactivex.Single;
import io.reactivex.schedulers.Schedulers;
import java.util.Locale;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.util.Pair;

import androidx.annotation.Nullable;

import com.liskovsoft.mediaserviceinterfaces.oauth.Account;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.locale.LocaleUtility;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.BrowseSection;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.SettingsItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.TubeFlowFeed;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.TubeFlowRecentMix;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowGroupImport;
import org.json.JSONArray;
import org.json.JSONObject;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.CategoryEmptyError;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.ErrorFragmentData;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.PasswordError;
import com.liskovsoft.smartyoutubetv2.common.app.models.errors.SignInError;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.service.VideoStateService.State;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.base.BasePresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.VideoActionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.ChannelUploadsMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.SectionMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.VideoMenuPresenter.VideoMenuCallback;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.SectionPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.interfaces.VideoGroupPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.misc.AppDataSourceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.BrowseProcessorManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager.AccountChangeListener;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.BlockedChannelData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowSyncActivity;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import io.reactivex.Observable;
import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.Disposable;

public class BrowsePresenter extends BasePresenter<BrowseView> implements SectionPresenter, VideoGroupPresenter, AccountChangeListener {
    private static final String TAG = BrowsePresenter.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static BrowsePresenter sInstance;
    private final List<BrowseSection> mSections;
    private final List<BrowseSection> mErrorSections;
    private final Map<Integer, Observable<MediaGroup>> mGridMapping;
    private final Map<Integer, Observable<List<MediaGroup>>> mRowMapping;
    private final Map<Integer, Callable<List<SettingsItem>>> mSettingsGridMapping;
    private final Map<Integer, Callable<List<Video>>> mLocalGridMappings;
    private VideoGroup mTubeFlowRecommendedRow;
    private final Map<String, Video> mTubeFlowRecommendations = new LinkedHashMap<>();
    private final Map<Integer, VideoGroup> mTubeFlowOtherHomeRows = new LinkedHashMap<>();
    private final Map<Integer, Set<String>> mTubeFlowVisibleHomeIds = new HashMap<>();
    private final Map<Integer, BrowseSection> mSectionsMapping;
    public static final int TUBEFLOW_NOTICES = -176523404;
    private List<Notice> mTubeFlowNotices = Collections.emptyList();
    private long mNoticeCheckAgain;
    private boolean mNoticeLoading;
    private boolean mNoticeError;
    public static final int TUBEFLOW_GROUPS = -176523403;
    private static final String TUBEFLOW_BACK = "tubeflow-groups-back";
    private static final String TUBEFLOW_FILTER = "tubeflow-groups-filter";
    public static final String TUBEFLOW_FOR_YOU = "tubeflow-groups-for-you";
    private static final int TUBEFLOW_MIX_VIDEO_LIMIT = 36;
    private static final int TUBEFLOW_MIX_SOURCE_LIMIT = 4;
    private final List<Video> mTubeFlowTrail = new ArrayList<>();
    private Video mTubeFlowFocus;
    private boolean mTubeFlowUnwatchedOnly;
    private boolean mTubeFlowHighlightsFirst;
    private final Map<String, TubeFlowFeed> mTubeFlowFeeds = new HashMap<>();
    private final AppDataSourceManager mDataSourcePresenter;
    private final BrowseProcessorManager mBrowseProcessor;
    private final List<Disposable> mActions;
    private final Runnable mRefreshSection = this::refresh;
    private BrowseSection mCurrentSection;
    private Video mCurrentVideo;
    private long mLastUpdateTimeMs = -1;
    private int mBootSectionIndex;
    private int mBootstrapSectionId = -1;

    private BrowsePresenter(Context context) {
        super(context);
        mDataSourcePresenter = AppDataSourceManager.instance();
        mSections = new ArrayList<>();
        mErrorSections = new ArrayList<>();
        mGridMapping = new HashMap<>();
        mRowMapping = new HashMap<>();
        mSettingsGridMapping = new HashMap<>();
        mLocalGridMappings = new HashMap<>();
        mSectionsMapping = new HashMap<>();
        MediaServiceManager.instance().addAccountListener(this);

        mBrowseProcessor = new BrowseProcessorManager(getContext(), this::syncItem);
        mActions = new ArrayList<>();

        initSectionMappings();
        updateChannelSorting();
        updatePlaylistsStyle();
    }

    public static BrowsePresenter instance(Context context) {
        if (sInstance == null) {
            sInstance = new BrowsePresenter(context);
        }

        sInstance.setContext(context);

        return sInstance;
    }

    public static void unhold() {
        sInstance = null;
    }

    @Override
    public void onViewInitialized() {
        super.onViewInitialized();

        if (getView() == null) {
            return;
        }

        updateSections();

        // Move default focus
        int selectedSectionIndex = findSectionIndex(mCurrentSection != null ? mCurrentSection.getId() : mBootstrapSectionId);
        mBootstrapSectionId = -1;
        getView().selectSection(selectedSectionIndex != -1 ? selectedSectionIndex : mBootSectionIndex, true);
    }

    @Override
    public void onViewPaused() {
        super.onViewPaused();

        saveSelectedItems();
    }

    @Override
    public void onViewResumed() {
        super.onViewResumed();

        refreshIfNeeded();
        if (isTubeFlow()) refreshTubeFlowNotices(false);
    }

    private void refreshIfNeeded() {
        if (getView() == null || !isHomeSection() || mLastUpdateTimeMs == -1 || System.currentTimeMillis() - mLastUpdateTimeMs < 3 * 60 * 60 * 1_000) {
            return;
        }

        Utils.testUrl("https://www.youtube.com", () -> refresh(false));
    }

    private void saveSelectedItems() {
        // Fix position reset when jumping between sections
        if (mCurrentVideo != null && mCurrentVideo.getPositionInsideGroup() == 0 && (System.currentTimeMillis() - mCurrentVideo.timestamp) < 10_000) {
            return;
        }

        if ((isSubscriptionsSection() && getGeneralData().isRememberSubscriptionsPositionEnabled()) ||
                (isPinnedSection() && getGeneralData().isRememberPinnedPositionEnabled())) {
            getGeneralData().setSelectedItem(mCurrentSection.getId(), mCurrentVideo);
        }
    }

    private void restoreSelectedItems() {
        if (getView() == null) {
            return;
        }

        if ((isSubscriptionsSection() && getGeneralData().isRememberSubscriptionsPositionEnabled()) ||
                (isPinnedSection() && getGeneralData().isRememberPinnedPositionEnabled())) {
            getView().selectSectionItem(getGeneralData().getSelectedItem(mCurrentSection.getId()));
        }
    }

    private void initSectionMappings() {
        initSectionMapping();

        initRowAndGridMapping();

        initSettingsGridMapping();
        initLocalGridMapping();
    }

    private void initSectionMapping() {
        String country = LocaleUtility.getCurrentLocale(getContext()).getCountry();
        int uploadsType = getMainUIData().isUploadsOldLookEnabled() ? BrowseSection.TYPE_GRID : BrowseSection.TYPE_MULTI_GRID;

        mSectionsMapping.put(MediaGroup.TYPE_HOME, new BrowseSection(MediaGroup.TYPE_HOME, getContext().getString(R.string.header_home), BrowseSection.TYPE_ROW, R.drawable.icon_home, false));
        mSectionsMapping.put(MediaGroup.TYPE_SHORTS, new BrowseSection(MediaGroup.TYPE_SHORTS, getContext().getString(R.string.header_shorts), BrowseSection.TYPE_SHORTS_GRID, R.drawable.icon_shorts));
        mSectionsMapping.put(MediaGroup.TYPE_TRENDING, new BrowseSection(MediaGroup.TYPE_TRENDING, getContext().getString(R.string.header_trending), BrowseSection.TYPE_ROW, R.drawable.icon_trending));
        mSectionsMapping.put(MediaGroup.TYPE_KIDS_HOME, new BrowseSection(MediaGroup.TYPE_KIDS_HOME, getContext().getString(R.string.header_kids_home), BrowseSection.TYPE_ROW, R.drawable.icon_kids_home));
        mSectionsMapping.put(MediaGroup.TYPE_SPORTS, new BrowseSection(MediaGroup.TYPE_SPORTS, getContext().getString(R.string.header_sports), BrowseSection.TYPE_ROW, R.drawable.icon_sports));
        mSectionsMapping.put(MediaGroup.TYPE_LIVE, new BrowseSection(MediaGroup.TYPE_LIVE, getContext().getString(R.string.badge_live), BrowseSection.TYPE_ROW, R.drawable.icon_live));
        mSectionsMapping.put(MediaGroup.TYPE_MY_VIDEOS, new BrowseSection(MediaGroup.TYPE_MY_VIDEOS, getContext().getString(R.string.my_videos), BrowseSection.TYPE_GRID, R.drawable.icon_playlist));
        mSectionsMapping.put(MediaGroup.TYPE_GAMING, new BrowseSection(MediaGroup.TYPE_GAMING, getContext().getString(R.string.header_gaming), BrowseSection.TYPE_ROW, R.drawable.icon_gaming));
        if (!Helpers.equalsAny(country, "RU", "BY")) {
            mSectionsMapping.put(MediaGroup.TYPE_NEWS, new BrowseSection(MediaGroup.TYPE_NEWS, getContext().getString(R.string.header_news), BrowseSection.TYPE_ROW, R.drawable.icon_news));
        }
        mSectionsMapping.put(MediaGroup.TYPE_MUSIC, new BrowseSection(MediaGroup.TYPE_MUSIC, getContext().getString(R.string.header_music), BrowseSection.TYPE_ROW, R.drawable.icon_music));
        mSectionsMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, new BrowseSection(MediaGroup.TYPE_CHANNEL_UPLOADS, getContext().getString(R.string.header_channels), uploadsType, R.drawable.icon_channels, false));
        mSectionsMapping.put(MediaGroup.TYPE_SUBSCRIPTIONS, new BrowseSection(MediaGroup.TYPE_SUBSCRIPTIONS, getContext().getString(R.string.header_subscriptions), BrowseSection.TYPE_GRID, R.drawable.icon_subscriptions, false));
        mSectionsMapping.put(MediaGroup.TYPE_HISTORY, new BrowseSection(MediaGroup.TYPE_HISTORY, getContext().getString(R.string.header_history), BrowseSection.TYPE_GRID, R.drawable.icon_history, true));
        mSectionsMapping.put(MediaGroup.TYPE_BLOCKED_CHANNELS,
                new BrowseSection(MediaGroup.TYPE_BLOCKED_CHANNELS, getContext().getString(R.string.header_blocked_channels), BrowseSection.TYPE_GRID, R.drawable.icon_blocked_channels, false));
        mSectionsMapping.put(MediaGroup.TYPE_USER_PLAYLISTS, new BrowseSection(MediaGroup.TYPE_USER_PLAYLISTS, getContext().getString(R.string.header_playlists), BrowseSection.TYPE_ROW, R.drawable.icon_playlist, false));
        mSectionsMapping.put(MediaGroup.TYPE_NOTIFICATIONS, new BrowseSection(MediaGroup.TYPE_NOTIFICATIONS, getContext().getString(R.string.header_notifications), BrowseSection.TYPE_GRID, R.drawable.icon_notification, false));
        mSectionsMapping.put(MediaGroup.TYPE_PLAYBACK_QUEUE, new BrowseSection(MediaGroup.TYPE_PLAYBACK_QUEUE, getContext().getString(R.string.playback_queue_category_title), BrowseSection.TYPE_GRID, R.drawable.icon_queue, false));

        if (getSidebarService().isSettingsSectionEnabled()) {
            mSectionsMapping.put(MediaGroup.TYPE_SETTINGS, new BrowseSection(MediaGroup.TYPE_SETTINGS, getContext().getString(R.string.header_settings), BrowseSection.TYPE_SETTINGS_GRID, R.drawable.icon_settings));
        }
    }

    private void initRowAndGridMapping() {
        mRowMapping.put(MediaGroup.TYPE_HOME, getContentService().getHomeObserve());
        mRowMapping.put(MediaGroup.TYPE_TRENDING, getContentService().getTrendingObserve());
        mRowMapping.put(MediaGroup.TYPE_KIDS_HOME, getContentService().getKidsHomeObserve());
        mRowMapping.put(MediaGroup.TYPE_SPORTS, getContentService().getSportsObserve());
        mRowMapping.put(MediaGroup.TYPE_LIVE, getContentService().getLiveObserve());
        mRowMapping.put(MediaGroup.TYPE_NEWS, getContentService().getNewsObserve());
        mRowMapping.put(MediaGroup.TYPE_MUSIC, getContentService().getMusicObserve());
        mRowMapping.put(MediaGroup.TYPE_GAMING, getContentService().getGamingObserve());
        mRowMapping.put(MediaGroup.TYPE_USER_PLAYLISTS, getContentService().getPlaylistRowsObserve());

        mGridMapping.put(MediaGroup.TYPE_SHORTS, getContentService().getShortsObserve());
        mGridMapping.put(MediaGroup.TYPE_SUBSCRIPTIONS, getContentService().getSubscriptionsObserve());
        mGridMapping.put(MediaGroup.TYPE_HISTORY, getContentService().getHistoryObserve());
        mGridMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, getContentService().getSubscribedChannelsByNewContentObserve());
        mGridMapping.put(MediaGroup.TYPE_NOTIFICATIONS, getNotificationsService().getNotificationItemsObserve());
        mGridMapping.put(MediaGroup.TYPE_MY_VIDEOS, getContentService().getMyVideosObserve());
    }

    private void initPinnedSections() {
        mSections.clear();

        Collection<Video> pinnedItems = getSidebarService().getPinnedItems();

        for (Video item : pinnedItems) {
            if (item != null) {
                if (item.sectionId == -1) { // pinned channel or playlist
                    BrowseSection section = createPinnedSection(item);
                    mSections.add(section);
                } else {
                    BrowseSection section = mSectionsMapping.get(item.sectionId);

                    if (section != null) {
                        mSections.add(section);
                    }
                }
            }
        }
        arrangeTubeFlowGroups();
    }

    private void arrangeTubeFlowGroups() {
        if (!isTubeFlow()) {
            return;
        }
        Helpers.removeIf(mSections, section -> section.getTubeFlowGroupDepth() >= 0);
        int index = 0;
        for (int i = 0; i < mSections.size(); i++) {
            if (mSections.get(i).getId() == MediaGroup.TYPE_HOME && mSections.get(i).isEnabled()) {
                index = i + 1;
                break;
            }
        }
        mSections.add(index, new BrowseSection(TUBEFLOW_GROUPS,
                getContext().getString(R.string.tubeflow_groups_title), BrowseSection.TYPE_GRID, R.drawable.icon_channels));
        mSections.add(index + 1, new BrowseSection(TUBEFLOW_NOTICES, tubeFlowNoticeTitle(),
                BrowseSection.TYPE_SETTINGS_GRID, R.drawable.icon_notification));
    }

    private List<Video> getTubeFlowGroups(String parent) {
        List<Video> result = new ArrayList<>();
        String prefix = parent.isEmpty() ? "TubeFlow: " : parent + " / ";
        List<Video> all = new ArrayList<>();
        SharedPreferences thumbnails = getTubeFlowThumbnails();
        for (ItemGroup group : ChannelGroupServiceWrapper.instance(getContext()).getChannelGroups()) {
            Video video = Video.from(group);
            if (isTubeFlowImportedGroup(video)) {
                video.cardImageUrl = thumbnails.getString(video.channelGroupId, video.cardImageUrl);
                all.add(video);
            }
        }
        for (Video video : all) {
            String title = video.getTitle();
            if (!title.startsWith(prefix)) {
                continue;
            }
            String child = title.substring(prefix.length());
            int separator = child.indexOf(" / ");
            if (separator < 0 || (parent.isEmpty() && !hasTubeFlowParent(title, all))) {
                result.add(video);
            }
        }
        Collections.sort(result, (left, right) -> {
            int favoriteOrder = Boolean.compare(isTubeFlowFavorite(right), isTubeFlowFavorite(left));
            if (favoriteOrder != 0) {
                return favoriteOrder;
            }
            int manualOrder = Integer.compare(getTubeFlowGroupPosition(left), getTubeFlowGroupPosition(right));
            return manualOrder != 0 ? manualOrder : left.getTitle().compareToIgnoreCase(right.getTitle());
        });
        return result;
    }

    private boolean hasTubeFlowParent(String title, List<Video> groups) {
        for (Video group : groups) {
            if (title.startsWith(group.getTitle() + " / ")) {
                return true;
            }
        }
        return false;
    }

    public boolean isTubeFlowFavorite(Video video) {
        return getContext().getSharedPreferences("tubeflow_favorites", 0)
                .getBoolean(video.channelGroupId, false);
    }

    public void toggleTubeFlowFavorite(Video video) {
        getContext().getSharedPreferences("tubeflow_favorites", 0).edit()
                .putBoolean(video.channelGroupId, !isTubeFlowFavorite(video)).apply();
        if (isSection(TUBEFLOW_GROUPS)) {
            refresh(false);
        }
    }

    private int getTubeFlowGroupPosition(Video video) {
        return getContext().getSharedPreferences("tubeflow_group_order", 0)
                .getInt(video.channelGroupId, Integer.MAX_VALUE);
    }

    public void moveTubeFlowGroup(Video video, int direction) {
        String title = video.getTitle();
        int split = title.lastIndexOf(" / ");
        List<Video> peers = getTubeFlowGroups(split < 0 ? "" : title.substring(0, split));
        for (int i = 0; i < peers.size(); i++) {
            if (!video.channelGroupId.equals(peers.get(i).channelGroupId)) {
                continue;
            }
            int destination = i + direction;
            if (destination < 0 || destination >= peers.size()
                    || isTubeFlowFavorite(peers.get(destination)) != isTubeFlowFavorite(video)) {
                return;
            }
            Collections.swap(peers, i, destination);
            android.content.SharedPreferences.Editor order = getContext()
                    .getSharedPreferences("tubeflow_group_order", 0).edit();
            for (int j = 0; j < peers.size(); j++) {
                order.putInt(peers.get(j).channelGroupId, j);
            }
            order.apply();
            mTubeFlowFocus = video;
            refresh(false);
            return;
        }
    }

    private void updateTubeFlowGroups(BrowseSection section) {
        Video current = mTubeFlowTrail.isEmpty() ? null : mTubeFlowTrail.get(mTubeFlowTrail.size() - 1);
        List<Video> cards = getTubeFlowGroups(current == null ? "" : current.getTitle());
        List<Video> sources = new ArrayList<>();
        if (current == null && !cards.isEmpty()) {
            ChannelGroupServiceWrapper service = ChannelGroupServiceWrapper.instance(getContext());
            for (Video card : cards) {
                String[] channelIds = service.findChannelIdsForGroup(card.channelGroupId);
                if (channelIds != null && channelIds.length > 0) {
                    sources.add(card);
                    if (sources.size() == TUBEFLOW_MIX_SOURCE_LIMIT) break;
                }
            }
        }
        if (!sources.isEmpty()) {
            Video forYou = new Video();
            forYou.title = getContext().getString(R.string.tubeflow_groups_for_you);
            List<String> sourceNames = new ArrayList<>();
            for (Video source : sources) sourceNames.add(getTubeFlowSectionTitle(source));
            forYou.secondTitle = getContext().getString(R.string.mirutube_mix_sources,
                    TextUtils.join(", ", sourceNames));
            forYou.channelGroupId = TUBEFLOW_FOR_YOU;
            cards.add(0, forYou);
        }
        if (current != null) {
            Video back = new Video();
            back.title = getContext().getString(R.string.tubeflow_groups_back);
            back.channelGroupId = TUBEFLOW_BACK;
            cards.add(0, back);
        }
        if (current != null || !sources.isEmpty()) {
            Video filter = new Video();
            filter.title = getContext().getString(R.string.tubeflow_video_filter_label,
                    tubeFlowFeedLabel(current));
            filter.channelGroupId = TUBEFLOW_FILTER;
            cards.add(1, filter);
        }
        VideoGroup group = VideoGroup.from(cards, section);
        group.setAction(VideoGroup.ACTION_REPLACE);
        group.setTitle(current == null ? section.getTitle() : getTubeFlowSectionTitle(current));
        getView().updateSection(group);
        if (mTubeFlowFocus != null) {
            getView().selectSectionItem(mTubeFlowFocus);
            mTubeFlowFocus = null;
        }
        getView().showProgressBar(false);
        if (current == null && cards.isEmpty()) {
            final boolean driveConnected = TubeFlowSyncActivity.hasSavedConnection(getContext());
            getView().showError(new ErrorFragmentData() {
                @Override
                public void onAction() {
                    Context context = getContext();
                    if (context != null) {
                        Intent intent = new Intent(context, TubeFlowSyncActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(intent);
                    }
                }

                @Override
                public String getMessage() {
                    return getContext().getString(driveConnected ? R.string.mirutube_groups_sync_hint
                            : R.string.tubeflow_import_groups_hint);
                }

                @Override
                public String getActionText() {
                    return getContext().getString(driveConnected ? R.string.mirutube_groups_sync_action
                            : R.string.mirutube_groups_connect_drive);
                }
            });
        } else if (current != null) {
            loadTubeFlowGroupVideos(section, current);
        } else {
            loadTubeFlowMix(section, sources);
        }
    }

    private void loadTubeFlowMix(BrowseSection section, List<Video> sources) {
        getView().showProgressBar(true);
        mActions.add(Observable.range(0, sources.size())
                .flatMap(index -> Observable.defer(() -> createPinnedGridAction(sources.get(index)))
                        .take(1)
                        .timeout(8, TimeUnit.SECONDS)
                        .map(mediaGroup -> new Pair<>(index, mediaGroup))
                        .onErrorReturnItem(new Pair<Integer, MediaGroup>(index, null)), false, 2)
                .toList()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(results -> {
                    if (getView() == null) {
                        return;
                    }
                    getView().showProgressBar(false);
                    Collections.sort(results, (left, right) -> Integer.compare(left.first, right.first));
                    List<List<Video>> feeds = new ArrayList<>();
                    for (Pair<Integer, MediaGroup> result : results) {
                        if (result.second == null) {
                            continue;
                        }
                        VideoGroup feed = VideoGroup.from(result.second, section);
                        rememberTubeFlowThumbnail(sources.get(result.first), feed);
                        feeds.add(feed.getVideos());
                    }
                    if (feeds.isEmpty() && !results.isEmpty()) {
                        onTubeFlowGroupLoadFailed();
                        return;
                    }
                    List<Video> candidates = TubeFlowRecentMix.mix(feeds, Integer.MAX_VALUE);
                    tubeFlowFeed(null).apply(candidates, true);
                    VideoGroup mix = VideoGroup.from(new ArrayList<>(candidates.subList(0,
                            Math.min(candidates.size(), TUBEFLOW_MIX_VIDEO_LIMIT))), section);
                    mix.setTitle(getContext().getString(R.string.tubeflow_groups_for_you));
                    showTubeFlowVideos(mix);
                }, error -> onTubeFlowGroupLoadFailed()));
    }


    private void loadTubeFlowGroupVideos(BrowseSection section, Video source) {
        getView().showProgressBar(true);
        mActions.add(createPinnedGridAction(source).subscribe(mediaGroup -> {
            if (getView() == null) {
                return;
            }
            getView().showProgressBar(false);
            VideoGroup videos = VideoGroup.from(mediaGroup, section);
            rememberTubeFlowThumbnail(source, videos);
            videos.applyTubeFlowFeed(tubeFlowFeed(source), false);
            showTubeFlowVideos(videos);
        }, error -> onTubeFlowGroupLoadFailed(), () -> {
            if (getView() != null) {
                getView().showProgressBar(false);
            }
        }));
    }

    private void showTubeFlowVideos(VideoGroup videos) {
        if (!videos.isEmpty()) {
            getView().updateSection(videos);
            mBrowseProcessor.process(videos);
        } else {
            MessageHelpers.showMessage(getContext(), R.string.tubeflow_no_matching_group_videos);
        }
    }

    private void onTubeFlowGroupLoadFailed() {
        if (getView() != null) {
            getView().showProgressBar(false);
            MessageHelpers.showMessage(getContext(), R.string.tubeflow_group_load_failed);
        }
    }

    private SharedPreferences getTubeFlowThumbnails() {
        return getContext().getSharedPreferences("tubeflow_group_thumbnails", Context.MODE_PRIVATE);
    }

    private void rememberTubeFlowThumbnail(Video source, VideoGroup videos) {
        SharedPreferences thumbnails = getTubeFlowThumbnails();
        for (Video video : videos.getVideos()) {
            String image = video.getCardImageUrl();
            if (video.videoId != null && image != null && image.startsWith("https://")) {
                if (!image.equals(thumbnails.getString(source.channelGroupId, null))) {
                    thumbnails.edit().putString(source.channelGroupId, image).apply();
                }
                return;
            }
        }
    }

    private Video tubeFlowCurrentGroup() {
        return mTubeFlowTrail.isEmpty() ? null : mTubeFlowTrail.get(mTubeFlowTrail.size() - 1);
    }

    private TubeFlowFeed tubeFlowFeed(Video group) {
        String key = group == null ? TUBEFLOW_FOR_YOU : group.channelGroupId;
        TubeFlowFeed options = mTubeFlowFeeds.get(key);
        if (options == null) {
            options = new TubeFlowFeed();
            mTubeFlowFeeds.put(key, options);
        }
        return options;
    }

    private String[] tubeFlowPeriodLabels() {
        return new String[]{getContext().getString(R.string.tubeflow_group_filter_all),
                getContext().getString(R.string.tubeflow_last_24),
                getContext().getString(R.string.tubeflow_last_3),
                getContext().getString(R.string.tubeflow_last_7)};
    }

    private String[] tubeFlowOrderLabels() {
        return new String[]{getContext().getString(R.string.tubeflow_order_auto),
                getContext().getString(R.string.tubeflow_order_newest),
                getContext().getString(R.string.tubeflow_order_views),
                getContext().getString(R.string.tubeflow_order_mix)};
    }

    private String tubeFlowFeedLabel(Video group) {
        TubeFlowFeed feed = tubeFlowFeed(group);
        String order = tubeFlowOrderLabels()[feed.sort != 0 ? feed.sort : feed.hours != 0 ? 2 : group == null ? 3 : 1];
        List<String> labels = new ArrayList<>();
        labels.add(order);
        if (feed.hours > 0) labels.add(tubeFlowPeriodLabels()[feed.hours == 24 ? 1 : feed.hours == 72 ? 2 : 3]);
        if (feed.unwatched) labels.add(getContext().getString(R.string.tubeflow_group_filter_unwatched));
        if (feed.shortOnly) labels.add(getContext().getString(R.string.tubeflow_filter_short));
        if (feed.rule != null) labels.add(feed.rule.optString("name"));
        return TextUtils.join(" · ", labels);
    }

    private void applyTubeFlowFeedChange(Video filter) {
        mTubeFlowFocus = filter;
        updateCurrentSection();
    }

    private void showTubeFlowFilter(Video filter) {
        Video group = tubeFlowCurrentGroup();
        TubeFlowFeed feed = tubeFlowFeed(group);
        JSONArray rules = TubeFlowGroupImport.getRules(getContext(), group == null ? null : group.channelGroupId);
        String[] options = new String[]{
                getContext().getString(R.string.tubeflow_filter_period),
                getContext().getString(R.string.tubeflow_filter_order),
                getContext().getString(R.string.tubeflow_group_filter_unwatched) + (feed.unwatched ? " ✓" : ""),
                getContext().getString(R.string.tubeflow_filter_short) + (feed.shortOnly ? " ✓" : ""),
                getContext().getString(R.string.tubeflow_filter_rules)
                        + (feed.rule == null ? "" : " · " + feed.rule.optString("name")),
                getContext().getString(R.string.tubeflow_filter_reset)};
        boolean hasRules = rules.length() > 0;
        List<String> visibleOptions = new ArrayList<>(java.util.Arrays.asList(options));
        if (!hasRules) visibleOptions.remove(4);
        new AlertDialog.Builder(getContext())
                .setTitle(tubeFlowFeedLabel(group))
                .setItems(visibleOptions.toArray(new String[0]), (dialog, selected) -> {
                    switch (!hasRules && selected == 4 ? 5 : selected) {
                        case 0:
                            new AlertDialog.Builder(getContext()).setTitle(options[0])
                                    .setItems(tubeFlowPeriodLabels(), (child, choice) -> {
                                        feed.hours = new int[]{0, 24, 72, 168}[choice];
                                        feed.sort = 0;
                                        applyTubeFlowFeedChange(filter);
                                    }).setNegativeButton(android.R.string.cancel, null).show();
                            break;
                        case 1:
                            String[] order = tubeFlowOrderLabels();
                            if (group != null) order = java.util.Arrays.copyOf(order, 3);
                            new AlertDialog.Builder(getContext()).setTitle(options[1])
                                    .setItems(order, (child, choice) -> {
                                        feed.sort = choice;
                                        applyTubeFlowFeedChange(filter);
                                    }).setNegativeButton(android.R.string.cancel, null).show();
                            break;
                        case 2:
                            feed.unwatched = !feed.unwatched;
                            applyTubeFlowFeedChange(filter);
                            break;
                        case 3:
                            feed.shortOnly = !feed.shortOnly;
                            applyTubeFlowFeedChange(filter);
                            break;
                        case 4:
                            showTubeFlowRules(filter, feed, rules);
                            break;
                        case 5:
                            mTubeFlowFeeds.remove(group == null ? TUBEFLOW_FOR_YOU : group.channelGroupId);
                            applyTubeFlowFeedChange(filter);
                            break;
                        default:
                            break;
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void showTubeFlowRules(Video filter, TubeFlowFeed feed, JSONArray rules) {
        AlertDialog.Builder dialog = new AlertDialog.Builder(getContext())
                .setTitle(R.string.tubeflow_filter_rules)
                .setNegativeButton(android.R.string.cancel, null);
        if (rules.length() == 0 && feed.rule == null) {
            dialog.setMessage(R.string.tubeflow_filter_no_rules).show();
            return;
        }
        String[] labels = new String[rules.length() + 1];
        labels[0] = getContext().getString(R.string.tubeflow_group_filter_all);
        for (int i = 0; i < rules.length(); i++) {
            JSONObject rule = rules.optJSONObject(i);
            labels[i + 1] = rule == null ? "" : rule.optString("name");
        }
        dialog.setItems(labels, (ignored, choice) -> {
            feed.rule = choice == 0 ? null : rules.optJSONObject(choice - 1);
            applyTubeFlowFeedChange(filter);
        }).show();
    }

    public boolean backFromTubeFlowGroup() {
        if (!isSection(TUBEFLOW_GROUPS) || mTubeFlowTrail.isEmpty() || getView() == null) {
            return false;
        }
        mTubeFlowFocus = mTubeFlowTrail.remove(mTubeFlowTrail.size() - 1);
        updateCurrentSection();
        return true;
    }

    private boolean isTubeFlow() {
        return "org.tubeflow.tv".equals(getContext().getPackageName());
    }

    private void initPinnedCallbacks() {
        Collection<Video> pinnedItems = getSidebarService().getPinnedItems();

        for (Video item : pinnedItems) {
            if (item != null && item.sectionId == -1) {
                createPinnedMapping(item);
            }
        }
    }

    private void initSettingsGridMapping() {
        mSettingsGridMapping.put(MediaGroup.TYPE_SETTINGS, () -> mDataSourcePresenter.getSettingItems(getContext()));
    }

    private void initLocalGridMapping() {
        mLocalGridMappings.put(MediaGroup.TYPE_PLAYBACK_QUEUE, () -> Playlist.instance().getAllReversed());
        mLocalGridMappings.put(MediaGroup.TYPE_BLOCKED_CHANNELS, this::getBlockedChannels);
    }

    private List<Video> getBlockedChannels() {
        BlockedChannelData blockedChannelData = BlockedChannelData.instance(getContext());
        List<Video> videos = new ArrayList<>();

        for (Pair<String, String> entry : blockedChannelData.getChannelIdsWithNames()) {
            Video video = new Video();
            video.channelId = entry.first;
            video.title = entry.second;
            videos.add(video);
        }

        return videos;
    }

    public void updateSections() {
        if (getView() == null) {
            return;
        }

        initPinnedData();

        refreshSections();
    }

    private void refreshSections() {
        if (getView() == null) {
            return;
        }

        // clean up (profile changed etc)
        getView().removeAllSections();

        int bootSectionId = getSidebarService().getBootSectionId();

        // Empty Home on first run fix. Switch to something non-empty.
        if (!isTubeFlow() && !getSignInService().isSigned() && VideoStateService.instance(getContext()).isEmpty()) {
            bootSectionId = MediaGroup.TYPE_MUSIC;
        }

        int index = 0;

        for (BrowseSection section : mErrorSections) {
            getView().addSection(index++, section);
        }

        for (BrowseSection section : mSections) { // contains sections and pinned items!
            if (section.getId() == MediaGroup.TYPE_SETTINGS) {
                section.setEnabled(true);
            }

            if (section.isEnabled()) {
                if (section.getId() == bootSectionId) {
                    mBootSectionIndex = index;
                }
                getView().addSection(index++, section);
            } else {
                getView().removeSection(section);
            }
        }

        // Refresh and restore last focus
        int selectedSectionIndex = findSectionIndex(mCurrentSection != null ? mCurrentSection.getId() : -1);
        getView().selectSection(selectedSectionIndex != -1 ? selectedSectionIndex : mBootSectionIndex, false);
    }

    private void initPinnedData() {
        initPinnedSections();
        initPinnedCallbacks();
        initPasswordSection();
    }

    private void sortSections() {
        // NOTE: Comparator.comparingInt API >= 24
        Collections.sort(mSections, (o1, o2) -> {
            return getSidebarService().getSectionIndex(o1.getId()) - getSidebarService().getSectionIndex(o2.getId());
        });
    }

    public void updateChannelSorting() {
        int sortingType = getMainUIData().getChannelCategorySorting();

        switch (sortingType) {
            case MainUIData.CHANNEL_SORTING_DEFAULT:
                mGridMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, getContentService().getSubscribedChannelsObserve());
                break;
            case MainUIData.CHANNEL_SORTING_NAME2:
            case MainUIData.CHANNEL_SORTING_NAME:
                mGridMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, getContentService().getSubscribedChannelsByNameObserve());
                break;
            case MainUIData.CHANNEL_SORTING_NEW_CONTENT:
                mGridMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, getContentService().getSubscribedChannelsByNewContentObserve());
                break;
            case MainUIData.CHANNEL_SORTING_LAST_VIEWED:
                mGridMapping.put(MediaGroup.TYPE_CHANNEL_UPLOADS, getContentService().getSubscribedChannelsByLastViewedObserve());
                break;
        }
    }

    public void updatePlaylistsStyle() {
        int playlistsStyle = getMainUIData().getPlaylistsStyle();

        switch (playlistsStyle) {
            case MainUIData.PLAYLISTS_STYLE_GRID:
                mRowMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS);
                mGridMapping.put(MediaGroup.TYPE_USER_PLAYLISTS, getContentService().getPlaylistsObserve());
                updateCategoryType(MediaGroup.TYPE_USER_PLAYLISTS, BrowseSection.TYPE_GRID);
                break;
            case MainUIData.PLAYLISTS_STYLE_ROWS:
                mGridMapping.remove(MediaGroup.TYPE_USER_PLAYLISTS);
                mRowMapping.put(MediaGroup.TYPE_USER_PLAYLISTS, getContentService().getPlaylistRowsObserve());
                updateCategoryType(MediaGroup.TYPE_USER_PLAYLISTS, BrowseSection.TYPE_ROW);
                break;
        }
    }

    private void updateCategoryType(int categoryId, int categoryType) {
        if (categoryType == -1 || categoryId == -1 || mSections == null) {
            return;
        }

        BrowseSection section = mSectionsMapping.get(categoryId);

        if (section != null) {
            section.setType(categoryType);
        }

        for (BrowseSection category : mSections) {
            if (category.getId() == categoryId) {
                category.setType(categoryType);
                break;
            }
        }
    }

    @Override
    public void onViewDestroyed() {
        super.onViewDestroyed();
        disposeActions();
        saveSelectedItems();
    }

    @Override
    public void onVideoItemSelected(Video item) {
        if (getView() == null) {
            return;
        }

        if (belongsToChannelUploadsMultiGrid(item)) {
            if (getMainUIData().isUploadsAutoLoadEnabled()) {
                updateChannelUploadsMultiGrid(item);
            } else {
                updateChannelUploadsMultiGrid(null); // clear
            }
        }

        mCurrentVideo = item;
    }

    @Override
    public void onVideoItemClicked(Video item) {
        if (getContext() == null) {
            return;
        }

        if (isTubeFlow() && TUBEFLOW_BACK.equals(item.channelGroupId)) {
            backFromTubeFlowGroup();
            return;
        }

        if (isSection(TUBEFLOW_GROUPS) && TUBEFLOW_FOR_YOU.equals(item.channelGroupId)) {
            return;
        }

        if (isSection(TUBEFLOW_GROUPS) && TUBEFLOW_FILTER.equals(item.channelGroupId)) {
            showTubeFlowFilter(item);
            return;
        }

        if (getView() != null && isTubeFlowImportedGroup(item)) {
            if (isSection(TUBEFLOW_GROUPS)) {
                mTubeFlowTrail.add(item);
                updateCurrentSection();
            } else {
                mTubeFlowTrail.clear();
                mTubeFlowTrail.add(item);
                getView().selectSection(findSectionIndex(TUBEFLOW_GROUPS), true);
            }
            return;
        }

        // Check that channels new look enabled and we're on the first columnAdd commentMore actions
        if (belongsToChannelUploadsMultiGrid(item)) {
            if (getMainUIData().isUploadsAutoLoadEnabled()) {
                VideoActionPresenter.instance(getContext()).apply(item);
            } else {
                updateChannelUploadsMultiGrid(item);
            }
        } else {
            VideoActionPresenter.instance(getContext()).apply(item);
        }
    }

    @Override
    public void onVideoItemLongClicked(Video item) {
        if (getContext() == null) {
            return;
        }

        if (isTubeFlow() && (TUBEFLOW_BACK.equals(item.channelGroupId)
                || TUBEFLOW_FILTER.equals(item.channelGroupId)
                || TUBEFLOW_FOR_YOU.equals(item.channelGroupId))) {
            return;
        }
        if (isTubeFlowImportedGroup(item)) {
            BrowseSection groupSection = createPinnedSection(item);
            SectionMenuPresenter.instance(getContext()).showMenu(groupSection);
            return;
        }

        if (belongsToChannelUploads(item)) { // We need to be sure we exactly on Channels section
            ChannelUploadsMenuPresenter.instance(getContext()).showMenu(item, (videoItem, action) -> {
                if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE) { // works with any uploads section look
                    removeItem(item);
                }
            });
        } else {
            VideoMenuPresenter.instance(getContext()).showMenu(item, (videoItem, action) -> {
                if (action == VideoMenuCallback.ACTION_REMOVE ||
                    action == VideoMenuCallback.ACTION_REMOVE_FROM_PLAYLIST ||
                    (action == VideoMenuCallback.ACTION_REMOVE_FROM_QUEUE && isPlaybackQueueSection())) {
                    removeItem(videoItem);
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isMultiGridChannelUploadsSection()) {
                    removeItem(mCurrentVideo);
                    VideoMenuPresenter.instance(getContext()).closeDialog();
                } else if (action == VideoMenuCallback.ACTION_UNSUBSCRIBE && isSubscriptionsSection()) {
                    removeItemAuthor(videoItem);
                    VideoMenuPresenter.instance(getContext()).closeDialog();
                } else if (action == VideoMenuCallback.ACTION_REMOVE_AUTHOR) {
                    removeItemAuthor(videoItem);
                }
            });
        }
    }

    @Override
    public void onScrollEnd(Video item) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.");
            return;
        }

        VideoGroup group = item.getGroup();
        if (isTubeFlow() && (isHomeSection() || isSection(TUBEFLOW_GROUPS))
                && (group == null || group.getMediaGroup() == null)) {
            return; // Local group cards have no remote continuation.
        }

        continueGroup(group);
    }

    @Override
    public void onSectionFocused(int sectionId) {
        if (sectionId != TUBEFLOW_GROUPS) {
            mTubeFlowTrail.clear();
            mTubeFlowFocus = null;
        }
        saveSelectedItems(); // save previous state
        mCurrentSection = findSectionById(sectionId);
        mCurrentVideo = null; // fast scroll through the sections (fix empty selected item)
        updateCurrentSection();
        restoreSelectedItems(); // Don't place anywhere else
    }

    @Override
    public void onSectionLongPressed(int sectionId) {
        SectionMenuPresenter.instance(getContext()).showMenu(findSectionById(sectionId));
    }

    @Override
    public boolean hasPendingActions() {
        return RxHelper.isAnyActionRunning(mActions);
    }

    public boolean isItemPinned(Video item) {
        Collection<Video> items = getSidebarService().getPinnedItems();

        return items.contains(item);
    }

    public void moveSectionUp(BrowseSection section) {
        mCurrentSection = section; // move current focus
        getSidebarService().moveSectionUp(section.getId());
        updateSections();
    }

    public void moveSectionDown(BrowseSection section) {
        mCurrentSection = section; // move current focus
        getSidebarService().moveSectionDown(section.getId());
        updateSections();
    }

    public void renameSection(BrowseSection section) {
        mCurrentSection = section; // move current focus
        getSidebarService().renameSection(section.getId(), section.getTitle());
        updateSections();
    }

    public void renameSection(Video section) {
        getSidebarService().renameSection(section.getId(), section.getTitle());
        updateSections();
    }

    public void enableAllSections(boolean enable) {
        enableSection(MediaGroup.TYPE_HISTORY, enable);
        enableSection(MediaGroup.TYPE_USER_PLAYLISTS, enable);
        enableSection(MediaGroup.TYPE_SUBSCRIPTIONS, enable);
        enableSection(MediaGroup.TYPE_CHANNEL_UPLOADS, enable);
        enableSection(MediaGroup.TYPE_GAMING, enable);
        enableSection(MediaGroup.TYPE_MUSIC, enable);
        enableSection(MediaGroup.TYPE_NEWS, enable);
        enableSection(MediaGroup.TYPE_HOME, enable);
        enableSection(MediaGroup.TYPE_TRENDING, enable);
        enableSection(MediaGroup.TYPE_SHORTS, enable);
    }

    public void enableSection(int sectionId, boolean enable) {
        getSidebarService().enableSection(sectionId, enable);

        if (!enable && mCurrentSection != null && mCurrentSection.getId() == sectionId) {
            mCurrentSection = findNearestSection(sectionId);
        }

        updateSections();
    }

    public void pinItem(Video item) {
        if (getView() == null) {
            return;
        }

        int idx = getSidebarService().addPinnedItem(item);
        if (isTubeFlow()) {
            updateSections();
            return;
        }

        createPinnedMapping(item);

        BrowseSection newSection = createPinnedSection(item);
        if (!mSections.contains(newSection)) {
            if (idx != -1) {
                mSections.add(idx, newSection);
            } else {
                mSections.add(newSection);
            }
        }
        getView().addSection(idx, newSection);
    }

    public void pinItem(String title, int resId, ErrorFragmentData data) {
        if (getView() == null) {
            return;
        }

        BrowseSection newSection = new BrowseSection(title.hashCode(), title, BrowseSection.TYPE_ERROR, resId, false, data);
        Helpers.removeIf(mErrorSections, section -> section.getId() == newSection.getId());
        mErrorSections.add(newSection);
        getView().addSection(0, newSection);
    }

    private void appendToSections(String title, int resId, ErrorFragmentData data) {
        int id = title.hashCode();
        Helpers.removeIf(mSections, section -> section.getId() == id);
        mSections.add(new BrowseSection(id, title, BrowseSection.TYPE_ERROR, resId, false, data));
    }

    public void unpinItem(Video item) {
        getSidebarService().removePinnedItem(item);
        getGeneralData().removeSelectedItem(item.getId());
        if (isTubeFlow()) {
            updateSections();
            return;
        }

        BrowseSection section = null;

        for (BrowseSection cat : mSections) {
            if (cat.getId() == item.getId()) {
                section = cat;
                break;
            }
        }

        mGridMapping.remove(item.getId());

        if (getView() != null) {
            getView().removeSection(section);
        }
    }

    public void refresh() {
        refresh(true);
    }

    public void refresh(boolean focusOnContent) {
        updateCurrentSection();
        if (focusOnContent && getView() != null) {
            getView().focusOnContent();
        }
    }

    private void updateRefreshTime() {
        mLastUpdateTimeMs = System.currentTimeMillis();
    }

    private void updateCurrentSection() {
        disposeActions();

        if (getView() == null || mCurrentSection == null) {
            return;
        }

        Log.d(TAG, "Update section %s", mCurrentSection.getTitle());
        updateSection(mCurrentSection);
    }

    private void updateSection(BrowseSection section) {
        if (section.getId() == TUBEFLOW_NOTICES) {
            updateSettingsGrid(section, this::tubeFlowNoticeItems);
            refreshTubeFlowNotices(false);
            return;
        }
        if (section.getId() == TUBEFLOW_GROUPS) {
            updateTubeFlowGroups(section);
            return;
        }
        switch (section.getType()) {
            case BrowseSection.TYPE_GRID:
            case BrowseSection.TYPE_SHORTS_GRID:
                if (mGridMapping.containsKey(section.getId())) {
                    Observable<MediaGroup> group = mGridMapping.get(section.getId());
                    updateVideoGrid(section, group, section.isAuthOnly());
                } else if (mLocalGridMappings.containsKey(section.getId())) {
                    Callable<List<Video>> localVideos = mLocalGridMappings.get(section.getId());
                    updateLocalGrid(section, localVideos);
                }
                break;
            case BrowseSection.TYPE_ROW:
                Observable<List<MediaGroup>> groups = mRowMapping.get(section.getId());
                if (isTubeFlow() && section.getId() == MediaGroup.TYPE_HOME && !getSignInService().isSigned()) {
                    groups = withGuestHomeFallback(groups);
                }
                updateVideoRows(section, groups, section.isAuthOnly());
                break;
            case BrowseSection.TYPE_SETTINGS_GRID:
                Callable<List<SettingsItem>> items = mSettingsGridMapping.get(section.getId());
                updateSettingsGrid(section, items);
                break;
            case BrowseSection.TYPE_MULTI_GRID:
                Observable<MediaGroup> group2 = mGridMapping.get(section.getId());
                updateVideoGrid(section, group2, 0, section.isAuthOnly());
                break;
            case BrowseSection.TYPE_ERROR:
                getView().showProgressBar(false);
                break;
        }

        updateRefreshTime();
    }

    private Observable<List<MediaGroup>> withGuestHomeFallback(Observable<List<MediaGroup>> home) {
        return guestHomeRows(home)
                .switchIfEmpty(Observable.defer(() -> guestHomeRows(getContentService().getTrendingObserve())))
                .switchIfEmpty(Observable.defer(() -> guestHomeRows(getContentService().getSportsObserve())
                        .map(rows -> Collections.singletonList(rows.get(0)))));
    }

    private Observable<List<MediaGroup>> guestHomeRows(Observable<List<MediaGroup>> source) {
        return source
                .onErrorResumeNext((Throwable error) ->
                        Helpers.containsAny(error.getMessage(), "fromNullable result is null")
                                ? Observable.empty() : Observable.error(error))
                .map(this::visibleMiruTubeHomeRows)
                .filter(rows -> !rows.isEmpty());
    }

    private List<MediaGroup> visibleMiruTubeHomeRows(List<MediaGroup> rows) {
        List<MediaGroup> visible = new ArrayList<>();
        for (MediaGroup row : rows) {
            String title = row.getTitle();
            if (!row.isEmpty() && row.getType() != MediaGroup.TYPE_LIVE
                    && !"Live".equalsIgnoreCase(title)
                    && !TextUtils.equals(title, getContext().getString(R.string.badge_live))) {
                visible.add(row);
            }
        }
        for (int i = 0; i < visible.size(); i++) {
            if (isRecommendedHomeShelf(visible.get(i), i)) {
                if (i > 0) visible.add(0, visible.remove(i));
                break;
            }
        }
        return visible;
    }

    public void openTubeFlowNotices() {
        if (getView() != null) getView().selectSection(findSectionIndex(TUBEFLOW_NOTICES), true);
        refreshTubeFlowNotices(true);
    }

    private SharedPreferences tubeFlowNoticePrefs() {
        return getContext().getSharedPreferences("tubeflow_notices", Context.MODE_PRIVATE);
    }

    private String tubeFlowNoticeTitle() {
        Set<String> read = tubeFlowNoticePrefs().getStringSet("read", Collections.emptySet());
        int unread = 0;
        long now = System.currentTimeMillis();
        for (Notice notice : mTubeFlowNotices) {
            if (notice.end > now && !read.contains(notice.id)) unread++;
        }
        String title = getContext().getString(R.string.tubeflow_notices);
        return unread == 0 ? title : title + " · " + unread;
    }

    private List<SettingsItem> tubeFlowNoticeItems() {
        List<SettingsItem> items = new ArrayList<>();
        Set<String> read = tubeFlowNoticePrefs().getStringSet("read", Collections.emptySet());
        long now = System.currentTimeMillis();
        for (Notice notice : mTubeFlowNotices) {
            if (notice.end <= now) continue;
            items.add(new SettingsItem((read.contains(notice.id) ? "" : "● ") + notice.title,
                    () -> showTubeFlowNotice(notice), R.drawable.icon_notification));
        }
        if (items.isEmpty()) {
            items.add(new SettingsItem(getContext().getString(mNoticeLoading
                    ? R.string.tubeflow_notices_loading : mNoticeError
                    ? R.string.tubeflow_notices_offline : R.string.tubeflow_notices_empty),
                    () -> refreshTubeFlowNotices(true), R.drawable.icon_notification));
        }
        return items;
    }

    private void refreshTubeFlowNotices(boolean force) {
        if (mNoticeLoading || (!force && SystemClock.elapsedRealtime() < mNoticeCheckAgain)) return;
        Context context = getContext();
        if (context == null || !isTubeFlow()) return;
        String version;
        try {
            version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException error) {
            return;
        }
        if (version == null) return;
        String language = Locale.getDefault().getLanguage();
        mNoticeLoading = true;
        updateTubeFlowNoticeSection();
        Single.fromCallable(() -> TubeFlowNoticeFeed.fetch(version, language))
                .subscribeOn(Schedulers.io()).observeOn(AndroidSchedulers.mainThread())
                .subscribe(notices -> {
                    mTubeFlowNotices = notices;
                    finishTubeFlowNoticeCheck(false);
                }, error -> finishTubeFlowNoticeCheck(true));
    }

    private void finishTubeFlowNoticeCheck(boolean error) {
        mNoticeLoading = false;
        mNoticeError = error;
        mNoticeCheckAgain = SystemClock.elapsedRealtime() + (error ? 10 : 360) * 60_000L;
        updateTubeFlowNoticeSection();
    }

    private void updateTubeFlowNoticeSection() {
        if (getContext() == null || getView() == null) return;
        BrowseSection section = findSectionById(TUBEFLOW_NOTICES);
        if (section == null) return;
        String title = tubeFlowNoticeTitle();
        if (!title.equals(section.getTitle())) {
            section.setTitle(title);
            getView().refreshSectionHeader(TUBEFLOW_NOTICES);
        }
        if (isSection(TUBEFLOW_NOTICES)) updateSettingsGrid(section, this::tubeFlowNoticeItems);
    }

    private void showTubeFlowNotice(Notice notice) {
        Context context = getContext();
        if (context == null) return;
        Set<String> read = new HashSet<>(tubeFlowNoticePrefs().getStringSet("read", Collections.emptySet()));
        read.add(notice.id);
        if (read.size() > 200) {
            Set<String> active = new HashSet<>();
            for (Notice current : mTubeFlowNotices) active.add(current.id);
            read.retainAll(active);
        }
        tubeFlowNoticePrefs().edit().putStringSet("read", read).apply();
        updateTubeFlowNoticeSection();
        AlertDialog.Builder dialog = new AlertDialog.Builder(context).setTitle(notice.title)
                .setMessage(notice.body).setNegativeButton(android.R.string.cancel, null);
        if (notice.update) {
            dialog.setNeutralButton(R.string.check_for_updates, (ignored, button) -> TubeFlowVerifiedUpdate.check(context));
        }
        if (notice.link != null) {
            dialog.setPositiveButton(R.string.tubeflow_notice_open_link, (ignored, button) -> {
                try {
                    context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(notice.link)));
                } catch (android.content.ActivityNotFoundException error) {
                    MessageHelpers.showLongMessage(context, notice.link);
                }
            });
        }
        dialog.show();
    }

    private void updateSettingsGrid(BrowseSection section, Callable<List<SettingsItem>> items) {
        getView().updateSection(SettingsGroup.from(Helpers.get(items), section));
        getView().showProgressBar(false);
    }

    private void updateLocalGrid(BrowseSection section, Callable<List<Video>> items) {
        VideoGroup videoGroup = VideoGroup.from(Helpers.get(items), section);
        videoGroup.setAction(VideoGroup.ACTION_REPLACE);
        videoGroup.setId(videoGroup.hashCode());
        videoGroup.setTitle(section.getTitle());
        getView().updateSection(videoGroup);
        getView().showProgressBar(false);
    }

    public boolean isTubeFlowHomeAvailable() {
        return getContext() != null && isTubeFlow();
    }

    public boolean isTubeFlowHomeEnabled() {
        return isTubeFlowHomeAvailable() && tubeFlowHomePreferences().getBoolean("enabled", false);
    }

    public void setTubeFlowHomeEnabled(boolean enabled) {
        if (!isTubeFlowHomeAvailable()) return;
        tubeFlowHomePreferences().edit().putBoolean("enabled", enabled).apply();
        resetTubeFlowHomeRows();
        if (isHomeSection()) updateCurrentSection();
    }

    private SharedPreferences tubeFlowHomePreferences() {
        return getContext().getSharedPreferences("tubeflow_home_labs", Context.MODE_PRIVATE);
    }

    public boolean canOpenTubeFlowRecommendations(Video video) {
        return isTubeFlowHomeEnabled() && isHomeSection() && video != null
                && isTubeFlowRecommendedRow(video.getGroup()) && !mTubeFlowRecommendations.isEmpty();
    }

    public void openTubeFlowRecommendations(Video video) {
        if (getView() != null && canOpenTubeFlowRecommendations(video)) {
            getView().showTubeFlowRecommendations(video);
        }
    }

    public List<Video> getTubeFlowRecommendations() {
        List<Video> items = new ArrayList<>();
        for (Video original : mTubeFlowRecommendations.values()) {
            Video video = Video.from(original);
            video.setGroup(null);
            items.add(video);
        }
        return items;
    }

    public MediaGroup getTubeFlowRecommendationsSource() {
        return mTubeFlowRecommendedRow == null ? null : mTubeFlowRecommendedRow.getMediaGroup();
    }

    public Observable<MediaGroup> loadTubeFlowRecommendationsPage(MediaGroup source) {
        return getContentService().continueGroupObserve(source);
    }

    private boolean isTubeFlowRecommendedRow(VideoGroup group) {
        return group != null && mTubeFlowRecommendedRow != null
                && mTubeFlowRecommendedRow.getId() == group.getId();
    }

    private boolean isRecommendedHomeShelf(MediaGroup group, int position) {
        String title = group.getTitle();
        return group.getType() == MediaGroup.TYPE_RECOMMENDED
                || TextUtils.equals(title, getContext().getString(R.string.suggestions))
                || "Recommended".equalsIgnoreCase(title) || "Empfohlen".equalsIgnoreCase(title)
                || (position == 0 && TextUtils.isEmpty(title));
    }

    private void resetTubeFlowHomeRows() {
        mTubeFlowRecommendedRow = null;
        mTubeFlowRecommendations.clear();
        mTubeFlowOtherHomeRows.clear();
        mTubeFlowVisibleHomeIds.clear();
    }

    private void showTubeFlowHomeRow(VideoGroup row) {
        if (isTubeFlowRecommendedRow(row)) {
            Set<String> added = new HashSet<>();
            for (Video video : row.getVideos()) {
                if (video.videoId != null && !mTubeFlowRecommendations.containsKey(video.videoId)) {
                    mTubeFlowRecommendations.put(video.videoId, video);
                    added.add(video.videoId);
                }
            }
            if (!added.isEmpty()) {
                for (VideoGroup other : mTubeFlowOtherHomeRows.values()) {
                    Set<String> shown = mTubeFlowVisibleHomeIds.get(other.getId());
                    List<Video> duplicates = new ArrayList<>();
                    for (Video video : other.getVideos()) {
                        if (added.contains(video.videoId) && shown.remove(video.videoId)) duplicates.add(video);
                    }
                    if (!duplicates.isEmpty()) {
                        getView().updateSection(other.withVisibleVideos(duplicates, VideoGroup.ACTION_REMOVE));
                    }
                }
            }
            getView().updateSection(row);
            mBrowseProcessor.process(row);
            return;
        }

        mTubeFlowOtherHomeRows.put(row.getId(), row);
        Set<String> shown = mTubeFlowVisibleHomeIds.get(row.getId());
        if (shown == null) {
            shown = new HashSet<>();
            mTubeFlowVisibleHomeIds.put(row.getId(), shown);
        }
        List<Video> visible = new ArrayList<>();
        for (Video video : row.getVideos()) {
            if (video.videoId == null || (!mTubeFlowRecommendations.containsKey(video.videoId)
                    && shown.add(video.videoId))) {
                visible.add(video);
            }
        }
        if (!visible.isEmpty()) {
            VideoGroup display = row.withVisibleVideos(visible, VideoGroup.ACTION_APPEND);
            getView().updateSection(display);
            mBrowseProcessor.process(display);
        }
    }

    private void updateVideoRows(BrowseSection section, Observable<List<MediaGroup>> groups, boolean authCheck) {
        Log.d(TAG, "loadRowsHeader: Start loading section: " + section.getTitle());

        authCheck(authCheck, () -> updateVideoRows(section, groups));
    }

    private void updateVideoGrid(BrowseSection section, Observable<MediaGroup> group, boolean authCheck) {
        updateVideoGrid(section, group, -1, authCheck);
    }

    private void updateVideoGrid(BrowseSection section, Observable<MediaGroup> group, int column, boolean authCheck) {
        Log.d(TAG, "loadMultiGridHeader: Start loading section: " + section.getTitle());

        authCheck(authCheck, () -> updateVideoGrid(section, group, column));
    }

    private void updateVideoRows(BrowseSection section, Observable<List<MediaGroup>> groups) {
        Log.d(TAG, "updateRowsHeader: Start loading section: " + section.getTitle());

        disposeActions();

        if (getView() == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?");
            getViewManager().startView(BrowseView.class);
            return;
        }
        
        getView().showProgressBar(true);

        VideoGroup firstGroup = VideoGroup.from(section);
        firstGroup.setAction(VideoGroup.ACTION_REPLACE);
        getView().updateSection(firstGroup);

        if (groups == null) {
            // No group. Maybe just clear.
            getView().showProgressBar(false);
            return;
        }

        boolean tubeFlowHome = isTubeFlowHomeEnabled() && section.getId() == MediaGroup.TYPE_HOME;
        if (tubeFlowHome) resetTubeFlowHomeRows();
        AtomicInteger groupIndex = new AtomicInteger(-1);
        Disposable updateAction = groups
                .subscribe(
                        mediaGroups -> {
                            getView().showProgressBar(false);

                            List<MediaGroup> rows = new ArrayList<>(mediaGroups);
                            filterHomeIfNeeded(rows);
                            if (isTubeFlow() && section.getId() == MediaGroup.TYPE_HOME) {
                                rows = visibleMiruTubeHomeRows(rows);
                            }

                            for (MediaGroup mediaGroup : rows) {
                                if (mediaGroup.isEmpty()) {
                                    Log.e(TAG, "loadRowsHeader: MediaGroup is empty. Group Name: " + mediaGroup.getTitle());
                                    continue;
                                }

                                VideoGroup videoGroup = VideoGroup.from(mediaGroup, section, groupIndex.incrementAndGet());

                                if (tubeFlowHome && mTubeFlowRecommendedRow == null
                                        && isRecommendedHomeShelf(mediaGroup, groupIndex.get())) {
                                    mTubeFlowRecommendedRow = videoGroup;
                                }
                                if (TextUtils.isEmpty(videoGroup.getTitle())) {
                                    videoGroup.setTitle(getContext().getString(R.string.suggestions));
                                }

                                applyTubeFlowVideoOptions(videoGroup, section);
                                if (tubeFlowHome) {
                                    showTubeFlowHomeRow(videoGroup);
                                } else {
                                    getView().updateSection(videoGroup);
                                    mBrowseProcessor.process(videoGroup);
                                }

                                continueGroupIfNeeded(videoGroup, false);
                            }
                        },
                        error -> {
                            Log.e(TAG, "updateRowsHeader error: %s", error.getMessage());
                            handleLoadError(error);
                        }, () -> handleLoadError(null));

        mActions.add(updateAction);
    }

    private void updateVideoGrid(BrowseSection section, Observable<MediaGroup> group, int column) {
        disposeActions();

        if (getView() == null) {
            Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?");
            getViewManager().startView(BrowseView.class);
            return;
        }

        Log.d(TAG, "updateGridHeader: Start loading section: " + section.getTitle());

        getView().showProgressBar(true);

        // Stay on the same group in case of multiple subscribe calls
        VideoGroup baseGroup = VideoGroup.from(section, column);
        baseGroup.setAction(VideoGroup.ACTION_REPLACE);
        getView().updateSection(baseGroup);

        if (group == null) {
            // No group. Maybe just clear.
            getView().showProgressBar(false);
            return;
        }

        Disposable updateAction = group
                .subscribe(
                        mediaGroup -> {
                            getView().showProgressBar(false);

                            if (getView() == null) {
                                Log.e(TAG, "Browse view has been unloaded from the memory. Low RAM?");
                                getViewManager().startView(BrowseView.class);
                                return;
                            }

                            VideoGroup videoGroup = VideoGroup.from(baseGroup, mediaGroup);
                            appendLocalHistory(videoGroup);
                            applyTubeFlowVideoOptions(videoGroup, section);
                            getView().updateSection(videoGroup);
                            mBrowseProcessor.process(videoGroup);

                            continueGroupIfNeeded(videoGroup);
                        },
                        error -> {
                            Log.e(TAG, "updateGridHeader error: %s", error.getMessage());
                            handleLoadError(error);
                        }, () -> handleLoadError(null));

        mActions.add(updateAction);
    }

    private void continueGroup(VideoGroup group) {
        continueGroup(group, true);
    }

    private void continueGroup(VideoGroup group, boolean showLoading) {
        if (getView() == null) {
            Log.e(TAG, "Can't continue group. The view is null.");
            return;
        }

        if (group == null) {
            Log.e(TAG, "Can't continue group. The group is null.");
            return;
        }

        if (getCurrentSection() != null && mLocalGridMappings.containsKey(getCurrentSection().getId())) {
            Log.d(TAG, "Local grid section doesn't assume a continuation...");
            return;
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle());

        // Small amount of items == small load time. Loading bar are useless?
        if (showLoading) {
            getView().showProgressBar(true);
        }

        MediaGroup mediaGroup = group.getMediaGroup();

        Observable<MediaGroup> continuation;

        //if (mediaGroup.getType() == MediaGroup.TYPE_SUGGESTIONS) { // Pinned playlist
        //    continuation = mItemService.continueGroupObserve(mediaGroup);
        //} else {
        //    continuation = getContentService().continueGroupObserve(mediaGroup);
        //}

        boolean tubeFlowHome = isTubeFlowHomeEnabled() && isHomeSection();
        continuation = getContentService().continueGroupObserve(mediaGroup);

        Disposable continueAction = continuation
                .subscribe(
                        continueGroup -> {
                            getView().showProgressBar(false);

                            VideoGroup videoGroup = VideoGroup.from(group, continueGroup);
                            applyTubeFlowVideoOptions(videoGroup, getCurrentSection());
                            if (tubeFlowHome && isHomeSection()) {
                                showTubeFlowHomeRow(videoGroup);
                            } else {
                                getView().updateSection(videoGroup);
                                mBrowseProcessor.process(videoGroup);
                            }

                            continueGroupIfNeeded(videoGroup, showLoading);
                        },
                        error -> {
                            Log.e(TAG, "continueGroup error: %s", error.getMessage());
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        },
                        () -> {
                            if (getView() != null) {
                                getView().showProgressBar(false);
                            }
                        }
                );

        mActions.add(continueAction);
    }

    private void authCheck(boolean check, Runnable callback) {
        if (!check) {
            callback.run();
            return;
        }

        getView().showProgressBar(true);

        if (getSignInService().isSigned()) {
            callback.run();
        } else if (getView() != null) {
            if (isHistorySection() && !VideoStateService.instance(getContext()).isEmpty()) {
                getView().showProgressBar(false);
                VideoGroup videoGroup = VideoGroup.from(getCurrentSection());
                appendLocalHistory(videoGroup);
                getView().updateSection(videoGroup);
            } else {
                getView().showProgressBar(false);
                getView().showError(new SignInError(getContext()));
            }
        }
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    private void continueGroupIfNeeded(VideoGroup group) {
        continueGroupIfNeeded(group, true);
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    private void continueGroupIfNeeded(VideoGroup group, boolean showLoading) {
        if (MediaServiceManager.instance().shouldContinueTheGroup(getContext(), group, isGridSection())) {
            continueGroup(group, showLoading);
        }
    }

    private void disposeActions() {
        RxHelper.disposeActions(mActions);
        Utils.removeCallbacks(mRefreshSection);
        mLastUpdateTimeMs = -1;
        mBrowseProcessor.dispose();
    }

    private void updateChannelUploadsMultiGrid(Video item) {
        if (mCurrentSection == null) {
            return;
        }

        updateVideoGrid(mCurrentSection, ChannelUploadsPresenter.instance(getContext()).obtainUploadsObservable(item), 1, false);
    }

    private boolean belongsToChannelUploadsMultiGrid(Video item) {
        return isMultiGridChannelUploadsSection() && belongsToChannelUploads(item);
    }

    private boolean belongsToChannelUploads(Video item) {
        return item.belongsToChannelUploads() && !item.hasVideo();
    }

    @Nullable
    public BrowseSection getCurrentSection() {
        return mCurrentSection;
    }

    private BrowseSection findSectionById(int sectionId) {
        for (BrowseSection section : mErrorSections) {
            if (section.getId() == sectionId) {
                return section;
            }
        }

        for (BrowseSection section : mSections) {
            if (section.getId() == sectionId) {
                return section;
            }
        }

        return null;
    }

    private int findSectionIndex(int sectionId) {
        if (sectionId == -1) {
            return -1;
        }

        int sectionIndex = -1;

        for (BrowseSection section : mErrorSections) {
            if (section.isEnabled()) {
                sectionIndex++;
                if (section.getId() == sectionId) {
                    return sectionIndex;
                }
            }
        }

        for (BrowseSection section : mSections) {
            if (section.isEnabled()) {
                sectionIndex++;
                if (section.getId() == sectionId) {
                    return sectionIndex;
                }
            }
        }

        return -1;
    }

    private BrowseSection findNearestSection(int sectionId) {
        BrowseSection result = findNearestSection(mErrorSections, sectionId);

        if (result == null) {
            result = findNearestSection(mSections, sectionId);
        }

        return result;
    }

    private BrowseSection findNearestSection(List<BrowseSection> sections, int sectionId) {
        BrowseSection result = null;
        BrowseSection previousSection = null;
        boolean found = false;
        for (BrowseSection section : sections) {
            if (section.getId() == sectionId) {
                found = true;
                continue;
            }
            if (section.isEnabled()) {
                if (found) {
                    result = section;
                    break;
                }
                previousSection = section;
            }
        }

        return result != null ? result : previousSection;
    }

    private void filterHomeIfNeeded(List<MediaGroup> mediaGroups) {
        if (mediaGroups == null || !isHomeSection()) {
            return;
        }

        Helpers.removeIf(mediaGroups, value -> Helpers.containsAny(
                value.getTitle(),
                "Primetime", // Free movies and shows row
                "News", // Top news
                "news", // Top news
                "NBA TV", // Sports
                "The Life of a Showgirl", // Taylor Swift ADS
                "FIFA", // Sports (FIFA World Cup 2026™)
                "FORMULA 1" // Sports (FORMULA 1 BRITISH GRAND PRIX)
        ) || Helpers.equalsAny(
                value.getTitle(),
                //getContext().getString(R.string.news_row_name),
                getContext().getString(R.string.breaking_news_row_name),
                getContext().getString(R.string.covid_news_row_name)
        ));
    }

    private int moveToTopIfNeeded(MediaGroup mediaGroup) {
        if (mediaGroup == null) {
            return -1;
        }

        return Helpers.equalsAny(mediaGroup.getTitle(), getContext().getString(R.string.trending_row_name)) ? 0 : -1;
    }

    private Observable<MediaGroup> createPinnedGridAction(Video item) {
        if (item.channelGroupId != null) {
            return getContentService().getRssFeedObserve(ChannelGroupServiceWrapper.instance(getContext()).findChannelIdsForGroup(item.channelGroupId));
        }

        return ChannelUploadsPresenter.instance(getContext()).obtainUploadsObservable(item);
    }

    private Observable<List<MediaGroup>> createPinnedRowAction(Video item) {
        return ChannelPresenter.instance(getContext()).obtainChannelObservable(item.channelId);
    }

    /**
     * Is Channels new look enabled?
     */
    public boolean isMultiGridChannelUploadsSection() {
        return mCurrentSection != null && mCurrentSection.getType() == BrowseSection.TYPE_MULTI_GRID && mCurrentSection.getId() == MediaGroup.TYPE_CHANNEL_UPLOADS;
    }

    public boolean isSettingsSection() {
        return isSection(MediaGroup.TYPE_SETTINGS);
    }

    public boolean isPlaylistsSection() {
        return isSection(MediaGroup.TYPE_USER_PLAYLISTS);
    }

    public boolean isHomeSection() {
        return isSection(MediaGroup.TYPE_HOME);
    }

    public boolean isHistorySection() {
        return isSection(MediaGroup.TYPE_HISTORY);
    }

    public boolean isSubscriptionsSection() {
        return isSection(MediaGroup.TYPE_SUBSCRIPTIONS);
    }
    
    public boolean isPlaybackQueueSection() {
        return isSection(MediaGroup.TYPE_PLAYBACK_QUEUE);
    }

    public boolean isPinnedSection() {
        return mCurrentSection != null && isPinnedId(mCurrentSection.getId());
    }

    private boolean isPinnedId(int id) {
        return id > 100;
    }

    private boolean isSection(int sectionId) {
        return mCurrentSection != null && mCurrentSection.getId() == sectionId;
    }

    public void selectSection(int sectionId) {
        getViewManager().startView(BrowseView.class); // focus view

        if (getView() == null) {
            mBootstrapSectionId = sectionId;
            return;
        }

        int sectionIndex = findSectionIndex(sectionId);

        if (sectionIndex == -1) {
            enableSection(sectionId, true);
            sectionIndex = findSectionIndex(sectionId);
            getSidebarService().enableSection(sectionId, false); // enable temporally (till restart)
        }

        if (sectionIndex != -1) {
            getView().selectSection(sectionIndex, true);
        }
    }

    public boolean inForeground() {
        return getViewManager().getTopView() == BrowseView.class;
    }

    private boolean isGridSection() {
        return mCurrentSection != null && mCurrentSection.getType() != BrowseSection.TYPE_ROW;
    }

    @Override
    public void onAccountChanged(Account account) {
        Log.d(TAG, "On account changed");

        if (getView() == null) {
            return;
        }

        initSectionMappings();
        updateChannelSorting();
        updatePlaylistsStyle();
        updateSections();
    }

    public Video getCurrentVideo() {
        return mCurrentVideo;
    }

    private void initPasswordSection() {
        AccountsData accountsData = AccountsData.instance(getContext());
        if (accountsData.getAccountPassword() == null || accountsData.isPasswordAccepted()) {
            return;
        }

        mSections.clear();
        appendToSections(getContext().getString(R.string.header_notifications), R.drawable.icon_notification, new PasswordError(getContext()));
    }

    private void createPinnedMapping(Video item) {
        if (enableRows(item)) {
            mRowMapping.put(item.getId(), createPinnedRowAction(item));
        } else {
            mGridMapping.put(item.getId(), createPinnedGridAction(item));
        }
    }

    private BrowseSection createPinnedSection(Video item) {
        BrowseSection section = new BrowseSection(
                item.getId(), getTubeFlowSectionTitle(item), enableRows(item) ? BrowseSection.TYPE_ROW : BrowseSection.TYPE_GRID, R.drawable.icon_pin, item.getCardImageUrl(), false, item);
        if (isTubeFlowImportedGroup(item)) {
            section.setTubeFlowGroupDepth(item.getTitle().split(" / ", -1).length - 1);
        }
        return section;
    }

    public boolean isTubeFlowImportedGroup(Video item) {
        return isTubeFlow() && item != null && item.channelGroupId != null
                && item.getTitle() != null && item.getTitle().startsWith("TubeFlow: ");
    }

    public boolean isTubeFlowHighlightsFirst() {
        return mTubeFlowHighlightsFirst;
    }

    public void toggleTubeFlowHighlightsFirst() {
        mTubeFlowHighlightsFirst = !mTubeFlowHighlightsFirst;
        refresh(false);
    }

    private void orderTubeFlowVideos(VideoGroup group) {
        if (mTubeFlowHighlightsFirst) {
            group.prioritizeTubeFlowHighlights();
        }
    }

    public boolean isTubeFlowUnwatchedOnly() {
        return mTubeFlowUnwatchedOnly;
    }

    public void toggleTubeFlowUnwatchedOnly() {
        mTubeFlowUnwatchedOnly = !mTubeFlowUnwatchedOnly;

        refresh(false);
    }

    private void applyTubeFlowVideoOptions(VideoGroup group, BrowseSection section) {
        if (section == null || (section.getId() != TUBEFLOW_GROUPS && section.getTubeFlowGroupDepth() < 0) || group.isEmpty()) {
            return;
        }
        if (section.getId() == TUBEFLOW_GROUPS) {
            Video source = tubeFlowCurrentGroup();
            group.applyTubeFlowFeed(tubeFlowFeed(source), source == null);
            return;
        }
        orderTubeFlowVideos(group);
        if (!mTubeFlowUnwatchedOnly) return;
        List<Video> videos = new ArrayList<>(group.getVideos());
        for (Video video : videos) {
            if (!video.isContinuation() && video.percentWatched >= 90) {
                group.remove(video);
            }
        }
    }

    private String getTubeFlowSectionTitle(Video item) {
        String title = item.getTitle();
        if (!isTubeFlowImportedGroup(item)) {
            return title;
        }
        // Keep the full path visible: identical child names can belong to different parents.
        return title.substring("TubeFlow: ".length()).replace(" / ", " › ");
    }

    private boolean enableRows(Video item) {
        return getMainUIData().isPinnedChannelRowsEnabled() && item.hasChannel() && !item.isPlaylistAsChannel();
    }

    private void handleLoadError(Throwable error) {
        if (getView() == null) {
            return;
        }

        getView().showProgressBar(false);

        if (error == null && getView().isEmpty() && mTubeFlowUnwatchedOnly
                && mCurrentSection != null && mCurrentSection.getTubeFlowGroupDepth() >= 0) {
            getView().showError(new ErrorFragmentData() {
                @Override
                public void onAction() {
                    toggleTubeFlowUnwatchedOnly();
                }

                @Override
                public String getMessage() {
                    return getContext().getString(R.string.tubeflow_no_unwatched_videos);
                }

                @Override
                public String getActionText() {
                    return getContext().getString(R.string.tubeflow_show_all_videos);
                }
            });
            return;
        }

        if (getView().isEmpty() || error != null) {
            ErrorFragmentData errorFragmentData;
            if (error != null && !Helpers.containsAny(error.getMessage(), "fromNullable result is null")) {
                errorFragmentData = new CategoryEmptyError(getContext(), error);
            } else if (getSignInService().isSigned()) {
                errorFragmentData = new CategoryEmptyError(getContext(), null);
            } else {
                errorFragmentData = new SignInError(getContext());
            }

            getView().showError(errorFragmentData);

            if (Utils.fixRetrofitErrors(getContext(), error)) {
                return;
            }

            Utils.postDelayed(mRefreshSection, 30_000);
        }
    }

    private void appendLocalHistory(VideoGroup videoGroup) {
        if (!isHistorySection()) {
            return;
        }

        VideoStateService stateService = VideoStateService.instance(getContext());

        if (stateService.isEmpty() || (!stateService.isHistoryBroken() && !videoGroup.isEmpty())) {
            return;
        }

        Video lastHistoryItem = videoGroup.isEmpty() ? null : videoGroup.get(0);
        State lastState = stateService.getLastState();

        if (lastState == null || Helpers.equals(lastHistoryItem, lastState.video)) {
            return;
        }

        for (State state : stateService.getStates()) {
            if (lastHistoryItem == null || state.timestamp > stateService.getSessionStartTimeMs()) {
                videoGroup.add(0, state.video);
            }
        }
    }
}
