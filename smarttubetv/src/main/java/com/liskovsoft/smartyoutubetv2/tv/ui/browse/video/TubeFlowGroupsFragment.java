package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;

import java.util.ArrayList;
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
    private FrameLayout feature;
    private TextView featureTitle;
    private TextView play;
    private ImageView artwork;
    private Video featuredVideo;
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

        feature = createFeature(context);
        LinearLayout.LayoutParams featureParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 84));
        featureParams.bottomMargin = dp(context, 6);
        page.addView(feature, featureParams);
        page.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        renderTopics();
        renderFeature();
        return page;
    }

    private FrameLayout createFeature(Context context) {
        FrameLayout hero = new FrameLayout(context);
        hero.setBackground(TubeFlowBrowseStyle.background(context, TubeFlowBrowseStyle.SELECTED, 14, false));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            hero.setClipToOutline(true);
        }
        LinearLayout strip = new LinearLayout(context);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        int inset = dp(context, 10);
        strip.setPadding(inset, inset, inset, inset);
        hero.addView(strip, new FrameLayout.LayoutParams(-1, -1));

        artwork = new ImageView(context);
        artwork.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams artworkParams = new LinearLayout.LayoutParams(dp(context, 116), -1);
        artworkParams.setMarginEnd(dp(context, 12));
        strip.addView(artwork, artworkParams);

        featureTitle = text(context, 19, TubeFlowBrowseStyle.TEXT);
        featureTitle.setTypeface(null, Typeface.BOLD);
        featureTitle.setMaxLines(2);
        featureTitle.setEllipsize(TextUtils.TruncateAt.END);
        strip.addView(featureTitle, new LinearLayout.LayoutParams(0, -2, 1));

        play = control(context, getString(R.string.tubeflow_feature_play), true);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, -2);
        buttonParams.setMarginStart(dp(context, 8));
        strip.addView(play, buttonParams);
        play.setOnKeyListener(this::moveDownToVideos);
        play.setOnClickListener(view -> {
            if (featuredVideo != null) {
                BrowsePresenter.instance(requireContext()).onVideoItemClicked(featuredVideo);
            }
        });
        return hero;
    }

    @Override
    public void update(VideoGroup group) {
        if (group.getAction() == VideoGroup.ACTION_REPLACE) {
            super.clear();
            sectionTitle = group.getTitle();
            topics.clear();
            topics.addAll(group.getVideos());
            featuredVideo = null;
            renderTopics();
            renderFeature();
            return;
        }

        if (featuredVideo == null && !group.isEmpty() && group.getAction() == VideoGroup.ACTION_APPEND) {
            for (Video video : group.getVideos()) {
                if (!Video.isEmpty(video)) {
                    featuredVideo = video;
                    renderFeature();
                    break;
                }
            }
        }
        super.update(group);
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
            TextView chip = control(requireContext(), label, false);
            chip.setSelected(BrowsePresenter.TUBEFLOW_FOR_YOU.equals(topic.channelGroupId));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMarginEnd(dp(requireContext(), 7));
            topicRow.addView(chip, params);
            controls.put(topic, chip);
            chip.setOnKeyListener(this::navigateTopics);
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
            return moveDownToVideos(view, keyCode, event);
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

    private boolean moveDownToVideos(View view, int keyCode, KeyEvent event) {
        if (keyCode != KeyEvent.KEYCODE_DPAD_DOWN || event.getAction() != KeyEvent.ACTION_DOWN
                || getBrowseGrid() == null || super.isEmpty()) {
            return false;
        }
        if (view != play && featuredVideo != null && play != null && play.requestFocus()) {
            return true;
        }
        return getBrowseGrid().requestFocus(View.FOCUS_DOWN);
    }

    private void renderFeature() {
        if (feature == null) {
            return;
        }
        feature.setVisibility(featuredVideo == null ? View.GONE : View.VISIBLE);
        Glide.with(artwork).clear(artwork);
        if (featuredVideo != null) {
            featureTitle.setText(featuredVideo.getTitle());
            Glide.with(artwork).load(featuredVideo.getCardImageUrl()).into(artwork);
        }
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
        featuredVideo = null;
        requestedFocus = null;
        renderTopics();
        renderFeature();
    }

    @Override
    public boolean isEmpty() {
        return topics.isEmpty() && super.isEmpty();
    }

    @Override
    public void onDestroyView() {
        if (artwork != null) {
            Glide.with(artwork).clear(artwork);
        }
        controls.clear();
        topicRow = null;
        topicScroll = null;
        artwork = null;
        feature = null;
        featureTitle = null;
        play = null;
        title = null;
        super.onDestroyView();
    }

    private static TextView text(Context context, int size, int color) {
        TextView view = new TextView(context);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private static TextView control(Context context, String label, boolean primary) {
        TextView view = text(context, 16, primary ? TubeFlowBrowseStyle.PANEL : TubeFlowBrowseStyle.TEXT);
        view.setText(label);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setMaxWidth(dp(context, 260));
        view.setPadding(dp(context, 12), dp(context, 7), dp(context, 12), dp(context, 7));
        view.setFocusable(true);
        view.setClickable(true);
        view.setBackground(TubeFlowBrowseStyle.control(context, false, primary));
        return view;
    }
}
