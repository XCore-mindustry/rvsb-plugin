package net.voiddustry.redvsblue.util;

import arc.files.Fi;
import arc.struct.ObjectMap;
import arc.util.Log;
import arc.util.Timer;
import arc.util.serialization.Jval;
import mindustry.Vars;
import net.voiddustry.redvsblue.RedVsBluePlugin;
import net.voiddustry.redvsblue.evolution.Evolutions;
import net.voiddustry.redvsblue.player.BlueLevels;
import net.voiddustry.redvsblue.game.crux.CruxSpawning;
import net.voiddustry.redvsblue.game.crux.StagePacing;
import net.voiddustry.redvsblue.game.crux.StageUnits;
import net.voiddustry.redvsblue.game.crux.StrengthSpawner;
import net.voiddustry.redvsblue.game.stations.StationBreaking;

/**
 * Re-reads {@code config/rvsbUnits/*} when a file there changes, without waiting for the next map.
 * A file that no longer parses is left alone, so the previous values stay in use.
 */
public final class ConfigWatcher {
    private static final String DIR = "rvsbUnits";
    private static final float INTERVAL = 2f;

    private static final ObjectMap<String, Long> stamps = new ObjectMap<>();
    private static boolean started;

    private ConfigWatcher() {
    }

    public static synchronized void init() {
        if (started) return;
        started = true;
        scan(false);
        Timer.schedule(() -> scan(true), INTERVAL, INTERVAL);
    }

    private static void scan(boolean apply) {
        Fi dir = Vars.dataDirectory.child(DIR);
        if (!dir.exists()) return;
        for (Fi file : dir.findAll(ConfigWatcher::isConfig)) {
            String key = file.absolutePath();
            long time = file.lastModified();
            Long old = stamps.get(key);
            if (old != null && old == time) continue;
            stamps.put(key, time);
            if (apply) reload(file);
        }
    }

    private static boolean isConfig(Fi file) {
        String name = file.name();
        return (name.endsWith(".hjson") || name.endsWith(".json")) && !name.contains(".example.");
    }

    private static void reload(Fi file) {
        String name = file.parent().name().equals("mapspawns") ? "mapspawns/" + file.name() : file.name();
        Runnable loader = loaderFor(file);
        if (loader == null) return;

        try {
            Jval.read(file.readString());
        } catch (Throwable t) {
            Log.err("config @ was changed but has errors, old values kept: @", name, t.getMessage());
            return;
        }

        try {
            loader.run();
            Log.info("config @ was changed (reloaded)", name);
            if (name.startsWith("spawnShield.")) Log.info("spawnShield radius changes apply from the next map");
        } catch (Throwable t) {
            Log.err("config @ was changed but failed to reload", name);
            Log.err(t);
        }
    }

    private static Runnable loaderFor(Fi file) {
        if (file.parent().name().equals("mapspawns")) return StrengthSpawner::load;
        return switch (file.nameWithoutExtension()) {
            case "stagePacing" -> () -> {
                StagePacing.load();
                RedVsBluePlugin.finalStage = StagePacing.finalStage();
            };
            case "cruxSpawning" -> CruxSpawning::load;
            case "stages" -> StageUnits::load;
            case "spawns", "unitWeights" -> StrengthSpawner::load;
            case "evolutions" -> Evolutions::load;
            case "blueLevels" -> BlueLevels::load;
            case "stationBreaking" -> StationBreaking::load;
            case "mapArea" -> MapAreaGuard::load;
            case "spawnShield" -> SpawnShields::load;
            default -> null;
        };
    }
}
