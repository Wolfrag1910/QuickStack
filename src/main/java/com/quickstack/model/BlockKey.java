package com.quickstack.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

public record BlockKey(String world, int x, int y, int z) {

    public static BlockKey fromBlock(Block block) {
        return new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public static BlockKey fromLocation(Location location) {
        if (location.getWorld() == null) {
            throw new IllegalArgumentException("Location world cannot be null");
        }
        return new BlockKey(location.getWorld().getName(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    public String serialize() {
        return world + ":" + x + ":" + y + ":" + z;
    }

    public static BlockKey deserialize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        int last = raw.lastIndexOf(':');
        if (last <= 0) return null;
        int secondLast = raw.lastIndexOf(':', last - 1);
        if (secondLast <= 0) return null;
        int thirdLast = raw.lastIndexOf(':', secondLast - 1);
        if (thirdLast <= 0) return null;

        try {
            String worldName = raw.substring(0, thirdLast);
            int x = Integer.parseInt(raw.substring(thirdLast + 1, secondLast));
            int y = Integer.parseInt(raw.substring(secondLast + 1, last));
            int z = Integer.parseInt(raw.substring(last + 1));
            return new BlockKey(worldName, x, y, z);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public boolean isChunkLoaded() {
        World w = Bukkit.getWorld(world);
        return w != null && w.isChunkLoaded(x >> 4, z >> 4);
    }

    public Block toBlock() {
        World w = Bukkit.getWorld(world);
        return (w == null) ? null : w.getBlockAt(x, y, z);
    }

    public Location toCenterLocation() {
        World w = Bukkit.getWorld(world);
        return (w == null) ? null : new Location(w, x + 0.5, y + 0.5, z + 0.5);
    }

    public String formatCoords() {
        return world + " (" + x + ", " + y + ", " + z + ")";
    }
}
