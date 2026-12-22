package com.quickstack.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ItemSearchUtil {

    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    private ItemSearchUtil() {
    }

    public static String formatMaterial(Material material) {
        if (material == null) {
            return "Unknown";
        }
        return formatKey(material.name());
    }

    public static String formatKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String[] parts = raw.toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.toString();
    }

    public static String getDisplayName(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return "";
        }
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                Component name = meta.displayName();
                if (name != null) {
                    String plain = PLAIN.serialize(name).trim();
                    if (!plain.isEmpty()) {
                        return plain;
                    }
                }
            }
        }
        return formatMaterial(item.getType());
    }

    public static boolean matchesQuery(ItemStack item, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String haystack = buildSearchText(item);
        String[] tokens = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        for (String token : tokens) {
            if (!token.isEmpty() && !haystack.contains(token)) {
                return false;
            }
        }
        return true;
    }

    private static String buildSearchText(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(128);
        sb.append(item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' '));

        if (!item.hasItemMeta()) {
            return sb.toString();
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return sb.toString();
        }

        if (meta.hasDisplayName() && meta.displayName() != null) {
            sb.append(' ').append(PLAIN.serialize(meta.displayName()).toLowerCase(Locale.ROOT));
        }

        if (meta.hasLore()) {
            List<Component> lore = meta.lore();
            if (lore != null) {
                for (Component line : lore) {
                    if (line != null) {
                        sb.append(' ').append(PLAIN.serialize(line).toLowerCase(Locale.ROOT));
                    }
                }
            }
        }

        appendEnchants(sb, meta.getEnchants());
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            appendEnchants(sb, storageMeta.getStoredEnchants());
        }
        if (meta instanceof PotionMeta potionMeta) {
            PotionType baseType = potionMeta.getBasePotionType();
            if (baseType != null) {
                sb.append(' ').append(baseType.getKey().getKey().toLowerCase(Locale.ROOT).replace('_', ' '));
            }
        }

        return sb.toString();
    }

    private static void appendEnchants(StringBuilder sb, Map<Enchantment, Integer> enchants) {
        if (enchants == null || enchants.isEmpty()) {
            return;
        }
        for (Enchantment enchant : enchants.keySet()) {
            if (enchant != null) {
                sb.append(' ').append(enchant.getKey().getKey().toLowerCase(Locale.ROOT).replace('_', ' '));
            }
        }
    }
}
