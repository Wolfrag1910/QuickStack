package com.quickstack.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public final class StationData {

    private final UUID id;
    private final BlockKey location;
    private final UUID owner;
    private Integer customRange;
    private final Set<BlockKey> linkedChests = new LinkedHashSet<>();
    private final Set<BlockKey> linkedTerminals = new LinkedHashSet<>();

    public StationData(UUID id, BlockKey location, UUID owner, Integer customRange) {
        this.id = id;
        this.location = location;
        this.owner = owner;
        this.customRange = customRange;
    }

    public UUID getId() {
        return id;
    }

    public BlockKey getLocation() {
        return location;
    }

    public UUID getOwner() {
        return owner;
    }

    public Integer getCustomRange() {
        return customRange;
    }

    public void setCustomRange(Integer customRange) {
        this.customRange = customRange;
    }

    public int getEffectiveRange(int defaultRange, int maxRange) {
        int raw = (customRange != null) ? customRange : defaultRange;
        return Math.max(1, Math.min(raw, maxRange));
    }

    public Set<BlockKey> getLinkedChests() {
        return Collections.unmodifiableSet(linkedChests);
    }

    public int getLinkedChestCount() {
        return linkedChests.size();
    }

    public boolean hasChest(BlockKey key) {
        return linkedChests.contains(key);
    }

    public boolean linkChest(BlockKey key) {
        return linkedChests.add(key);
    }

    public boolean unlinkChest(BlockKey key) {
        return linkedChests.remove(key);
    }

    public Set<BlockKey> getLinkedTerminals() {
        return Collections.unmodifiableSet(linkedTerminals);
    }

    public int getLinkedTerminalCount() {
        return linkedTerminals.size();
    }

    public boolean hasTerminal(BlockKey key) {
        return linkedTerminals.contains(key);
    }

    public boolean linkTerminal(BlockKey key) {
        return linkedTerminals.add(key);
    }

    public boolean unlinkTerminal(BlockKey key) {
        return linkedTerminals.remove(key);
    }
}
