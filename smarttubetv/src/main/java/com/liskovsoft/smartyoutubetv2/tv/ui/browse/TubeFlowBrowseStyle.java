package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

public final class TubeFlowBrowseStyle {
    public static final int PANEL = 0xFF111820;
    public static final int SIDEBAR = 0xFF19212A;
    public static final int CONTROL = 0xFF202B36;
    public static final int SELECTED = 0xFF2B3C47;
    public static final int TEXT = 0xFFEDF4F8;
    public static final int MUTED = 0xFFA9BAC6;
    public static final int ACCENT = 0xFFA0EED9;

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
