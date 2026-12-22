package com.quickstack.model;

import java.util.Locale;

public enum SortMode {
    COUNT_DESC("Count (High → Low)"),
    COUNT_ASC("Count (Low → High)"),
    NAME_ASC("Name (A → Z)"),
    TYPE("Material Type");

    private final String label;

    SortMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public SortMode next() {
        SortMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    public static SortMode fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return COUNT_DESC;
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return COUNT_DESC;
        }
    }
}
