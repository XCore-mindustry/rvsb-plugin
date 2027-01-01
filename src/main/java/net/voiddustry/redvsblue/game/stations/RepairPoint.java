package net.voiddustry.redvsblue.game.stations;

import net.voiddustry.redvsblue.util.AuraCircle;
import net.voiddustry.redvsblue.util.StationFx;
import arc.graphics.Color;
import arc.util.Timer;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.content.Fx;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;

import mindustry.world.Tile;
import net.voiddustry.redvsblue.Bundle;
import net.voiddustry.redvsblue.game.building.TileLog;
import net.voiddustry.redvsblue.game.stations.stationData.StationData;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voiddustry.redvsblue.RedVsBluePlugin.players;

public class RepairPoint {
    private static final Map<String, StationData> repairPointsMap = new ConcurrentHashMap<>();

    public static void initTimer() {
        Timer.schedule(() -> repairPointsMap.forEach((owner, pointData) -> {
            if (StationUtils.isDeconstructing(pointData.tileOn())) return;
            int centerX = pointData.tileOn().x * 8;
            int centerY = pointData.tileOn().y * 8;

            StationFx.pulse(centerX, centerY, 32, StationFx.repair);
            StationFx.flash(pointData.tileOn().block(), centerX, centerY, StationFx.repair);

            Groups.unit.each(u -> {
                if (u.team == Team.blue) {
                    if (u.dst(centerX, centerY) <= 32) {
                        if (u.health <= u.type.health) {
                            float add = u.type.health * 0.02f;
                            if (u.type.health >= 8200) {
                                add = u.type.health * 0.0125f;
                            } else if (u.type.health <= 130) {
                                add = u.type.health * 0.025f;
                            }

                            u.health += add;
                            StationFx.label("[lime]+" + add, 1, u.x, u.y);
                        }
                    }
                }
            });

        }), 0, 1);
        Timer.schedule(RepairPoint::renderRepairPoints, 0, 1);
    }

    /** Drops the station on this exact tile, if any. */
    public static boolean removeAt(Tile tile) {
        if (tile == null) return false;
        for (String key : repairPointsMap.keySet()) {
            StationData data = repairPointsMap.get(key);
            if (data != null && data.tileOn() == tile) {
                repairPointsMap.remove(key);
                data.destroy();
                return true;
            }
        }
        return false;
    }

    /** Breaks this player's repair point, if any. Called on death. */
    public static void destroyFor(Player player) {
        if (player == null) return;
        StationData data = repairPointsMap.remove(player.uuid());
        if (data == null) return;

        data.destroy();
        Tile tile = data.tileOn();
        if (tile != null && tile.block() == Blocks.mender && tile.build != null) {
            tile.build.kill();
        }
    }

    public static boolean owns(String uuid) {
        return repairPointsMap.containsKey(uuid);
    }

    public static boolean ownsAt(String uuid, Tile tile) {
        if (uuid == null || tile == null) return false;
        StationData data = repairPointsMap.get(uuid);
        return data != null && data.tileOn() == tile;
    }

    public static void buyRepairPoint(Player player, Tile tile) {
        if (players.get(player.uuid()).getScore() < 10) {
            player.sendMessage(Bundle.format("station.not-enough-money", Bundle.findLocale(player.locale), 10));
        } else {
            if (!repairPointsMap.containsKey(player.uuid())) {
                if (!player.dead()) {
                    Tile playerTileOn = player.tileOn();
                    Tile tileUnderPlayer = Vars.world.tile(playerTileOn.x, playerTileOn.y - 1);
                    if (tile == null) {
                        tile = tileUnderPlayer;
                    }

                    if ((!player.dead() && player.team() == Team.blue && StationUtils.isFreeTile(tile))) {
                        String text = player.name + "[gold]'s\n[cyan]Repair Point";
                        mindustry.gen.WorldLabel label = StationUtils.createStationLabel(tile, text);
                        StationData repairPointsData = new StationData(player, tile, label, AuraCircle.fixed(tile.x * 8, tile.y * 8, 32, StationFx.repair));
                        repairPointsMap.put(player.uuid(), repairPointsData);
                        Call.constructFinish(tile, Blocks.mender, null, (byte) 0, Team.blue, null);
                        TileLog.record(player, Blocks.mender, tile);
                        StationFx.at(Fx.teleportActivate, tile.x*8, tile.y*8, 0, StationFx.repair, null, 48);
                        players.get(player.uuid()).subtractScore(10);
                    }
                }
            }
        }
    }

    public static void renderRepairPoints() {
        repairPointsMap.forEach((owner, repairPoint) -> {
            if (repairPoint != null) {
                if (!StationUtils.isStationTile(repairPoint.tileOn(), Blocks.mender) || repairPoint.owner().team() != Team.blue) {
                    repairPointsMap.remove(owner);
                    repairPoint.destroy();
                    if (repairPoint.tileOn().block() == Blocks.mender) {
                        repairPoint.tileOn().build.kill();
                    }
                } else if (StationUtils.isDeconstructing(repairPoint.tileOn())) {
                    StationUtils.markDeconstructing(repairPoint);
                }
            }
        });
    }

    public static void clearPoints() {
        repairPointsMap.values().forEach(StationData::destroy);
        repairPointsMap.clear();
    }
}
