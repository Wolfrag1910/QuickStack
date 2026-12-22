package com.quickstack.util;

import com.quickstack.model.BlockKey;

public final class RangeUtil {

    private RangeUtil() {
    }

    public static double distance(BlockKey a, BlockKey b, String mode) {
        if (!a.world().equals(b.world())) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = Math.abs(a.x() - b.x());
        double dy = Math.abs(a.y() - b.y());
        double dz = Math.abs(a.z() - b.z());

        if ("CUBE".equalsIgnoreCase(mode)) {
            return Math.max(dx, Math.max(dy, dz));
        }
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public static boolean isInRange(BlockKey station, BlockKey target, int range, String mode) {
        return distance(station, target, mode) <= range + 1e-6;
    }
}
