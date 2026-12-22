package com.quickstack.terminal;

import com.quickstack.model.TerminalSession;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public final class TerminalHolder implements InventoryHolder {

    private final UUID playerId;
    private final TerminalSession session;
    private final ItemStack[] slotTemplates = new ItemStack[45];
    private final int[] slotCounts = new int[45];
    private Inventory inventory;
    private int totalPages = 1;

    public TerminalHolder(UUID playerId, TerminalSession session) {
        this.playerId = playerId;
        this.session = session;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public TerminalSession getSession() {
        return session;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = Math.max(1, totalPages);
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    public void clearSlotMappings() {
        for (int i = 0; i < slotTemplates.length; i++) {
            slotTemplates[i] = null;
            slotCounts[i] = 0;
        }
    }

    public void setSlotEntry(int slot, ItemStack cleanTemplate, int totalCount) {
        if (slot < 0 || slot >= slotTemplates.length) {
            return;
        }
        slotTemplates[slot] = cleanTemplate;
        slotCounts[slot] = totalCount;
    }

    public ItemStack getTemplateAt(int slot) {
        if (slot < 0 || slot >= slotTemplates.length) {
            return null;
        }
        return slotTemplates[slot];
    }

    public int getCountAt(int slot) {
        if (slot < 0 || slot >= slotCounts.length) {
            return 0;
        }
        return slotCounts[slot];
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
