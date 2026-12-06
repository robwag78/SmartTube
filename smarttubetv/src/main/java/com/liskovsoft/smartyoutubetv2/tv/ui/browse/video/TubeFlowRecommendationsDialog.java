package com.liskovsoft.smartyoutubetv2.tv.ui.browse.video;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;

import java.util.List;

public final class TubeFlowRecommendationsDialog extends DialogFragment {
    private static final String GRID_TAG = "recommendations-grid";
    private Runnable onClosed;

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
        layout.addView(heading);

        FrameLayout grid = new FrameLayout(context);
        grid.setId(R.id.tubeflow_recommendations_grid);
        layout.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return layout;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        List<Video> items = BrowsePresenter.instance(requireContext()).getTubeFlowRecommendations();
        if (items.isEmpty()) {
            view.post(this::dismissAllowingStateLoss);
            return;
        }
        VideoGridFragment grid = (VideoGridFragment) getChildFragmentManager().findFragmentByTag(GRID_TAG);
        if (grid == null) {
            grid = new VideoGridFragment();
            getChildFragmentManager().beginTransaction()
                    .add(R.id.tubeflow_recommendations_grid, grid, GRID_TAG).commitNow();
        }
        VideoGroup content = VideoGroup.from(items);
        content.setAction(VideoGroup.ACTION_REPLACE);
        grid.update(content);
        if (grid.getView() != null) grid.getView().requestFocus();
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
