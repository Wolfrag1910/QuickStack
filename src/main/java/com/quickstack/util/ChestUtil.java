package com.quickstack.util;

import com.quickstack.model.BlockKey;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.inventory.DoubleChestInventory;
import org.bukkit.inventory.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class ChestUtil {

    private ChestUtil() {
    }

    public static boolean isSupportedContainer(Block block, Set<Material> allowedContainers) {
        if (block == null || !allowedContainers.contains(block.getType())) {
            return false;
        }
        return block.getState(false) instanceof Container;
    }

    public static Inventory getLiveInventory(Block block) {
        if (block == null) {
            return null;
        }
        BlockState state = block.getState(false);
        if (state instanceof Container container) {
            return container.getInventory();
        }
        return null;
    }

    public static BlockKey getCanonicalKey(Block block) {
        List<BlockKey> halves = getAllHalves(block);
        return halves.getFirst();
    }

    public static List<BlockKey> getAllHalves(Block block) {
        List<BlockKey> halves = new ArrayList<>(2);
        BlockKey self = BlockKey.fromBlock(block);
        BlockState state = block.getState(false);

        if (state instanceof Chest chest && chest.getInventory() instanceof DoubleChestInventory dci) {
            BlockKey left = extractChestBlockKey(dci.getLeftSide());
            BlockKey right = extractChestBlockKey(dci.getRightSide());
            if (left != null) {
                halves.add(left);
            }
            if (right != null && !right.equals(left)) {
                halves.add(right);
            }
        }

        if (halves.isEmpty()) {
            halves.add(self);
        }
        return halves;
    }

    public static BlockKey getOtherHalf(Block block) {
        BlockKey self = BlockKey.fromBlock(block);
        for (BlockKey half : getAllHalves(block)) {
            if (!half.equals(self)) {
                return half;
            }
        }
        return null;
    }

    private static BlockKey extractChestBlockKey(Inventory side) {
        if (side != null && side.getHolder() instanceof Chest sideChest) {
            return BlockKey.fromBlock(sideChest.getBlock());
        }
        return null;
    }
}
