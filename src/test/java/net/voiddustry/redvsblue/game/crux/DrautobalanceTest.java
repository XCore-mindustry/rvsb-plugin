package net.voiddustry.redvsblue.game.crux;

/** Framework-free regression tests; run with ./gradlew drautobalanceTest. */
public final class DrautobalanceTest {
    private static int checks;

    public static void main(String[] args) throws Exception {
        equal(1f, Drautobalance.grow(1f, 0, 3600f), "zero players pauses");
        equal(1.06f, Drautobalance.grow(1f, 1, 60f), "one player: 6 points/minute");
        equal(1.12f, Drautobalance.grow(1f, 4, 60f), "four players: 12 points/minute");
        equal(1.6f, Drautobalance.grow(1f, 100, 60f), "100 players: 60 points/minute");
        for (int players : new int[]{1, 2, 4, 10, 25, 100}) {
            float fullSeconds = (float) (3000d / Math.sqrt(players));
            equal(3f, Drautobalance.grow(0f, players, fullSeconds), "0 to max, N=" + players);
            equal(3f, Drautobalance.grow(1f, players, fullSeconds * 2f / 3f),
                    "100 to max, N=" + players);
        }
        equal(3f, Drautobalance.grow(2.99f, 100, 60f), "upper clamp");
        equal(1f, Drautobalance.grow(1f, 1, -60f), "negative elapsed time ignored");
        equal(1f, Drautobalance.afterDeath(2f, 1000f, 10000f), "10% share halves M");
        equal(0f, Drautobalance.afterDeath(2f, 2000f, 10000f), "20% share zeroes M");
        equal(0f, Drautobalance.afterDeath(3f, 5000f, 10000f), "large share clamps to zero");
        equal(2f, Drautobalance.afterDeath(2f, 1000f, 0f), "zero denominator");
        equal(2f, Drautobalance.afterDeath(2f, 0f, 10000f), "zero contribution");
        equal(0f, Drautobalance.afterDeath(0f, 1000f, 10000f), "death at zero");
        equal(.06f, Drautobalance.grow(0f, 1, 60f), "recovery from zero");
        float changingPlayers = Drautobalance.grow(Drautobalance.grow(1f, 1, 60f), 4, 60f);
        equal(1.18f, changingPlayers, "speed adapts to player count");
        float firstDeath = Drautobalance.afterDeath(2f, 1000f, 10000f);
        equal(1f * (1f - 5f * 1000f / 9000f),
                Drautobalance.afterDeath(firstDeath, 1000f, 9000f), "sequential deaths");
        scoreIntegration();
        System.out.println("Drautobalance: " + checks + " checks passed");
    }

    private static void scoreIntegration() throws Exception {
        var shared = StrengthSpawner.class.getDeclaredField("draMultiplier");
        shared.setAccessible(true);
        float previous = shared.getFloat(null);
        try {
            var enabled = new StrengthSpawner.Spawner(arc.util.serialization.Jval.read(
                    "{drautobalance: true, peak: true, flex: true, tiers: []}"), 1f, "test");
            var second = new StrengthSpawner.Spawner(arc.util.serialization.Jval.read(
                    "{drautobalance: true, tiers: []}"), 1f, "test");
            var disabled = new StrengthSpawner.Spawner(arc.util.serialization.Jval.read(
                    "{tiers: []}"), 1f, "test");
            enabled.value = 100f;
            enabled.target = 200f;
            second.value = 50f;
            disabled.value = 100f;
            for (float multiplier : new float[]{0f, 1f, 2f, 3f}) {
                shared.setFloat(null, multiplier);
                equal(100f * multiplier, enabled.score(), "final enabled score");
                equal(50f * multiplier, second.score(), "second spawner uses same global M");
                equal(100f, disabled.score(), "omitted setting defaults to false");
                equal(100f, enabled.value, "dynamic M does not overwrite flex value");
                equal(200f, enabled.target, "dynamic M does not overwrite peak target");
            }
        } finally {
            shared.setFloat(null, previous);
        }
    }

    private static void equal(float expected, float actual, String description) {
        checks++;
        if (Math.abs(expected - actual) > .00001f) {
            throw new AssertionError(description + ": expected " + expected + ", got " + actual);
        }
    }
}
