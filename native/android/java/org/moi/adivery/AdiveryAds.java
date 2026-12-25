package org.moi.adivery;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import com.adivery.sdk.Adivery;
import com.adivery.sdk.AdiveryAdListener;
import com.adivery.sdk.AdiveryBannerAdView;
import com.adivery.sdk.BannerSize;
import org.json.JSONException;
import org.json.JSONObject;
import org.moi.scheme.MoiView;

/** One standard banner per keyed mount. All state changes run on the UI thread. */
public final class AdiveryAds implements MoiView {
    private static boolean configured;
    private Activity activity;
    private Channel channel;
    private FrameLayout frame;
    private AdiveryBannerAdView current;
    private String placement;
    private long serial;
    private boolean resumed, requested, loaded;

    @Override public View mount(Activity owner, Channel sink) {
        activity = owner;
        channel = sink;
        frame = new FrameLayout(owner);
        resize();
        channel.ready(false);
        return frame;
    }

    private void resize() {
        float density = frame.getResources().getDisplayMetrics().density;
        frame.setLayoutParams(new FrameLayout.LayoutParams(
            Math.round(320 * density), Math.round(50 * density)));
    }

    @Override public void configurationChanged(Configuration config) { resize(); }

    @Override public void update(String settings, boolean rtl) {
        if (activity == null) return;
        try {
            JSONObject data = new JSONObject(settings);
            String next = data.getString("unit");
            long ticket = data.getLong("serial");
            if (next.isEmpty() || next.length() > 2048 || next.matches(".*\\s.*")
                    || ticket < 0 || ticket > 9007199254740991L) {
                fail("invalid-settings");
                return;
            }
            if (!next.equals(placement) || ticket > serial) {
                clear();
                placement = next;
                serial = ticket;
                requested = true;
            }
            start();
        } catch (JSONException ex) { fail("invalid-settings"); }
    }

    static boolean configure(Activity owner) throws PackageManager.NameNotFoundException {
        if (configured) return true;
        Bundle meta = owner.getPackageManager().getApplicationInfo(
            owner.getPackageName(), PackageManager.GET_META_DATA).metaData;
        String id = meta == null ? null : meta.getString("org.moi.adivery.APP_ID");
        if (id == null || id.trim().isEmpty()) return false;
        Adivery.configure(owner.getApplication(), id);
        configured = true;
        return true;
    }

    // Only configure when an eligible banner is actually mounted and resumed.
    private void start() {
        if (!resumed || !requested || activity == null || !channel.alive()) return;
        requested = false;
        try {
            if (!configure(activity)) { fail("missing-app-id"); return; }
            final AdiveryBannerAdView ad = new AdiveryBannerAdView(activity);
            current = ad;
            ad.setPlacementId(placement);
            ad.setBannerSize(BannerSize.BANNER);
            ad.setRetryOnError(false);
            ad.setBannerAdListener(new AdiveryAdListener() {
                private void report(String event) {
                    channel.onUi(() -> {
                        if (current != ad || !resumed || !channel.alive()) return;
                        switch (event) {
                            case "loaded":
                                if (loaded) return;
                                loaded = true;
                                channel.ready(true);
                                break;
                            case "error":
                                fail("banner-failed");
                                return;
                            case "closed":
                                clear();
                                return;
                        }
                        channel.emit(event, "");
                    });
                }
                @Override public void onAdLoaded() { report("loaded"); }
                @Override public void onAdShown() { report("impression"); }
                @Override public void onAdClicked() { report("clicked"); }
                @Override public void onAdClosed() { report("closed"); }
                @Override public void onError(String reason) { report("error"); }
            });
            frame.addView(ad, FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
            ad.loadAd();
        } catch (PackageManager.NameNotFoundException | RuntimeException ex) {
            fail("load-failed");
        }
    }

    private void clear() {
        requested = false;
        AdiveryBannerAdView old = current;
        current = null;
        channel.ready(false);
        if (old != null) {
            // 4.10.0 has no destroy method. Break the listener reference and
            // detach the view. Queued callbacks also check mount identity.
            old.setBannerAdListener(new AdiveryAdListener());
            frame.removeView(old);
        }
        if (loaded && channel.alive()) channel.emit("hidden", "");
        loaded = false;
    }

    private void fail(String reason) {
        clear();
        channel.emit("error", reason);
    }

    @Override public void resume() { resumed = true; start(); }

    @Override public void pause() {
        resumed = false;
        if (current != null) {
            clear();
            requested = true;
        }
    }

    @Override public void close() {
        if (activity == null) return;
        resumed = false;
        clear();
        frame = null;
        activity = null;
    }
}
