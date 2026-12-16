package net.voiddustry.redvsblue;

import mindustry.content.UnitTypes;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.type.UnitType;
import net.voiddustry.redvsblue.util.Utils;
import net.voiddustry.redvsblue.player.BlueLevels;
import net.voiddustry.redvsblue.game.stats.MapStats;

@SuppressWarnings("unused")
public class PlayerData {
    private final String name, uuid, ip;
    private int score;
    private int kills;
    private Unit unit;
    private Team team;
    private int evolutionStage;
    private boolean canEvolve;
    private boolean canConstruct;
    private UnitType selectedBoss;
    private int level;
    private int exp;
    private int maxExp;
    private double lastEvolutionTime;
    private double lastRedeemTime;

    public PlayerData(String name, String uuid, String ip, Unit unit, Team team, Integer evolutionStage, Integer level, Integer exp, Integer maxExp) {
        this.name = name;
        this.uuid = uuid;
        this.ip = ip;
        this.unit = unit;
        int stage = RedVsBluePlugin.stage;
        this.score = stage >= 4 ? 55 : stage == 3 ? 40 : stage == 2 ? 25 : 15;
        this.kills = 0;
        this.team = team;
        this.evolutionStage = 1;
        this.canEvolve = false;
        this.canConstruct = false;
        this.selectedBoss = UnitTypes.mace;
        this.level = 1;
        this.exp = 0;
        this.maxExp = BlueLevels.firstLevelExp();
        this.lastEvolutionTime = 0;
        this.lastRedeemTime = 0;
    }

    public PlayerData(Player player) {
        this(player.name(), player.uuid(), player.ip(), null, player.team(), 0, 1, 0, 50);
    }

    public String getName() {
        return name;
    }

    public String getUuid() {
        return uuid;
    }

    public String getIp() {
        return ip;
    }

    public int getScore() {
        return score;
    }

    public Team getTeam() {
        return team;
    }

    public double getLastEvolutionTime() {
        return lastEvolutionTime;
    }
    public double getLastRedeemTime() {
        return lastRedeemTime;
    }

    public void rewardUnitKill(Player player, Unit deadUnit) {
        MapStats.onKill(player);
        int multiplier = Math.max(1, (int) Math.ceil(deadUnit.maxHealth / 1000.0));
        int reward = getLevel() * multiplier;
        addScore(reward);
        Call.label(player.con, "[lime]+" + reward, 2, deadUnit.x, deadUnit.y);
        addExp(1);
        Utils.processLevel(player, this);
    }

    public void addScore(int amount) {
        score += amount;
    }

    public void subtractScore(int amount) {
        score -= amount;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public int getKills() {
        return kills;
    }

    public void setKills(int kills) {
        this.kills = kills;
    }

    public void addKill() {
        this.kills += 1;
    }

    public void setSelectedBoss(UnitType selectedBoss) {
        this.selectedBoss = selectedBoss;
    }

    public UnitType getSelectedBoss() {
        return selectedBoss;
    }

    public void setTeam(Team team) {
        this.team = team;
    }

    public void setUnit(Unit unit) {
        this.unit = unit;
    }

    public Unit getUnit() {
        return unit;
    }

    public void setEvolutionStage(int stage) {
        this.evolutionStage = stage;
    }

    public int getEvolutionStage() {
        return evolutionStage;
    }

    public void setCanEvolve(boolean mode) {
        this.canEvolve = mode;
    }

    public boolean isCanEvolve() {
        return canEvolve;
    }

    public void setCanConstruct(boolean mode) {
        this.canConstruct = mode;
    }

    public boolean CanConstruct() {
        return canConstruct;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public int getLevel() {
        return level;
    }

    public void addExp(int amount) {
        this.exp += amount;
    }

    public void setExp(int amount) {
        this.exp = amount;
    }

    public int getExp() {
        return exp;
    }


    public int getMaxExp() {
        return maxExp;
    }

    public void setMaxExp(int amount) {
        this.maxExp = amount;
    }
    
    public void setLastEvolutionTime(double time) {
        this.lastEvolutionTime = time;
    }
    public void setLastRedeemTime(double time) {
        this.lastRedeemTime = time;
    }
}
