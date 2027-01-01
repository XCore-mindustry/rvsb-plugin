package net.voiddustry.redvsblue.game.building;

import arc.math.geom.Point2;
import arc.struct.IntMap;
import mindustry.Vars;
import mindustry.gen.Player;
import mindustry.world.Block;
import mindustry.world.Tile;
import net.voiddustry.redvsblue.Bundle;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;

public final class TileLog {
    private static final int MAX_PER_TILE = 5;
    private static final IntMap<Deque<Entry>> history = new IntMap<>();

    private TileLog() {
    }

    public static synchronized void clear() {
        history.clear();
    }

    public static synchronized void record(Player player, Block block, Tile origin) {
        if (player == null || block == null || origin == null) return;

        Tile center = origin.build != null && origin.build.block == block ? origin.build.tile : origin;
        Entry entry = new Entry(player.name, block, System.currentTimeMillis());

        int offset = -(block.size - 1) / 2;
        for (int dx = 0; dx < block.size; dx++) {
            for (int dy = 0; dy < block.size; dy++) {
                Tile covered = Vars.world.tile(center.x + dx + offset, center.y + dy + offset);
                if (covered == null) continue;
                int key = Point2.pack(covered.x, covered.y);
                Deque<Entry> entries = history.get(key);
                if (entries == null) {
                    entries = new ArrayDeque<>(MAX_PER_TILE);
                    history.put(key, entries);
                }
                entries.addFirst(entry);
                if (entries.size() > MAX_PER_TILE) {
                    entries.removeLast();
                }
            }
        }
    }

    public static synchronized String format(int x, int y, Locale locale) {
        StringBuilder sb = new StringBuilder();
        sb.append("Tile history for(").append(x).append(',').append(y).append("):");

        Deque<Entry> entries = history.get(Point2.pack(x, y));
        if (entries == null || entries.isEmpty()) {
            sb.append("\n[gray]No constructions recorded.[]");
            return sb.toString();
        }

        long now = System.currentTimeMillis();
        for (Entry entry : entries) {
            long seconds = Math.max(0L, (now - entry.timestampMs) / 1000L);
            String blockName = Bundle.contentName(entry.block, locale);
            sb.append('\n')
                    .append(entry.playerName)
                    .append("[] built ")
                    .append(blockName)
                    .append(" ")
                    .append(seconds)
                    .append("s ago");
        }
        return sb.toString();
    }

    private record Entry(String playerName, Block block, long timestampMs) {
    }
}
