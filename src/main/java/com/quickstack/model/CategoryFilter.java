package com.quickstack.model;

import org.bukkit.Material;

public enum CategoryFilter {
    ALL("All Items", Material.ENDER_CHEST),
    STACKABLE("Stackable Only", Material.COBBLESTONE),
    UNSTACKABLE("Unstackables Only", Material.IRON_PICKAXE);

    private final String label;
    private final Material icon;

    CategoryFilter(String label, Material icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() {
        return label;
    }

    public Material getIcon() {
        return icon;
    }

    public CategoryFilter next() {
        CategoryFilter[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
