package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle.dp;

public final class TubeFlowGroupsFragment extends VideoGridFragment {
    private final Map<Video, View> controls = new LinkedHashMap<>();
    private final List<Video> topics = new ArrayList<>();
    private String sectionTitle;
    private LinearLayout topicRow;
    private HorizontalScrollView topicScroll;
    private TextView title;
    private TextView resultCount;
    private final Set<String> loadedVideoIds = new HashSet<>();
    private Video lastTopic;
    private Video requestedFocus;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        Context context = requireContext();
        View grid = super.onCreateView(inflater, container, state);
        LinearLayout page = new LinearLayout(context);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(TubeFlowBrowseStyle.PANEL);
        page.setPadding(dp(context, 20), dp(context, 8), dp(context, 16), 0);

        title = text(context, 29, TubeFlowBrowseStyle.TEXT);
        title.setTypeface(null, Typeface.BOLD);
        page.addView(title);

        topicScroll = new HorizontalScrollView(context);
        topicScroll.setHorizontalScrollBarEnabled(false);
        topicScroll.setFocusable(false);
        topicRow = new LinearLayout(context);
        topicRow.setPadding(dp(context, 2), dp(context, 7), dp(context, 2), dp(context, 7));
        topicScroll.addView(topicRow);
        page.addView(topicScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        resultCount = text(context, 15, TubeFlowBrowseStyle.TEXT);
        page.addView(resultCount);
        renderResultCount();

        page.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        renderTopics();
        return page;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        getBrowseGrid().setOnKeyInterceptListener(event -> {
            if (event.getKeyCode() != KeyEvent.KEYCODE_DPAD_UP
                    || event.getAction() != KeyEvent.ACTION_DOWN || controls.isEmpty()) {
                return false;
            }
            Context context = requireContext();
            int columns = GridFragmentHelper.getMaxColsNum(context, R.dimen.card_width,
                    MainUIData.instance(context).getVideoGridScale());
            int position = getSelectedPosition();
            if (position < 0 || position >= columns) {
                return false;
            }
            View target = controls.get(lastTopic);
            if (target == null) {
                target = controls.values().iterator().next();
            }
            return target.requestFocus(View.FOCUS_UP);
        });
    }

    @Override
    public void update(VideoGroup group) {
        if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            super.clear();
            sectionTitle = group.getTitle();
            loadedVideoIds.clear();
            renderResultCount();
            topics.clear();
            topics.addAll(group.getVideos());
            renderTopics();
            return;
        }

        for (Video video : group.getVideos()) {
            if (video.videoId != null && !video.isContinuation()) loadedVideoIds.add(video.videoId);
        }
        renderResultCount();
        super.update(group);
    }

    private void renderResultCount() {
        if (resultCount != null) {
            resultCount.setText(getString(com.liskovsoft.smartyoutubetv2.common.R.string.tubeflow_feed_count,
                    loadedVideoIds.size()));
        }
    }

    private void renderTopics() {
        if (topicRow == null) {
            return;
        }
        title.setText(sectionTitle);
        topicScroll.setVisibility(topics.isEmpty() ? View.GONE : View.VISIBLE);
        controls.clear();
        topicRow.removeAllViews();
        for (Video topic : topics) {
            String label = topic.getTitle();
            if (label != null && label.startsWith("TubeFlow: ")) {
                label = label.substring("TubeFlow: ".length());
                int separator = label.lastIndexOf(" / ");
                if (separator >= 0) {
                    label = label.substring(separator + 3);
                }
            }
            TextView chip = control(requireContext(), label);
            chip.setSelected(BrowsePresenter.TUBEFLOW_FOR_YOU.equals(topic.channelGroupId));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMarginEnd(dp(requireContext(), 7));
            topicRow.addView(chip, params);
            controls.put(topic, chip);
            chip.setOnKeyListener(this::navigateTopics);
            chip.setOnFocusChangeListener((view, hasFocus) -> {
                if (hasFocus) lastTopic = topic;
            });
            chip.setOnClickListener(view -> BrowsePresenter.instance(requireContext()).onVideoItemClicked(topic));
            chip.setOnLongClickListener(view -> {
                BrowsePresenter.instance(requireContext()).onVideoItemLongClicked(topic);
                return true;
            });
        }
        if (requestedFocus != null) {
            selectItem(requestedFocus);
        }
    }

    private boolean navigateTopics(View view, int keyCode, KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }
        if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) {
            return moveDownToVideos(keyCode, event);
        }

        int index = topicRow.indexOfChild(view);
        boolean towardLeft = keyCode == KeyEvent.KEYCODE_DPAD_LEFT;
        boolean rtl = topicRow.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int nextIndex = index + (towardLeft != rtl ? -1 : 1);
        if (index >= 0 && nextIndex >= 0 && nextIndex < topicRow.getChildCount()) {
            View next = topicRow.getChildAt(nextIndex);
            return next.requestFocus(towardLeft ? View.FOCUS_LEFT : View.FOCUS_RIGHT);
        }
        return false;
    }

    private boolean moveDownToVideos(int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN || event.getAction() != KeyEvent.ACTION_DOWN
                || getBrowseGrid() == null || super.isEmpty()) {
            return false;
        }
        return getBrowseGrid().requestFocus(View.FOCUS_DOWN);
    }

    @Override
    public void selectItem(Video item) {
        View control = controls.get(item);
        if (control != null) {
            requestedFocus = null;
            control.requestFocus();
        } else if (item != null && item.channelGroupId != null && item.videoId == null) {
            requestedFocus = item;
        } else {
            super.selectItem(item);
        }
    }

    @Override
    public void clear() {
        super.clear();
        topics.clear();
        requestedFocus = null;
        loadedVideoIds.clear();
        renderResultCount();
        renderTopics();
    }

    @Override
    public boolean isEmpty() {
        return topics.isEmpty() && super.isEmpty();
    }

    @Override
    public void onDestroyView() {
        controls.clear();
        topicRow = null;
        topicScroll = null;
        title = null;
        resultCount = null;
        super.onDestroyView();
    }

    private static TextView text(Context context, int size, int color) {
        TextView view = new TextView(context);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private static TextView control(Context context, String label) {
        TextView view = text(context, 16, TubeFlowBrowseStyle.TEXT);
        view.setText(label);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setMaxWidth(dp(context, 260));
        view.setPadding(dp(context, 12), dp(context, 7), dp(context, 12), dp(context, 7));
        view.setFocusable(true);
        view.setClickable(true);
        view.setBackground(TubeFlowBrowseStyle.control(context, false, false));
        return view;
    }
}
