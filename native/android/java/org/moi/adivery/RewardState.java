package org.moi.adivery;

// UI thread only. Listener instances capture a specific serial.
final class RewardState {
    long serial;
    boolean terminal = true, loaded, showing, requested;
    boolean begin(long id, boolean show) {
        if (id <= serial || !terminal) return false;
        serial = id;
        terminal = loaded = showing = false;
        requested = show;
        return true;
    }
    boolean live(long id) { return !terminal && serial == id; }
    boolean start(long id, boolean foreground) {
        if (!live(id) || !foreground || !requested || showing || !loaded) return false;
        return showing = true;
    }
    boolean finish(long id, String result) {
        if (!live(id) || (!showing && ("earned".equals(result) || "skipped".equals(result)))) return false;
        return terminal = true;
    }
}
