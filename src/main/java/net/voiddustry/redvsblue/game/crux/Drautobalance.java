package net.voiddustry.redvsblue.game.crux;

/** Pure arithmetic for the shared dynamic score multiplier (1 = 100%). */
final class Drautobalance {
    private Drautobalance() { }

    static float grow(float multiplier, int eligiblePlayers, float seconds) {
        // 0 -> 3 takes 50 / sqrt(N) minutes, i.e. sqrt(N) / 1000 per second.
        return clamp(multiplier + (eligiblePlayers <= 0 ? 0f
                : (float) Math.sqrt(eligiblePlayers) * Math.max(0f, seconds) / 1000f));
    }

    static float afterDeath(float multiplier, float contribution, float total) {
        if (total <= 0f || contribution <= 0f) return clamp(multiplier);
        return clamp(multiplier * (1f - 3.5f * contribution / total));
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(2f, value));
    }
}
