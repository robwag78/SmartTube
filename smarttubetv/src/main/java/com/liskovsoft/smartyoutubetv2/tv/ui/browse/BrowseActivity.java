package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.liskovsoft.smartyoutubetv2.tv.ui.main.MiruTubeLaunchBrand;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.BrowsePresenter;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeFlowVerifiedUpdate;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class BrowseActivity extends LeanbackActivity {
    private static final String TAG = BrowseActivity.class.getSimpleName();

    private FrameLayout mLaunchBrand;
    private final Runnable mHideLaunchBrand = () -> {
        hideLaunchBrand();
        checkForMiruTubeUpdateWhenReady();
    };

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.fragment_main);
            if (savedInstanceState == null && MiruTubeLaunchBrand.consume()) showLaunchBrand();
        } catch (NoClassDefFoundError e) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.getMessage());
        }
    }

    private void showLaunchBrand() {
        ViewGroup content = findViewById(android.R.id.content);
        mLaunchBrand = MiruTubeLaunchBrand.createView(this);
        content.addView(mLaunchBrand, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mLaunchBrand.postDelayed(mHideLaunchBrand, MiruTubeLaunchBrand.SHOW_MS);
    }

    private void hideLaunchBrand() {
        if (mLaunchBrand == null) return;
        mLaunchBrand.removeCallbacks(mHideLaunchBrand);
        ViewGroup parent = (ViewGroup) mLaunchBrand.getParent();
        if (parent != null) parent.removeView(mLaunchBrand);
        mLaunchBrand = null;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) checkForMiruTubeUpdateWhenReady();
    }

    private void checkForMiruTubeUpdateWhenReady() {
        if (mLaunchBrand == null && hasWindowFocus() && "org.tubeflow.tv".equals(getPackageName())) {
            TubeFlowVerifiedUpdate.checkOnBrowseResume(this);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mLaunchBrand != null && event.getKeyCode() >= KeyEvent.KEYCODE_DPAD_UP
                && event.getKeyCode() <= KeyEvent.KEYCODE_DPAD_CENTER) {
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        hideLaunchBrand();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (mLaunchBrand != null) {
            mHideLaunchBrand.run();
            return;
        }
        if (!BrowsePresenter.instance(this).backFromTubeFlowGroup()) {
            super.onBackPressed();
        }
    }

    @Override
    protected void initTheme() {
        int browseThemeResId = MainUIData.instance(this).getColorScheme().browseThemeResId;
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId);
        }
    }
}
