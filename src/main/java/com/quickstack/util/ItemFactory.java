package com.quickstack.util;

import com.quickstack.QuickStackPlugin;
import com.quickstack.model.StationData;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

public final class ItemFactory {

    private final NamespacedKey stationItemKey;
    private final NamespacedKey terminalItemKey;
    private final NamespacedKey wandItemKey;
    private final NamespacedKey selectedStationKey;

    public ItemFactory(QuickStackPlugin plugin) {
        this.stationItemKey = new NamespacedKey(plugin, "station_item");
        this.terminalItemKey = new NamespacedKey(plugin, "terminal_item");
        this.wandItemKey = new NamespacedKey(plugin, "wand_item");
        this.selectedStationKey = new NamespacedKey(plugin, "selected_station");
    }

    public ItemStack createStationItem() {
        ItemStack item = new ItemStack(Material.LODESTONE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Quick Stack Station", NamedTextColor.GOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Place down to create a Quick Stack Station.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Right-click to deposit matching items", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("into linked Magic Chests in range.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Sneak + Right-click to inspect links.", NamedTextColor.DARK_AQUA)
                        .decoration(TextDecoration.ITALIC, false)
        ));
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        meta.getPersistentDataContainer().set(stationItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createTerminalItem() {
        ItemStack item = new ItemStack(Material.LECTERN);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Storage Terminal", NamedTextColor.LIGHT_PURPLE)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Place down to create a Storage Terminal.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Link it to a Quick Stack Station with a Linker", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("to browse, search, withdraw & deposit items.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Sneak + Right-click to inspect link.", NamedTextColor.DARK_AQUA)
                        .decoration(TextDecoration.ITALIC, false)
        ));
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        meta.getPersistentDataContainer().set(terminalItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createWandItem() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Quick Stack Linker", NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(buildWandLore("None"));
        meta.setEnchantmentGlintOverride(Boolean.TRUE);
        meta.getPersistentDataContainer().set(wandItemKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isStationItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(stationItemKey, PersistentDataType.BYTE);
    }

    public boolean isTerminalItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(terminalItemKey, PersistentDataType.BYTE);
    }

    public boolean isWandItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(wandItemKey, PersistentDataType.BYTE);
    }

    public UUID getSelectedStationId(ItemStack wand) {
        if (!isWandItem(wand)) {
            return null;
        }
        String raw = wand.getItemMeta().getPersistentDataContainer().get(selectedStationKey, PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public void setSelectedStation(ItemStack wand, StationData station) {
        if (!isWandItem(wand)) {
            return;
        }
        ItemMeta meta = wand.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        if (station == null) {
            pdc.remove(selectedStationKey);
            meta.lore(buildWandLore("None"));
        } else {
            pdc.set(selectedStationKey, PersistentDataType.STRING, station.getId().toString());
            meta.lore(buildWandLore(station.getLocation().formatCoords()));
        }
        wand.setItemMeta(meta);
    }

    private List<Component> buildWandLore(String selectedText) {
        return List.of(
                Component.text("Right-click a Station to select it.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Right-click a Chest/Barrel to link/unlink.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Right-click a Terminal to link/unlink.", NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false),
                Component.text("Selected: ", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, false)
                        .append(Component.text(selectedText, NamedTextColor.YELLOW)
                                .decoration(TextDecoration.ITALIC, false))
        );
    }
}
