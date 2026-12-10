package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

public final class TubeFlowBrowseStyle {
    public static final int PANEL = 0xFF11173E;
    public static final int SIDEBAR = 0xFF0D1231;
    public static final int CONTROL = 0xFF202953;
    public static final int SELECTED = 0xFF264667;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int MUTED = 0xFFC1C8E1;
    public static final int ACCENT = 0xFF34C9C4;

    public static int dp(Context context, int value) {
        return Math.round(context.getResources().getDisplayMetrics().density * value);
    }

    public static GradientDrawable background(Context context, int fill, int radius, boolean outline) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radius));
        if (outline) {
            drawable.setStroke(dp(context, 2), ACCENT);
        }
        return drawable;
    }

    public static StateListDrawable control(Context context, boolean sidebar, boolean primary) {
        int fill = sidebar ? Color.TRANSPARENT : primary ? ACCENT : CONTROL;
        StateListDrawable drawable = new StateListDrawable();
        drawable.addState(new int[]{android.R.attr.state_focused},
                background(context, primary ? ACCENT : SELECTED, 8, true));
        drawable.addState(new int[]{android.R.attr.state_selected},
                background(context, SELECTED, 8, false));
        drawable.addState(new int[]{}, background(context, fill, 8, false));
        return drawable;
    }

    private TubeFlowBrowseStyle() {}
}
