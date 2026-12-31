package com.valhala.craft.util;

import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Base64;

/**
 * Codifica y decodifica ítems completos en Base64 para poder guardar en YAML
 * cualquier ítem personalizado (de CraftEngine, ItemsAdder, Nexo...), con su
 * nombre, lore, encantamientos y datos persistentes.
 */
public final class ItemCodec {

    public static final String PREFIX = "base64:";

    private ItemCodec() {
    }

    public static String encode(ItemStack item) {
        return PREFIX + Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public static boolean isEncoded(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    public static ItemStack decode(String value) {
        if (!isEncoded(value)) {
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(value.substring(PREFIX.length()).trim());
            return ItemStack.deserializeBytes(bytes);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** ¿El ítem tiene datos que no se pueden representar solo con el material? */
    public static boolean hasCustomData(ItemStack item) {
        if (item == null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        if (meta.hasCustomModelData()) {
            return true;
        }
        return !meta.getPersistentDataContainer().isEmpty();
    }
}
