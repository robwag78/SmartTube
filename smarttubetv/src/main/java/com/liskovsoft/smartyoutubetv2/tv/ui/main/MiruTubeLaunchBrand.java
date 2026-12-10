package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.browse.TubeFlowBrowseStyle;

public final class MiruTubeLaunchBrand {
    public static final long SHOW_MS = 5000;
    private static long pendingLaunch;

    private MiruTubeLaunchBrand() {}

    public static boolean prepare(Context context, Intent intent) {
        pendingLaunch = 0;
        if (!"org.tubeflow.tv".equals(context.getPackageName()) || intent == null
                || !Intent.ACTION_MAIN.equals(intent.getAction()) || intent.getData() != null
                || !(intent.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                || intent.hasCategory(Intent.CATEGORY_LAUNCHER))) return false;
        pendingLaunch = SystemClock.elapsedRealtime();
        return true;
    }

    public static boolean consume() {
        long launch = pendingLaunch;
        pendingLaunch = 0;
        return launch > 0 && SystemClock.elapsedRealtime() - launch < 15000;
    }

    public static FrameLayout createView(Context context) {
        FrameLayout screen = new FrameLayout(context);
        screen.setBackgroundColor(TubeFlowBrowseStyle.PANEL);
        screen.setClickable(true);
        screen.setImportantForAccessibility(FrameLayout.IMPORTANT_FOR_ACCESSIBILITY_YES);
        screen.setContentDescription(context.getString(R.string.app_name));

        ImageView logo = new ImageView(context);
        logo.setImageResource(R.drawable.mirutube_splash);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setImportantForAccessibility(ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int width = Math.min(TubeFlowBrowseStyle.dp(context, 720),
                context.getResources().getDisplayMetrics().widthPixels * 72 / 100);
        screen.addView(logo, new FrameLayout.LayoutParams(width, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        return screen;
    }
}
