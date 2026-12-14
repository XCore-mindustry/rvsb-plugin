package net.voiddustry.redvsblue.player;

import mindustry.content.Blocks;
import mindustry.content.UnitTypes;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.logic.LAccess;
import mindustry.Vars;

import mindustry.gen.Unit;
import mindustry.net.Administration;
import mindustry.type.UnitType;
import net.voiddustry.redvsblue.Bundle;
import net.voiddustry.redvsblue.PlayerData;
import net.voiddustry.redvsblue.RedVsBluePlugin;
import net.voiddustry.redvsblue.game.crux.BlueRespawn;

import static net.voiddustry.redvsblue.util.Utils.playerCount;

public class Hud {
    public static void update() {

        int minutes = (int) Math.floor(RedVsBluePlugin.stageTimer / 60);
        int seconds = (int) (RedVsBluePlugin.stageTimer - minutes * 60);

        String minutesString = ((minutes < 10)? "0" : "") + minutes;
        String secondsString = ((seconds < 10)? "0" : "") + seconds;

        String time = minutesString + ":" + secondsString;
        String playersText = "[royal]\uE872 " + playerCount(Team.blue) + " [scarlet]\uE872 " + playerCount(Team.crux) + "[gray] | [white]\uE872 " + playerCount();


        Groups.unit.each(u -> {
            if (u.team == Team.crux) {
                u.setProp(LAccess.ammo, u.type.ammoCapacity);
            }

        });



        Groups.player.each(player -> {
            Unit unit = player.unit();
           
            PlayerData data = RedVsBluePlugin.players.get(player.uuid());
            if (!(data == null)) {
    
                if(!RedVsBluePlugin.players.containsKey(player.uuid())) {
                    RedVsBluePlugin.players.put(player.uuid(), new PlayerData(player));
                }
        
                String textHud = (data.getLevel() >= BlueLevels.maxLevel())? "[scarlet]Max" : "[accent]" + data.getExp() + " / " + data.getMaxExp();
      
                String hudText = "";
                if (!(player.unit() == null)) {
                    hudText = Bundle.format("game.hud", Bundle.findLocale(player.locale()), Administration.Config.serverName.get(), Math.floor(unit.health()), Math.floor(unit.shield()), data.getScore(), RedVsBluePlugin.stage, time, playersText, data.getLevel(), textHud);
                } else {
                    hudText = Bundle.format("game.hud", Bundle.findLocale(player.locale()), Administration.Config.serverName.get(), "-", "-", data.getScore(), RedVsBluePlugin.stage, time, playersText, data.getLevel(), textHud);
                }
    
                Call.setHudText(player.con, hudText);
                
                // fallback for the per-frame check in CruxUnit; only blue players, crux players keep their team and unit
                if (RedVsBluePlugin.playing && player.team() == Team.blue && data.getUnit() != null && data.getUnit().dead) {
                    BlueRespawn.onDeath(player);
                }
                
                if (RedVsBluePlugin.playing && data.getUnit() != null && player.team() == Team.blue) {
                    if (!data.getUnit().dead) {
                        net.voiddustry.redvsblue.util.Utils.assignUnit(player, data.getUnit());
                    }
                }
            }
        });
    }
}
