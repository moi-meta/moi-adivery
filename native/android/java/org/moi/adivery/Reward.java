package org.moi.adivery;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import com.adivery.sdk.Adivery;
import com.adivery.sdk.AdiveryListener;
import org.json.JSONObject;
import org.moi.scheme.MoiService;

/** Adivery identifies callbacks by placement only. Serialize presentations. */
public final class Reward implements MoiService {
    private static Reward active;
    private final RewardState state = new RewardState();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> finish(state.serial, "timeout");
    private Activity owner;
    private Channel channel;
    private AdiveryListener listener;
    private boolean foreground;
    private String unit;

    public void attach(Activity activity, Channel sink) { owner = activity; channel = sink; }
    public void update(String json, boolean rtl) {
        try {
            JSONObject data = new JSONObject(json);
            long id = data.getLong("serial");
            String action = data.getString("action");
            if (id < state.serial) return;
            if (id > state.serial) {
                finish(state.serial, "cancelled");
                if (!state.begin(id, false)) return;
                unit = data.getString("unit");
                ui.postDelayed(timeout, 18000);
            }
            if (!state.live(id)) return;
            if (action.equals("cancel")) { finish(id, "cancelled"); return; }
            if (action.equals("show")) state.requested = true;
            run(id);
        } catch (Exception error) { finish(state.serial, "failed"); }
    }
    private void run(long id) {
        if (!state.live(id) || !foreground || !channel.alive() || owner.isFinishing()) return;
        try {
            if (active != null && active != this) { finish(id, "failed"); return; }
            if (listener == null) {
                if (!AdiveryAds.configure(owner)) { finish(id, "failed"); return; }
                active = this;
                final String placement = unit;
                listener = new AdiveryListener() {
                    @Override public void onRewardedAdLoaded(String value) {
                        if (placement.equals(value)) channel.onUi(() -> loaded(id));
                    }
                    @Override public void onRewardedAdClosed(String value, boolean earned) {
                        if (placement.equals(value))
                            channel.onUi(() -> finish(id, earned ? "earned" : "skipped"));
                    }
                };
                Adivery.addListener(listener);
                Adivery.prepareRewardedAd(owner.getApplicationContext(), placement);
            }
            if (state.loaded || Adivery.isLoaded(unit)) loaded(id);
        } catch (Exception error) { finish(id, "failed"); }
    }
    private void loaded(long id) {
        if (!state.live(id) || !channel.alive()) return;
        if (!state.loaded) {
            state.loaded = true;
            if (!state.requested) channel.emit("prepared", Long.toString(id));
        }
        if (!state.start(id, foreground && !owner.isFinishing())) return;
        ui.removeCallbacks(timeout);
        ui.postDelayed(timeout, 180000);
        try { Adivery.showAd(unit); } catch (RuntimeException error) { finish(id, "failed"); }
    }
    private void finish(long id, String result) {
        if (!state.finish(id, result)) return;
        ui.removeCallbacks(timeout);
        if (active == this) active = null;
        if (listener != null) {
            try { Adivery.removeListener(listener); } catch (RuntimeException ignored) {}
            listener = null;
        }
        if (channel.alive()) channel.emit(result, Long.toString(id));
    }
    public void resume() { foreground = true; run(state.serial); }
    public void pause() { foreground = false; }
    public void close() {
        finish(state.serial, "cancelled");
        owner = null;
    }
}
