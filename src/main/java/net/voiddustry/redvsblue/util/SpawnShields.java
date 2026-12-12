package net.voiddustry.redvsblue.util;

import arc.Events;
import arc.files.Fi;
import arc.struct.ObjectMap;
import arc.struct.Seq;
import arc.util.Log;
import arc.util.Strings;
import arc.util.Timer;
import arc.util.serialization.Jval;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.game.EventType;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.maps.Map;
import mindustry.mod.data.PatchAsset;
import mindustry.world.Block;
import mindustry.world.Tile;
import mindustry.world.blocks.defense.BaseShield;
import net.voiddustry.redvsblue.Bundle;
import net.voiddustry.redvsblue.game.crux.StrengthSpawner;

/**
 * Places an invisible 1x1 {@link BaseShield} on every map {@code spawn} overlay.
 * Only maps listed in {@code rvsbUnits/spawnShield.hjson} are affected, and shields appear only
 * after the balancer's HP metric reaches the configured threshold.
 */
public final class SpawnShields {
    private static final String CONFIG = "rvsbUnits/spawnShield";
    /** Server data patch carrying the per-map radius to clients; replaced on every map load. */
    private static final String PATCH_PATH = "server-assets/patches/zz-rvsb-spawn-shield.json";

    private static boolean enabled = true;
    private static String blockName = "dp-spawn-shield";
    private static float radius = 64f;
    private static int health = 2147483000;

    private static boolean allMaps;
    private static final Seq<String> maps = new Seq<>();
    /** Per-map radius overrides, keyed by lower-case map file name or display name. */
    private static final ObjectMap<String, Float> mapRadius = new ObjectMap<>();
    /** Map that is about to be loaded (set by the map vote); null when unknown. */
    private static Map pendingMap;
    /** Radius sent to clients for the current world, or -1 if no patch was applied. */
    private static float patchedRadius = -1f;

    private static boolean activationEnabled = true;
    private static float activationHp = 1000f;
    private static float activationDelay = 20f;
    private static String activationMetric = "decaying";
    private static String activationSpawner = "";

    private static boolean placedThisWorld;
    private static boolean announced;
    private static int worldGen;
    private static final Seq<Tile> shieldTiles = new Seq<>();

    private SpawnShields() {
    }

    /** Registers the world-load hook and the activation timer. Safe to call more than once. */
    public static synchronized void init() {
        load();
        // Block fields are not synced: clients draw the shield and push their own units with the
        // radius from their copy of the block. So the radius travels as a data patch that is
        // embedded into the world data, added while the new map's patches are being loaded.
        Events.on(EventType.DataPatchLoadEvent.class, event -> {
            load();
            event.assets.remove(a -> PATCH_PATH.equals(a.path));
            patchedRadius = -1f;
            if (!enabled) return;
            float r = pendingMap != null ? radiusFor(pendingMap.file.nameWithoutExtension(),
                    Strings.stripColors(pendingMap.name())) : radius;
            if (r <= 0f) return;
            PatchAsset patch = new PatchAsset("{\"name\":\"rvsb spawn shield radius\",\"block."
                    + blockName + "\":{\"radius\":" + r + "}}");
            patch.setPath(PATCH_PATH);
            event.assets.add(patch);
            patchedRadius = r;
        });
        Events.on(EventType.WorldLoadEvent.class, event -> {
            load();
            pendingMap = null;
            worldGen++;
            placedThisWorld = false;
            announced = false;
            shieldTiles.clear();
        });
        Timer.schedule(SpawnShields::tick, 1f, 1f);
    }

    private static void load() {
        enabled = true;
        blockName = "dp-spawn-shield";
        radius = 64f;
        health = 2147483000;
        allMaps = false;
        maps.clear();
        mapRadius.clear();
        activationEnabled = true;
        activationHp = 1000f;
        activationDelay = 20f;
        activationMetric = "decaying";
        activationSpawner = "";

        Fi file = Vars.dataDirectory.child(CONFIG + ".hjson");
        if (!file.exists()) file = Vars.dataDirectory.child(CONFIG + ".json");
        if (!file.exists()) {
            // No config: keep the old behaviour, guard every map, but still wait for the threshold.
            allMaps = true;
            return;
        }

        try {
            Jval root = Jval.read(file.readString());
            enabled = root.getBool("enabled", true);
            blockName = root.getString("block", blockName);
            radius = root.getFloat("radius", radius);
            health = root.getInt("health", health);
            allMaps = root.getBool("all", false);
            if (root.has("maps")) {
                for (Jval value : root.get("maps").asArray()) {
                    String name = value.asString().trim();
                    if (!name.isEmpty()) maps.add(name);
                }
            }
            if (root.has("mapRadius")) {
                for (var entry : root.get("mapRadius").asObject()) {
                    String name = entry.key.trim().toLowerCase();
                    if (!name.isEmpty()) mapRadius.put(name, entry.value.asFloat());
                }
            }
            if (root.has("activation")) {
                Jval activation = root.get("activation");
                activationEnabled = activation.getBool("enabled", true);
                activationHp = activation.getFloat("hp", activationHp);
                activationDelay = activation.getFloat("delay", activationDelay);
                activationMetric = activation.getString("metric", activationMetric);
                activationSpawner = activation.getString("spawner", activationSpawner);
            }
        } catch (Throwable t) {
            Log.err("[SpawnShields] failed to read @", file.path());
            Log.err(t);
        }
    }

    private static String mapFile() {
        return Vars.state.map != null && Vars.state.map.file != null
                ? Vars.state.map.file.nameWithoutExtension() : "";
    }

    private static String mapName() {
        return Vars.state.map != null ? Strings.stripColors(Vars.state.map.name()) : "";
    }

    /** Call right before {@code world.loadMap(map)} so the new map's radius reaches clients. */
    public static void prepare(Map map) {
        pendingMap = map;
    }

    private static float radiusFor(String file, String display) {
        Float r = mapRadius.get(file.toLowerCase());
        if (r == null) r = mapRadius.get(display.toLowerCase());
        return r != null ? r : radius;
    }

    private static boolean activeForMap() {
        if (allMaps) return true;
        String file = mapFile();
        String display = mapName();
        for (String map : maps) {
            if (map.equalsIgnoreCase(file) || map.equalsIgnoreCase(display)) return true;
        }
        return false;
    }

    private static void tick() {
        if (!enabled || Vars.net.client() || !Vars.state.isGame() || Vars.world == null) return;

        if (placedThisWorld) {
            maintain();
            return;
        }
        if (announced || !activeForMap()) return;

        if (activationEnabled && activationHp > 0f) {
            float hp = StrengthSpawner.balancerHp(activationMetric, activationSpawner);
            if (hp < activationHp) return;

            announced = true;
            notifyPlayers();
            Log.info("[SpawnShields] balancer HP @ >= @; announcing shields in @s",
                    Math.round(hp), Math.round(activationHp), Math.round(activationDelay));

            int gen = worldGen;
            if (activationDelay <= 0f) {
                place();
                return;
            }
            Timer.schedule(() -> {
                if (gen != worldGen || placedThisWorld || !Vars.state.isGame() || !activeForMap()) return;
                place();
            }, activationDelay);
            return;
        }

        place();
    }

    private static void notifyPlayers() {
        for (Player player : Groups.player) {
            if (player.con != null && player.con.isConnected()) {
                Call.announce(player.con, Bundle.format("spawnShield.incoming",
                        Bundle.findLocale(player.locale), String.valueOf(Math.round(activationDelay))));
            }
        }
    }

    private static void place() {
        placedThisWorld = true;
        shieldTiles.clear();

        Block block = Vars.content.block(blockName);
        if (block == null) block = Vars.content.block("spawn-shield");
        if (!(block instanceof BaseShield shieldBlock)) {
            Log.warn("[SpawnShields] block '@' not found or not a BaseShield; spawn shields disabled", blockName);
            return;
        }

        float r = radiusFor(mapFile(), mapName());
        if (patchedRadius > 0f && Math.abs(patchedRadius - r) > 0.01f) {
            // Map loaded outside the vote (host/load command): clients got another radius, keep both sides equal.
            Log.warn("[SpawnShields] map '@' was loaded without prepare(); using radius @ instead of @",
                    mapName(), patchedRadius, r);
            r = patchedRadius;
        }
        if (r > 0f) shieldBlock.radius = r;
        if (health > 0) shieldBlock.health = health;

        int placed = 0, skipped = 0;
        Seq<String> occupied = new Seq<>();
        for (int y = 0; y < Vars.world.height(); y++) {
            for (int x = 0; x < Vars.world.width(); x++) {
                Tile tile = Vars.world.tile(x, y);
                if (tile == null || tile.overlay() != Blocks.spawn) continue;

                shieldTiles.add(tile);

                if (tile.block() == shieldBlock) {
                    skipped++;
                    continue;
                }
                if (tile.block() != Blocks.air) {
                    skipped++;
                    if (occupied.size < 6) occupied.add("(" + x + "," + y + ") " + tile.block().name);
                    continue;
                }

                spawnShield(tile, shieldBlock);
                placed++;
            }
        }

        if (placed + skipped == 0) {
            Log.warn("[SpawnShields] no spawn overlays found on map '@'", mapName());
        } else {
            Log.info("[SpawnShields] placed @ spawn shield(s), skipped @ occupied spawn tile(s)", placed, skipped);
            if (!occupied.isEmpty()) {
                Log.info("[SpawnShields] occupied spawn tiles: @", occupied.toString(", "));
            }
        }
    }

    /** Keeps placed shields alive and re-places ones that were destroyed or removed. */
    private static void maintain() {
        if (!activeForMap() || shieldTiles.isEmpty()) return;

        Block block = Vars.content.block(blockName);
        if (block == null) block = Vars.content.block("spawn-shield");
        if (!(block instanceof BaseShield shieldBlock)) return;

        int restored = 0;
        for (Tile tile : shieldTiles) {
            if (tile == null) continue;

            if (tile.block() == shieldBlock) {
                if (tile.build instanceof BaseShield.BaseShieldBuild shield && shield.health() < shield.maxHealth()) {
                    shield.health(shield.maxHealth());
                }
            } else if (tile.block() == Blocks.air) {
                spawnShield(tile, shieldBlock);
                restored++;
            }
        }
        if (restored > 0) {
            Log.info("[SpawnShields] restored @ spawn shield(s)", restored);
        }
    }

    private static void spawnShield(Tile tile, BaseShield shieldBlock) {
        Call.constructFinish(tile, shieldBlock, null, (byte) 0, Team.crux, null);
        if (tile.build instanceof BaseShield.BaseShieldBuild shield) {
            shield.smoothRadius = shieldBlock.radius;
            shield.health(shield.maxHealth());
        }
    }
}
