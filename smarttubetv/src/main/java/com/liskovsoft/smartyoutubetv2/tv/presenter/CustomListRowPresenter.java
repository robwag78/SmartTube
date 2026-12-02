package com.liskovsoft.smartyoutubetv2.tv.presenter;

import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.RowPresenter;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class CustomListRowPresenter extends ListRowPresenter {
    public CustomListRowPresenter() {
        this(false);
    }

    public CustomListRowPresenter(boolean tubeFlow) {
        super(tubeFlow ? FocusHighlight.ZOOM_FACTOR_SMALL : ViewUtil.FOCUS_ZOOM_FACTOR, ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
    }
    @Override
    protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
        super.initializeRowViewHolder(holder);
        if ("org.tubeflow.tv".equals(holder.view.getContext().getPackageName())) {
            float density = holder.view.getResources().getDisplayMetrics().density;
            ((ListRowPresenter.ViewHolder) holder).getGridView().setHorizontalSpacing(Math.round(12 * density));
        }
    }
}
