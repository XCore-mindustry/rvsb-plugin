package net.voiddustry.redvsblue.game.crux;

final class Drautobalance {
    private Drautobalance() { }

    static float grow(float multiplier, int eligiblePlayers, float seconds) {
        return clamp(multiplier + (eligiblePlayers <= 0 ? 0f
               : (float) Math.sqrt(eligiblePlayers) * Math.max(0f, seconds) * 2.5f / 1000f));
    }

    static float afterDeath(float multiplier, float contribution, float total) {
        if (total <= 0f || contribution <= 0f) return clamp(multiplier);
        return clamp(multiplier * (1f - 3.5f * contribution / total));
    }

    static float ratio(float cruxPower, float bluePower) {
        if (bluePower <= 0.01f) return cruxPower > 0.01f ? 999f : 0f;
        return Math.max(0f, cruxPower) / bluePower;
    }

    static float effective(float multiplier, float ratio) {
        if (Float.isNaN(ratio) || ratio <= 0f) return Math.max(0f, multiplier);
        return Math.max(0f, multiplier - ratio);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1.7f, value));
    }
}
