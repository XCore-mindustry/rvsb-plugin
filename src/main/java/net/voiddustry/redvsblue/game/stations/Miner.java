package net.voiddustry.redvsblue.game.stations;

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
import net.voiddustry.redvsblue.PlayerData;
import net.voiddustry.redvsblue.game.building.TileLog;
import net.voiddustry.redvsblue.game.stations.stationData.MinerData;
import net.voiddustry.redvsblue.util.Utils;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voiddustry.redvsblue.RedVsBluePlugin.players;

public class Miner {

    private static final Map<String, MinerData> minersMap = new ConcurrentHashMap<>();

    public static void initTimer() {
        Timer.schedule(() -> minersMap.forEach((owner, minerData) -> {
            if (StationUtils.isDeconstructing(minerData.getTileOn())) return;
            PlayerData data = players.get(minerData.getOwner().uuid());
            data.addScore(minerData.getLvl());
            minerData.addExp(1);

            Utils.label(minerData.getTileOn().centerX()*8, minerData.getTileOn().centerY()*8, "[lime]+" + minerData.getLvl(), 5, 0.8F);
            if (minerData.getExp() >= minerData.getMaxExp()) {
                minerData.addLvl();
                int expLimit = minerData.getMaxExp();
                int expLimitToSet = expLimit + expLimit/2;
                minerData.setMaxExp(expLimitToSet);
                minerData.setExp(0);
            }
            minerData.updateLabel();
        }), 0, 20);
        Timer.schedule(Miner::renderMiners, 0, 1);
    }

    /** Drops the station on this exact tile, if any. */
    public static boolean removeAt(Tile tile) {
        if (tile == null) return false;
        for (String key : minersMap.keySet()) {
            MinerData data = minersMap.get(key);
            if (data != null && data.getTileOn() == tile) {
                minersMap.remove(key);
                data.destroy();
                return true;
            }
        }
        return false;
    }

    /** Breaks this player's miner, if any. Called on death. */
    public static void destroyFor(Player player) {
        if (player == null) return;
        MinerData data = minersMap.remove(player.uuid());
        if (data == null) return;

        data.destroy();
        Tile tile = data.getTileOn();
        if (tile != null && tile.block() == Blocks.pulverizer && tile.build != null) {
            tile.build.kill();
        }
    }

    public static boolean owns(String uuid) {
        return minersMap.containsKey(uuid);
    }

    public static boolean ownsAt(String uuid, Tile tile) {
        if (uuid == null || tile == null) return false;
        MinerData data = minersMap.get(uuid);
        return data != null && data.getTileOn() == tile;
    }

    public static void buyMiner(Player player, Tile tile) {
        if ((!(players.get(player.uuid()) == null)) && players.get(player.uuid()).getScore() < 20) {
            player.sendMessage(Bundle.format("station.not-enough-money", 20));
        } else {
            if (!minersMap.containsKey(player.uuid())) {
                if (!player.dead()) {
                    Tile playerTileOn = player.tileOn();
                    Tile tileUnderPlayer = Vars.world.tile(playerTileOn.x, playerTileOn.y - 1);
                    if (tile == null) {
                        tile = tileUnderPlayer;
                    }

                    if ((!player.dead() && player.team() == Team.blue && StationUtils.isFreeTile(tile))) {
                        String text = player.name + "[gold]'s Miner\n[gray][ [gold]1[] | [accent]0 / 15[gray] ]";
                        mindustry.gen.WorldLabel label = StationUtils.createStationLabel(tile, text);
                        MinerData minerData = new MinerData(player, tile, label);
                        minersMap.put(player.uuid(), minerData);
                        Call.constructFinish(tile, Blocks.pulverizer, null, (byte) 0, Team.blue, null);
                        TileLog.record(player, Blocks.pulverizer, tile);
                        Call.effect(Fx.explosion, tile.x*8, tile.y*8, 5, Color.red);
                        players.get(player.uuid()).subtractScore(20);
                    }
                }
            }
        }
    }

    public static void renderMiners() {
        minersMap.forEach((owner, miner) -> {
            if (miner != null) {
                if (!StationUtils.isStationTile(miner.getTileOn(), Blocks.pulverizer) || miner.getOwner().team() != Team.blue) {
                    minersMap.remove(owner, miner);
                    miner.destroy();
                    if (miner.getTileOn().block() == Blocks.pulverizer) {
                        miner.getTileOn().build.kill();
                    }
                } else if (StationUtils.isDeconstructing(miner.getTileOn())) {
                    miner.updateLabel();
                }
            }
        });
    }

    public static void clearMiners() {
        minersMap.values().forEach(MinerData::destroy);
        minersMap.clear();
    }
}
