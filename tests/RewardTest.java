package org.moi.adivery;

public final class RewardTest {
    public static void main(String[] args) {
        RewardState state = new RewardState();
        long id = 0;
        for (String result : new String[]{"earned", "skipped", "failed", "cancelled", "timeout"}) {
            ++id;
            assert state.begin(id, false);
            assert !state.finish(id - 1, "failed");
            assert !state.finish(id, "earned");
            state.loaded = true;
            assert !state.start(id, true);
            state.requested = true;
            assert !state.start(id, false);
            assert state.start(id, true);
            assert !state.start(id, true);
            assert state.finish(id, result);
            assert !state.finish(id, result);
            assert !state.begin(id, true);
        }
    }
}
