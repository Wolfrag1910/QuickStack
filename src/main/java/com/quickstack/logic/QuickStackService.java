package com.quickstack.logic;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.BlockKey;
import com.quickstack.model.StationData;
import com.quickstack.util.ChestUtil;
import com.quickstack.util.EffectUtil;
import com.quickstack.util.Messages;
import com.quickstack.util.RangeUtil;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class QuickStackService {

    private record ChestTarget(BlockKey canonicalKey, Inventory inventory, List<ItemStack> templateItems) {
        boolean accepts(ItemStack candidate) {
            for (ItemStack template : templateItems) {
                if (template.isSimilar(candidate)) {
                    return true;
                }
            }
            return false;
        }
    }

    private final QuickStackPlugin plugin;

    public QuickStackService(QuickStackPlugin plugin) {
        this.plugin = plugin;
    }

    public int quickStack(Player player, StationData station) {
        int effectiveRange = station.getEffectiveRange(plugin.getDefaultRange(), plugin.getMaxRange());
        String mode = plugin.getDistanceMode();

        if (station.getLinkedChestCount() == 0) {
            Messages.sendActionBar(player, "<yellow>No chests linked yet. Use a Quick Stack Linker!</yellow>");
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.9f, plugin.isSoundsEnabled());
            return 0;
        }

        List<ChestTarget> targets = new ArrayList<>();
        Set<BlockKey> seenCanonical = new LinkedHashSet<>();
        List<BlockKey> staleLinks = new ArrayList<>();
        int skippedUnloaded = 0;
        int skippedOutOfRange = 0;

        for (BlockKey chestKey : station.getLinkedChests()) {
            if (!chestKey.isChunkLoaded()) {
                skippedUnloaded++;
                continue;
            }
            Block block = chestKey.toBlock();
            if (!ChestUtil.isSupportedContainer(block, plugin.getAllowedContainers())) {
                staleLinks.add(chestKey);
                continue;
            }
            BlockKey canonical = ChestUtil.getCanonicalKey(block);
            if (!seenCanonical.add(canonical)) {
                continue;
            }
            if (!RangeUtil.isInRange(station.getLocation(), canonical, effectiveRange, mode)
                    && !RangeUtil.isInRange(station.getLocation(), chestKey, effectiveRange, mode)) {
                skippedOutOfRange++;
                continue;
            }
            Inventory inv = ChestUtil.getLiveInventory(block);
            if (inv == null) {
                staleLinks.add(chestKey);
                continue;
            }

            List<ItemStack> templates = snapshotUniqueItems(inv);
            if (!templates.isEmpty()) {
                targets.add(new ChestTarget(canonical, inv, templates));
            }
        }

        if (!staleLinks.isEmpty()) {
            for (BlockKey stale : staleLinks) {
                station.unlinkChest(stale);
            }
            plugin.getStationManager().save();
        }

        if (targets.isEmpty()) {
            String note = buildSkippedSuffix(skippedUnloaded, skippedOutOfRange, staleLinks.size());
            Messages.sendActionBar(player, "<gray>No matching items to deposit.</gray>" + note);
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 1.0f, plugin.isSoundsEnabled());
            return 0;
        }

        PlayerInventory playerInv = player.getInventory();
        int startSlot = plugin.isIncludeHotbar() ? 0 : 9;
        boolean fillEmpty = plugin.isFillEmptySlots();
        boolean allowUnstackables = plugin.isAllowUnstackables();

        int totalItemsMoved = 0;
        int slotsTouched = 0;
        Set<BlockKey> chestsTouched = new LinkedHashSet<>();

        for (int slot = startSlot; slot <= 35; slot++) {
            ItemStack item = playerInv.getItem(slot);
            if (item == null || item.getType().isAir()) {
                continue;
            }
            if (plugin.getItemFactory().isWandItem(item)
                    || plugin.getItemFactory().isStationItem(item)
                    || plugin.getItemFactory().isTerminalItem(item)) {
                continue;
            }
            if (!allowUnstackables && item.getMaxStackSize() == 1) {
                continue;
            }

            List<ChestTarget> matchingTargets = new ArrayList<>();
            for (ChestTarget target : targets) {
                if (target.accepts(item)) {
                    matchingTargets.add(target);
                }
            }
            if (matchingTargets.isEmpty()) {
                continue;
            }

            int remaining = item.getAmount();
            int movedForSlot = 0;

            // Pass 1: Top up existing partial stacks of the same item type
            for (ChestTarget target : matchingTargets) {
                if (remaining <= 0) break;
                Inventory chestInv = target.inventory();
                for (int c = 0; c < chestInv.getSize() && remaining > 0; c++) {
                    ItemStack existing = chestInv.getItem(c);
                    if (existing == null || existing.getType().isAir() || !existing.isSimilar(item)) {
                        continue;
                    }
                    int space = existing.getMaxStackSize() - existing.getAmount();
                    if (space <= 0) {
                        continue;
                    }
                    int move = Math.min(remaining, space);
                    existing.setAmount(existing.getAmount() + move);
                    chestInv.setItem(c, existing);
                    remaining -= move;
                    movedForSlot += move;
                    chestsTouched.add(target.canonicalKey());
                }
            }

            // Pass 2: Place remainder into empty slots of matching chests
            if (remaining > 0 && fillEmpty) {
                for (ChestTarget target : matchingTargets) {
                    if (remaining <= 0) break;
                    Inventory chestInv = target.inventory();
                    for (int c = 0; c < chestInv.getSize() && remaining > 0; c++) {
                        ItemStack existing = chestInv.getItem(c);
                        if (existing != null && !existing.getType().isAir()) {
                            continue;
                        }
                        int move = Math.min(remaining, item.getMaxStackSize());
                        ItemStack deposit = item.clone();
                        deposit.setAmount(move);
                        chestInv.setItem(c, deposit);
                        remaining -= move;
                        movedForSlot += move;
                        chestsTouched.add(target.canonicalKey());
                    }
                }
            }

            if (movedForSlot > 0) {
                if (remaining <= 0) {
                    playerInv.setItem(slot, null);
                } else {
                    item.setAmount(remaining);
                    playerInv.setItem(slot, item);
                }
                totalItemsMoved += movedForSlot;
                slotsTouched++;
            }
        }

        String suffix = buildSkippedSuffix(skippedUnloaded, skippedOutOfRange, staleLinks.size());
        if (totalItemsMoved > 0) {
            Messages.sendActionBar(player,
                    "<green>Deposited <white>" + totalItemsMoved + "</white> item" + (totalItemsMoved == 1 ? "" : "s")
                            + " (" + slotsTouched + " slot" + (slotsTouched == 1 ? "" : "s") + ") into <white>"
                            + chestsTouched.size() + "</white> chest" + (chestsTouched.size() == 1 ? "" : "s") + ".</green>" + suffix);
            EffectUtil.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.25f, plugin.isSoundsEnabled());
            EffectUtil.playSound(player, Sound.BLOCK_CHEST_CLOSE, 0.5f, 1.15f, plugin.isSoundsEnabled());
            EffectUtil.spawnBurst(station.getLocation().toCenterLocation(), Particle.HAPPY_VILLAGER, 10, plugin.isParticlesEnabled());
            for (BlockKey chestKey : chestsTouched) {
                EffectUtil.spawnLinkBeam(station.getLocation(), chestKey, Particle.END_ROD, plugin.isParticlesEnabled());
            }
            if (plugin.getTerminalService() != null) {
                plugin.getTerminalService().refreshViewersForStation(station.getId(), null);
            }
        } else {
            Messages.sendActionBar(player, "<gray>No matching items (or chests are full).</gray>" + suffix);
            EffectUtil.playSound(player, Sound.BLOCK_NOTE_BLOCK_BASS, 0.5f, 1.0f, plugin.isSoundsEnabled());
        }
        return totalItemsMoved;
    }

    private List<ItemStack> snapshotUniqueItems(Inventory inv) {
        List<ItemStack> unique = new ArrayList<>();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            boolean found = false;
            for (ItemStack existing : unique) {
                if (existing.isSimilar(stack)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                ItemStack template = stack.clone();
                template.setAmount(1);
                unique.add(template);
            }
        }
        return unique;
    }

    private String buildSkippedSuffix(int unloaded, int outOfRange, int stale) {
        List<String> parts = new ArrayList<>();
        if (unloaded > 0) parts.add(unloaded + " unloaded");
        if (outOfRange > 0) parts.add(outOfRange + " out of range");
        if (stale > 0) parts.add(stale + " missing removed");
        return parts.isEmpty() ? "" : " <dark_gray>(" + String.join(", ", parts) + ")</dark_gray>";
    }
}
