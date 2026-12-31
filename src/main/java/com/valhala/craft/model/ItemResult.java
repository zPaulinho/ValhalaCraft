package com.valhala.craft.model;

import com.valhala.craft.integration.CustomEnchantments;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.potion.PotionType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resultado de un craft personalizado: material, cantidad, nombre, lore,
 * encantamientos, poción, efectos, color y brillo.
 *
 * <p>Esta clase se ha extraído de {@link CraftRecipe} para reducir el acoplo
 * y facilitar el mantenimiento.</p>
 */
public class ItemResult {

    public String material = "STONE";
    public int amount = 1;
    public String name;
    public List<String> lore = new ArrayList<>();
    public Map<String, Integer> enchantments = new LinkedHashMap<>();
    public Map<String, Integer> customEnchantments = new LinkedHashMap<>();
    public String potionType;
    public List<String> effects = new ArrayList<>();
    public String color;
    public boolean glow;

    public ItemResult copy() {
        ItemResult copy = new ItemResult();
        copy.material = material;
        copy.amount = amount;
        copy.name = name;
        copy.lore = new ArrayList<>(lore);
        copy.enchantments = new LinkedHashMap<>(enchantments);
        copy.customEnchantments = new LinkedHashMap<>(customEnchantments);
        copy.potionType = potionType;
        copy.effects = new ArrayList<>(effects);
        copy.color = color;
        copy.glow = glow;
        return copy;
    }

    public ItemStack toItemStack() {
        ItemStack item = CraftRecipe.buildItem(this.material, amount);
        if (item == null) {
            item = new ItemStack(Material.STONE, Math.max(1, amount));
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        CraftRecipe.applyMeta(meta, name, lore, enchantments, customEnchantments,
                potionType, new ArrayList<>(effects), color, glow);
        item.setItemMeta(meta);
        if (!customEnchantments.isEmpty()) {
            CustomEnchantments.applyAll(item, customEnchantments);
        }
        return item;
    }

    public Map<String, Object> toMap() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("material", material);
        data.put("amount", amount);
        data.put("name", name);
        if (!lore.isEmpty()) {
            data.put("lore", lore);
        }
        if (!enchantments.isEmpty()) {
            data.put("enchantments", enchantments);
        }
        if (!customEnchantments.isEmpty()) {
            data.put("custom-enchantments", customEnchantments);
        }
        if (potionType != null && !potionType.isBlank()) {
            data.put("potion", potionType);
        }
        if (!effects.isEmpty()) {
            data.put("effects", effects);
        }
        if (color != null && !color.isBlank()) {
            data.put("color", color);
        }
        if (glow) {
            data.put("glow", true);
        }
        return data;
    }

    public static ItemResult fromMap(Map<String, Object> data) {
        ItemResult result = new ItemResult();
        result.material = String.valueOf(data.getOrDefault("material", "STONE"));
        result.amount = Math.max(1, Math.min(64, CraftRecipe.asInt(data.get("amount"), 1)));
        result.name = data.get("name") == null ? null : String.valueOf(data.get("name"));
        result.lore = CraftRecipe.stringList(data.get("lore"));
        result.enchantments = CraftRecipe.parseEnchantments(data.get("enchantments"));
        result.customEnchantments = CraftRecipe.parseEnchantments(data.get("custom-enchantments"));
        result.potionType = data.get("potion") == null ? null : String.valueOf(data.get("potion"));
        result.effects = CraftRecipe.parseEffectList(data.get("effects"));
        result.color = data.get("color") == null ? null : String.valueOf(data.get("color"));
        result.glow = CraftRecipe.asBoolean(data.get("glow"), false);
        return result;
    }

    public String validate() {
        if (material == null || material.isBlank()) {
            return "Falta el material del resultado.";
        }
        if (!CraftRecipe.isKnownMaterial(material)) {
            return "El material del resultado no es válido: " + material;
        }
        if (amount < 1 || amount > 64) {
            return "La cantidad del resultado debe estar entre 1 y 64.";
        }
        for (String enchantId : customEnchantments.keySet()) {
            if (!CustomEnchantments.exists(enchantId)) {
                return "Encantamiento personalizado desconocido: " + enchantId;
            }
        }
        for (String effect : effects) {
            if (CraftRecipe.parseEffect(effect) == null) {
                return "Efecto de poción inválido: " + effect;
            }
        }
        return null;
    }

    public boolean isValid() {
        return validate() == null;
    }
}
