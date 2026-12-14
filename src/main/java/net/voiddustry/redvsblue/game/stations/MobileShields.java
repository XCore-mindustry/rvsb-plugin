package net.voiddustry.redvsblue.game.stations;

import arc.Events;
import arc.struct.ObjectMap;
import arc.struct.Seq;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.content.Fx;
import mindustry.entities.abilities.Ability;
import mindustry.entities.abilities.ShieldArcAbility;
import mindustry.game.EventType;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.StatusEffect;
import mindustry.type.UnitType;
import mindustry.world.Block;
import mindustry.world.Tile;
import mindustry.world.blocks.ConstructBlock;
import net.voiddustry.redvsblue.Bundle;
import net.voiddustry.redvsblue.PlayerData;
import net.voiddustry.redvsblue.RedVsBluePlugin;
import net.voiddustry.redvsblue.game.building.BuildRules;

/**
 * Mobile shields: buying the {@code dp-mobile-shield} block spawns a {@code dp-mobile-shield-unit}
 * instead of building it. The unit is only an arc shield: every update the health it lost
 * (lasers, splash, statuses - anything the arc did not absorb) is taken from the shield and the
 * health is restored, so the unit can die only when its shield breaks.
 */
public final class MobileShields {
    public static final int LIMIT = 1;
    /** First stage at which the shield can be bought. */
    public static final int MIN_STAGE = 10;

    private static final ObjectMap<String, Seq<Unit>> owned = new ObjectMap<>();

    private MobileShields() {
    }

    public static void init() {
        Events.on(EventType.WorldLoadEvent.class, e -> owned.clear());
        Events.run(EventType.Trigger.update, MobileShields::update);
    }

    private static Block block() {
        return Vars.content.block("dp-mobile-shield");
    }

    private static UnitType unitType() {
        return Vars.content.unit("dp-mobile-shield-unit");
    }

    public static boolean isBlock(Block block) {
        return block != null && block == block();
    }

    /** Alive mobile shields of this player. */
    public static int count(String uuid) {
        Seq<Unit> units = owned.get(uuid);
        if (units == null) return 0;
        units.removeAll(u -> u == null || u.dead() || !u.isAdded());
        return units.size;
    }

    public static boolean available() {
        return RedVsBluePlugin.stage >= MIN_STAGE;
    }

    public static boolean isUnit(Unit unit) {
        return unit != null && unit.type != null && unit.type == unitType();
    }

    /**
     * Buys a mobile shield: from a build plan ({@code tile} = plan tile, the plan is also dropped on the
     * client) or from the stations menu ({@code tile == null}, spawned at the player).
     */
    public static void buy(Player player, Tile tile) {
        if (tile != null) {
            if (tile.block() instanceof ConstructBlock) tile.setNet(Blocks.air, Team.derelict, 0);
            if (player.con != null) Call.removeQueueBlock(player.con, tile.x, tile.y, false);
        }

        PlayerData data = RedVsBluePlugin.players.get(player.uuid());
        UnitType type = unitType();
        Block block = block();
        if (data == null || type == null || block == null || player.dead() || player.team() != Team.blue) return;

        // plans are already filtered by BuildRules; messages are only for the stations menu (no chat spam)
        boolean menu = tile == null;
        if (!available()) {
            if (menu) player.sendMessage(Bundle.format("mobileShield.stage", Bundle.findLocale(player.locale), MIN_STAGE));
            return;
        }

        int cost = BuildRules.cost(block);
        if (data.getScore() < cost) {
            player.sendMessage(Bundle.format("station.not-enough-money", Bundle.findLocale(player.locale), cost));
            return;
        }
        if (count(player.uuid()) >= LIMIT) {
            if (menu) player.sendMessage(Bundle.format("mobileShield.limit", Bundle.findLocale(player.locale), LIMIT));
            return;
        }

        float x = tile != null ? tile.worldx() + block.offset : player.x;
        float y = tile != null ? tile.worldy() + block.offset : player.y;
        data.subtractScore(cost);
        Unit unit = type.spawn(player.team(), x, y, 90f);
        noKills(unit);
        owned.get(player.uuid(), Seq::new).add(unit);
    }

    /** Red never gets a kill for a mobile shield. */
    private static void noKills(Unit unit) {
        StatusEffect status = Vars.content.statusEffect("dp-no-register-kills");
        if (status != null && !unit.hasEffect(status)) unit.apply(status, 60f * 60f * 60f);
    }

    private static void update() {
        if (Vars.net.client() || !Vars.state.isGame()) return;
        for (Seq<Unit> units : owned.values()) {
            for (int i = units.size - 1; i >= 0; i--) {
                Unit unit = units.get(i);
                if (unit == null || unit.dead() || !unit.isAdded()) {
                    units.remove(i);
                    continue;
                }
                ShieldArcAbility shield = shieldOf(unit);
                if (shield == null) continue;

                float lost = unit.maxHealth() - unit.health();
                if (lost > 0f) {
                    shield.data -= lost;
                    unit.health(unit.maxHealth());
                }
                noKills(unit);
                if (shield.data <= 0f) {
                    Call.effect(Fx.shieldBreak, unit.x, unit.y, 12f, unit.team.color);
                    units.remove(i);
                    unit.kill();
                }
            }
        }
    }

    private static ShieldArcAbility shieldOf(Unit unit) {
        for (Ability ability : unit.abilities) {
            if (ability instanceof ShieldArcAbility arc) return arc;
        }
        return null;
    }
}
