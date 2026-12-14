package net.voiddustry.redvsblue.player;

import arc.files.Fi;
import arc.util.Log;
import arc.util.serialization.Jval;
import mindustry.Vars;

/**
 * Blue player levels, loaded from config/rvsbUnits/blueLevels.hjson.
 * Every red unit killed gives 1 exp; the level multiplies the points paid per kill.
 */
public final class BlueLevels {
    private static final String CONFIG = "rvsbUnits/blueLevels";
    private static final int DEFAULT_FIRST_LEVEL_EXP = 80;
    private static final float DEFAULT_GROWTH = 0.25f;
    private static final int DEFAULT_MAX_LEVEL = 5;

    private static int firstLevelExp = DEFAULT_FIRST_LEVEL_EXP;
    private static float growth = DEFAULT_GROWTH;
    private static int maxLevel = DEFAULT_MAX_LEVEL;

    private BlueLevels() {
    }

    public static void load() {
        firstLevelExp = DEFAULT_FIRST_LEVEL_EXP;
        growth = DEFAULT_GROWTH;
        maxLevel = DEFAULT_MAX_LEVEL;

        Fi hjson = Vars.dataDirectory.child(CONFIG + ".hjson");
        Fi json = Vars.dataDirectory.child(CONFIG + ".json");
        Fi file = !hjson.exists() && json.exists() ? json : hjson;
        if (!file.exists()) {
            Log.warn("[BlueLevels] @ not found, using defaults", file.absolutePath());
            return;
        }

        try {
            Jval root = Jval.read(file.readString());
            firstLevelExp = Math.max(1, root.getInt("firstLevelExp", DEFAULT_FIRST_LEVEL_EXP));
            growth = Math.max(0f, root.getFloat("growth", DEFAULT_GROWTH));
            maxLevel = Math.max(1, root.getInt("maxLevel", DEFAULT_MAX_LEVEL));
        } catch (Throwable t) {
            Log.err("[BlueLevels] failed to read " + file.path(), t);
        }
    }

    /** Kills needed for the first level-up. */
    public static int firstLevelExp() {
        return firstLevelExp;
    }

    /** Kills needed for the next level-up, given the exp at which the current one happened. */
    public static int nextLevelExp(int exp) {
        return exp + (int) (exp * growth);
    }

    public static int maxLevel() {
        return maxLevel;
    }
}
