package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.text.TextUtils;
import android.view.Gravity;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.reactivex.android.schedulers.AndroidSchedulers;
import io.reactivex.disposables.Disposable;
import io.reactivex.schedulers.Schedulers;

public final class TubeFlowRecommendationsDialog extends DialogFragment {
    private static final String GRID_TAG = "recommendations-grid";
    private Runnable onClosed;
    private VideoGridFragment grid;
    private Button more;
    private TextView status;
    private MediaGroup source;
    private Disposable pageRequest;
    private boolean loading;
    private boolean loadAll;
    private final Set<String> seen = new HashSet<>();
    private final Set<String> requestedPages = new HashSet<>();

    public void setOnClosed(Runnable callback) {
        onClosed = callback;
    }

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        setStyle(STYLE_NO_TITLE, android.R.style.Theme_Material_NoActionBar);
    }

    @NonNull
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        Context context = requireContext();
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(TubeFlowBrowseStyle.PANEL);

        TextView heading = new TextView(context);
        heading.setText(com.liskovsoft.smartyoutubetv2.common.R.string.suggestions);
        heading.setTextColor(TubeFlowBrowseStyle.TEXT);
        heading.setTextSize(28);
        int inset = TubeFlowBrowseStyle.dp(context, 32);
        heading.setPadding(inset, inset / 2, inset, inset / 4);
        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(0, 0, inset, 0);
        toolbar.addView(heading, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        more = new Button(context);
        more.setText(com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_more);
        more.setOnClickListener(v -> {
            if (loadAll) {
                stopLoading();
            } else {
                loadAll = true;
                loadMore();
            }
        });
        toolbar.addView(more);
        layout.addView(toolbar);
        status = new TextView(context);
        status.setTextColor(TubeFlowBrowseStyle.TEXT);
        status.setTextSize(15);
        status.setPadding(inset, 0, inset, 0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        layout.addView(status);

        FrameLayout grid = new FrameLayout(context);
        grid.setId(R.id.tubeflow_recommendations_grid);
        layout.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return layout;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        BrowsePresenter presenter = BrowsePresenter.instance(requireContext());
        List<Video> items = presenter.getTubeFlowRecommendations();
        source = presenter.getTubeFlowRecommendationsSource();
        seen.clear();
        requestedPages.clear();
        for (Video item : items) seen.add(item.videoId);
        if (items.isEmpty()) {
            view.post(this::dismissAllowingStateLoss);
            return;
        }
        grid = (VideoGridFragment) getChildFragmentManager().findFragmentByTag(GRID_TAG);
        if (grid == null) {
            grid = new VideoGridFragment();
            getChildFragmentManager().beginTransaction()
                    .add(R.id.tubeflow_recommendations_grid, grid, GRID_TAG).commitNow();
        }
        VideoGroup content = VideoGroup.from(items);
        content.setAction(VideoGroup.ACTION_REPLACE);
        grid.update(content);
        updateControls(0);
        if (grid.getView() != null) grid.getView().requestFocus();
        if (canLoadMore()) {
            loadAll = true;
            view.post(this::continueLoading);
        }
    }

    private void loadMore() {
        if (loading || !canLoadMore()) return;
        String pageKey = source.getNextPageKey();
        loading = true;
        updateControls(com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_loading);
        pageRequest = BrowsePresenter.instance(requireContext()).loadTubeFlowRecommendationsPage(source)
                .subscribeOn(Schedulers.io())
                .firstElement()
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(page -> addPage(pageKey, page),
                        error -> {
                            loading = false;
                          loadAll = false;
                            updateControls(com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_page_failed);
                        },
                        () -> addPage(pageKey, null));
    }

    private void addPage(String pageKey, @Nullable MediaGroup page) {
        if (grid == null) return;
        requestedPages.add(pageKey);
        source = page;
        List<Video> additions = new ArrayList<>();
        if (page != null && page.getMediaItems() != null) {
            for (Video video : VideoGroup.from(page, null, 0).getVideos()) {
                if (video.videoId != null && seen.add(video.videoId)) {
                    video.setGroup(null);
                    additions.add(video);
                }
            }
        }
        if (!additions.isEmpty()) grid.update(VideoGroup.from(additions));
        loading = false;
        if (!canLoadMore()) loadAll = false;
        updateControls(additions.isEmpty() && canLoadMore()
                ? com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_no_new : 0);
        if (loadAll && more != null) more.postDelayed(this::continueLoading, 300);
    }

    private void continueLoading() {
        if (loadAll && more != null) loadMore();
    }

    private void stopLoading() {
        loadAll = false;
        if (pageRequest != null) pageRequest.dispose();
        pageRequest = null;
        loading = false;
        updateControls(0);
    }

    private boolean canLoadMore() {
        return source != null && !TextUtils.isEmpty(source.getNextPageKey())
                && !requestedPages.contains(source.getNextPageKey());
    }

    private void updateControls(int message) {
        if (more == null || status == null) return;
        boolean hasMore = canLoadMore();
        if (!hasMore && more.hasFocus() && grid != null && grid.getView() != null) {
            grid.getView().requestFocus();
        }
        more.setVisibility(hasMore ? View.VISIBLE : View.GONE);
        more.setText(loadAll
                ? com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_stop
                : com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_more);
        if (message != 0) {
            status.setText(message);
        } else {
            status.setText(getString(hasMore
                    ? com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_count
                    : com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_home_count_end, seen.size()));
        }
    }

    @Override
    public void onPause() {
        stopLoading();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (pageRequest != null) pageRequest.dispose();
        pageRequest = null;
        loading = false;
        loadAll = false;
        grid = null;
        more = null;
        status = null;
        super.onDestroyView();
    }

    @Override
    public void onStart() {
        super.onStart();
        Window window = getDialog() == null ? null : getDialog().getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        super.onDismiss(dialog);
        if (onClosed != null) onClosed.run();
    }
}
