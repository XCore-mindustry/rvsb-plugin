package net.voiddustry.redvsblue.util;

import arc.util.Time;
import mindustry.Vars;
import mindustry.content.StatusEffects;
import mindustry.game.Team;
import mindustry.gen.BlockUnitc;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.UnitType;
import net.voiddustry.redvsblue.PlayerData;
import net.voiddustry.redvsblue.RedVsBluePlugin;

import static mindustry.Vars.state;

/**
 * Smite execution. The visuals and sounds are the death effect of the data unit {@code dp-orbital-strike}
 * (config/assets/content/units/orbital-strike.json): it is spawned on the victim, dies after 0.5 s and its
 * death effect plays the whole 10 s orbital cannon sequence. Meanwhile the victim's unit is frozen in place
 * (unmoving, and teleported back 10 times a second if it moved at all); after 10 s the unit dies instantly,
 * even if the player disconnected before or during the strike.
 */
public class OrbitalStrike {
    /** ticks from the vote passing to the kill; must equal lifetime + impact delay in orbital-strike.json */
    private static final float DURATION = 600f;
    private static final float LOCK_INTERVAL = 6f;
    private static final String EFFECT_UNIT = "dp-orbital-strike";

    private static String uuid;
    private static Unit lockedUnit;
    private static float lockX, lockY, time = -1f, lockTimer;

    public static boolean active() {
        return time >= 0f;
    }

    public static Unit resolveUnit(String targetUuid, Player target) {
        if (targetUuid == null) return null;
        PlayerData data = RedVsBluePlugin.players.get(targetUuid);
        if (target != null) {
            if (target.team() != Team.blue) return null;
            if (data != null && isValidTargetUnit(data.getUnit())) return data.getUnit();
            Unit u = target.unit();
            return isValidTargetUnit(u) ? u : null;
        }
        if (data == null || data.getTeam() != Team.blue) return null;
        Unit u = data.getUnit();
        return isValidTargetUnit(u) ? u : null;
    }

    public static void start(Player target) {
        if (target == null) return;
        start(target.uuid(), target, resolveUnit(target.uuid(), target));
    }

    public static void start(String targetUuid, Player target, Unit unit) {
        cancel();
        uuid = targetUuid;
        lockedUnit = unit;
        lockX = unit != null && !unit.dead ? unit.x : (target != null ? target.x : 0f);
        lockY = unit != null && !unit.dead ? unit.y : (target != null ? target.y : 0f);
        time = 0f;
        lockTimer = 0f;

        UnitType effect = Vars.content.unit(EFFECT_UNIT);
        if (effect != null) {
            effect.spawn(Team.derelict, lockX, lockY);
        }
        lock(target, unit);
    }

    public static void cancel() {
        if (time >= 0f && uuid != null) {
            Player target = find();
            Unit unit = resolveActiveUnit(target);
            if (unit != null) unit.unapply(StatusEffects.unmoving);
        }
        time = -1f;
        uuid = null;
        lockedUnit = null;
    }

    /** Called every frame. */
    public static void update() {
        if (time < 0f) return;
        if (!state.isPlaying()) {
            if (!state.isPaused()) cancel();
            return;
        }
        Player target = find();
        Unit unit = resolveActiveUnit(target);
        if (unit == null) {
            Utils.sendBundled("f.vote.escaped", new Object[0]);
            cancel();
            return;
        }
        lockedUnit = unit;

        time += Time.delta;
        lockTimer += Time.delta;
        if (lockTimer >= LOCK_INTERVAL) {
            lockTimer %= LOCK_INTERVAL;
            lock(target, unit);
        }

        if (time >= DURATION) {
            // no item explosion / crash damage: only the target dies
            unit.clearItem();
            unit.spawnedByCore = true;
            unit.kill();
            cancel();
        }
    }

    private static Unit resolveActiveUnit(Player target) {
        Unit resolved = resolveUnit(uuid, target);
        if (resolved != null) return resolved;
        PlayerData data = uuid == null ? null : RedVsBluePlugin.players.get(uuid);
        if (target != null && target.team() != Team.blue) return null;
        if (target == null && data != null && data.getTeam() != Team.blue) return null;
        if (isValidTargetUnit(lockedUnit) && lockedUnit.team == Team.blue) return lockedUnit;
        return null;
    }

    private static boolean isValidTargetUnit(Unit unit) {
        return unit != null && !unit.dead && unit.isValid() && !(unit instanceof BlockUnitc);
    }

    private static void lock(Player target, Unit unit) {
        if (unit == null || unit.dead || unit instanceof BlockUnitc) return;
        unit.apply(StatusEffects.unmoving, DURATION - time + LOCK_INTERVAL * 2f);
        if (Math.abs(unit.x - lockX) > 0.01f || Math.abs(unit.y - lockY) > 0.01f) {
            unit.set(lockX, lockY);
            unit.vel.setZero();
            unit.snapInterpolation();
            if (target != null && target.con != null) Call.setPosition(target.con, lockX, lockY);
        }
    }

    private static Player find() {
        return uuid == null ? null : Groups.player.find(p -> p.uuid().equals(uuid));
    }
}
