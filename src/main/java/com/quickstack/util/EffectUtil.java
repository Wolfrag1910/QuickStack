package com.quickstack.util;

import com.quickstack.model.BlockKey;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

public final class EffectUtil {

    private EffectUtil() {
    }

    public static void spawnBurst(Location location, Particle particle, int count, boolean enabled) {
        if (!enabled || location == null || location.getWorld() == null) {
            return;
        }
        World world = location.getWorld();
        if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
            return;
        }
        world.spawnParticle(particle, location, count, 0.3, 0.3, 0.3, 0.02);
    }

    public static void spawnLine(Location from, Location to, Particle particle, int maxPoints, boolean enabled) {
        if (!enabled || from == null || to == null || from.getWorld() == null || !from.getWorld().equals(to.getWorld())) {
            return;
        }
        World world = from.getWorld();
        double dist = from.distance(to);
        if (dist < 0.2) {
            return;
        }
        int points = Math.max(2, Math.min(maxPoints, (int) Math.ceil(dist * 1.5)));
        Vector step = to.toVector().subtract(from.toVector()).multiply(1.0 / points);
        Location cursor = from.clone();

        for (int i = 0; i <= points; i++) {
            if (world.isChunkLoaded(cursor.getBlockX() >> 4, cursor.getBlockZ() >> 4)) {
                world.spawnParticle(particle, cursor, 1, 0.02, 0.02, 0.02, 0.0);
            }
            cursor.add(step);
        }
    }

    public static void spawnLinkBeam(BlockKey fromKey, BlockKey toKey, Particle particle, boolean enabled) {
        if (!enabled || !fromKey.isChunkLoaded() || !toKey.isChunkLoaded()) {
            return;
        }
        Location from = fromKey.toCenterLocation();
        Location to = toKey.toCenterLocation();
        spawnLine(from, to, particle, 20, true);
    }

    public static void playSound(Player player, Sound sound, float volume, float pitch, boolean enabled) {
        if (!enabled) {
            return;
        }
        player.playSound(player.getLocation(), sound, volume, pitch);
    }
}
