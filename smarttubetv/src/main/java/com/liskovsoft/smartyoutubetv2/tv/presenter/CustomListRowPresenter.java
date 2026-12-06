package com.liskovsoft.smartyoutubetv2.tv.presenter;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;

import androidx.leanback.widget.FocusHighlight;
import androidx.leanback.widget.HeaderItem;
import androidx.leanback.widget.ListRowPresenter;
import androidx.leanback.widget.Presenter;
import androidx.leanback.widget.Row;
import androidx.leanback.widget.RowHeaderPresenter;
import androidx.leanback.widget.RowPresenter;

import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

public class CustomListRowPresenter extends ListRowPresenter {
    public CustomListRowPresenter() {
        this(false);
    }

    public CustomListRowPresenter(boolean tubeFlow) {
        super(tubeFlow ? FocusHighlight.ZOOM_FACTOR_SMALL : ViewUtil.FOCUS_ZOOM_FACTOR,
                ViewUtil.FOCUS_DIMMER_ENABLED);
        setSelectEffectEnabled(ViewUtil.ROW_SELECT_EFFECT_ENABLED);
        if (tubeFlow) setHeaderPresenter(new ActionHeaderPresenter());
    }

    @Override
    protected void initializeRowViewHolder(RowPresenter.ViewHolder holder) {
        super.initializeRowViewHolder(holder);
        if ("org.tubeflow.tv".equals(holder.view.getContext().getPackageName())) {
            float density = holder.view.getResources().getDisplayMetrics().density;
            ListRowPresenter.ViewHolder row = (ListRowPresenter.ViewHolder) holder;
            row.getGridView().setHorizontalSpacing(Math.round(12 * density));
            if (holder.getHeaderViewHolder() instanceof ActionHeaderPresenter.Holder) {
                Button action = ((ActionHeaderPresenter.Holder) holder.getHeaderViewHolder()).button;
                row.getGridView().setOnKeyInterceptListener(event -> isDirection(event, KeyEvent.KEYCODE_DPAD_UP)
                        && action.getVisibility() == View.VISIBLE && action.requestFocus());
                action.setOnKeyListener((view, keyCode, event) ->
                        isDirection(event, KeyEvent.KEYCODE_DPAD_DOWN) && row.getGridView().requestFocus());
            }
        }
    }

    private static boolean isDirection(KeyEvent event, int keyCode) {
        return event.getAction() == KeyEvent.ACTION_DOWN && event.getKeyCode() == keyCode;
    }

    public static final class ActionHeader extends HeaderItem {
        private final Runnable action;

        public ActionHeader(String title, Runnable action) {
            super(title);
            this.action = action;
        }
    }

    private static final class ActionHeaderPresenter extends RowHeaderPresenter {
        private static final class Holder extends RowHeaderPresenter.ViewHolder {
            final Button button;

            Holder(View view, Button button) {
                super(view);
                this.button = button;
            }
        }

        @Override
        public Presenter.ViewHolder onCreateViewHolder(ViewGroup parent) {
            View title = super.onCreateViewHolder(parent).view;
            LinearLayout wrapper = new LinearLayout(parent.getContext());
            wrapper.setGravity(Gravity.CENTER_VERTICAL);
            wrapper.addView(title, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            Button button = new Button(parent.getContext());
            button.setText(R.string.tubeflow_home_all);
            button.setAllCaps(false);
            button.setTextColor(TubeFlowBrowseStyle.TEXT);
            button.setBackground(TubeFlowBrowseStyle.control(parent.getContext(), false, false));
            button.setVisibility(View.GONE);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.setMarginStart(TubeFlowBrowseStyle.dp(parent.getContext(), 12));
            wrapper.addView(button, params);

            return new Holder(wrapper, button);
        }

        @Override
        public void onBindViewHolder(Presenter.ViewHolder viewHolder, Object item) {
            super.onBindViewHolder(viewHolder, item);
            Holder holder = (Holder) viewHolder;
            HeaderItem header = item instanceof Row ? ((Row) item).getHeaderItem() : null;
            boolean hasAction = header instanceof ActionHeader;
            holder.button.setVisibility(hasAction ? View.VISIBLE : View.GONE);
            holder.button.setOnClickListener(hasAction ? v -> ((ActionHeader) header).action.run() : null);
        }

        @Override
        public void onUnbindViewHolder(Presenter.ViewHolder viewHolder) {
            ((Holder) viewHolder).button.setOnClickListener(null);
            super.onUnbindViewHolder(viewHolder);
        }
    }
}
