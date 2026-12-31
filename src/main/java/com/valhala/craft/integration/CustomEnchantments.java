package com.valhala.craft.integration;

import com.valhala.craft.ValhalaCraftPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registro y utilidades de los encantamientos personalizados de ValhalaCraft.
 *
 * <p>Soporta 35 encantamientos únicos divididos en 4 tipos de efecto:
 * <ul>
 *   <li>ARMA: vampiro, fuego, rayo, veneno, escarcha, aguijón, cazador, sagrado,
 *       oscuridad, veneno_oscuro, afilado, rompe_armadura, retorno, llama_eterna</li>
 *   <li>ARMADURA: coraza, guardián, ancla, phoenix, profundidad</td></tr>
 *   <li>HERRAMIENTA: fortuna_minera, profundidad, aguijón, excavador_3x3,
 *       excavador_5x5, pala_arena, hacha_talador</td></tr>
 *   <li>UTILIDAD: veloz, protector, lumínico, tranquilo</li>
 *   </ul>
 *
 * <p>El nivel de cada encantamiento se guarda en el PersistentDataContainer del ítem
 * con la clave {@code ce_<id>} y se muestra como una línea de lore con el símbolo ✦.</p>
 */
public final class CustomEnchantments {

    private static final String LORE_MARKER = "✦ ";
    private static final Map<String, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static ValhalaCraftPlugin plugin;
    private static NamespacedKey levelKey;

    private CustomEnchantments() {
    }

    /** Tipo de efecto del encantamiento. */
    public enum EffectType {
        WEAPON, ARMOR, TOOL, UTILITY
    }

    /** Definición de un encantamiento personalizado. */
    public static final class Definition {
        private final String id;
        private String name;
        private String description;
        private int maxLevel;
        private EffectType effectType = EffectType.UTILITY;
        private double baseChance = 0.25;
        private int baseDuration = 100;
        private int baseAmplifier = 0;
        private double damageBonus = 0;
        private double armorIgnore = 0;
        private double healAmount = 0;

        Definition(String id) {
            this.id = id;
        }

        public String getId() { return id; }
        public String getName() { return name; }
        public String getDescription() { return description; }
        public int getMaxLevel() { return maxLevel; }
        public EffectType getEffectType() { return effectType; }
        public double getBaseChance() { return baseChance; }
        public int getBaseDuration() { return baseDuration; }
        public int getBaseAmplifier() { return baseAmplifier; }
        public double getDamageBonus() { return damageBonus; }
        public double getArmorIgnore() { return armorIgnore; }
        public double getHealAmount() { return healAmount; }
    }

    public static void load(ValhalaCraftPlugin owner) {
        plugin = owner;
        if (levelKey == null) {
            levelKey = new NamespacedKey(owner, "custom_enchant");
        }
        DEFINITIONS.clear();
        File file = new File(owner.getDataFolder(), "enchants.yml");
        if (!file.exists()) {
            owner.saveResource("enchants.yml", false);
        }
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("enchantments");
        if (root == null) {
            return;
        }
        for (String rawId : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(rawId);
            if (section == null) {
                continue;
            }
            String id = normalizeId(rawId);
            Definition definition = new Definition(id);
            definition.name = section.getString("name", rawId);
            definition.description = section.getString("description", "");
            definition.maxLevel = Math.max(1, Math.min(20, section.getInt("max-level", 3)));
            definition.effectType = EffectType.valueOf(
                    section.getString("type", "UTILITY").toUpperCase(Locale.ROOT));
            definition.baseChance = Math.max(0, Math.min(1,
                    section.getDouble("chance", 0.25)));
            definition.baseDuration = Math.max(1, section.getInt("duration", 100));
            definition.baseAmplifier = Math.max(0, section.getInt("amplifier", 0));
            definition.damageBonus = Math.max(0, section.getDouble("damage-bonus", 0));
            definition.armorIgnore = Math.max(0, Math.min(1,
                    section.getDouble("armor-ignore", 0)));
            definition.healAmount = Math.max(0, section.getDouble("heal-amount", 0));
            DEFINITIONS.put(id, definition);
        }

        // Cargar efectos desde effects.yml
        loadEffectConfig(owner);
    }

    /** Carga la configuración de efectos desde effects.yml. */
    private static void loadEffectConfig(ValhalaCraftPlugin owner) {
        File file = new File(owner.getDataFolder(), "effects.yml");
        if (!file.exists()) {
            owner.saveResource("effects.yml", false);
        }
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("enchantment-effects");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            Definition definition = DEFINITIONS.get(id);
            if (definition == null) {
                continue;
            }
            if (section.getBoolean("enabled", true) == false) {
                definition.baseChance = 0;
                continue;
            }
            definition.baseChance = Math.max(0, Math.min(1,
                    section.getDouble("chance", definition.baseChance)));
            definition.baseDuration = Math.max(1, section.getInt("duration",
                    definition.baseDuration));
            definition.baseAmplifier = Math.max(0, section.getInt("amplifier",
                    definition.baseAmplifier));
            definition.damageBonus = Math.max(0, section.getDouble("damage-bonus",
                    definition.damageBonus));
            definition.armorIgnore = Math.max(0, Math.min(1,
                    section.getDouble("armor-ignore", definition.armorIgnore)));
            definition.healAmount = Math.max(0, section.getDouble("heal-amount",
                    definition.healAmount));
        }
    }

    public static void reload(ValhalaCraftPlugin owner) {
        load(owner);
    }

    public static Map<String, Definition> getDefinitions() {
        return Collections.unmodifiableMap(DEFINITIONS);
    }

    public static Definition get(String rawId) {
        if (rawId == null) {
            return null;
        }
        return DEFINITIONS.get(normalizeId(rawId));
    }

    public static boolean exists(String id) {
        return get(id) != null;
    }

    public static String normalizeId(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim().toLowerCase(Locale.ROOT)
                .replace(' ', '_').replace('-', '_');
        // Alias comunes
        return switch (value) {
            case "lifesteal", "vampirismo", "vampire" -> "vampiro";
            case "flame", "ignicion", "fuego_extra" -> "fuego";
            case "thunder", "lightning", "relampago", "trueno" -> "rayo";
            case "poison" -> "veneno";
            case "armor", "escudo", "resistencia", "coraza_extra" -> "coraza";
            case "fortune", "fortuna", "fortuna_minera_extra" -> "fortuna_minera";
            case "frost", "ice", "hielo", "escarcha_extra" -> "escarcha";
            case "stinger", "picadura" -> "aguijon";
            case "hunter", "cazador_extra" -> "cazador";
            case "holy", "sagrado_extra" -> "sagrado";
            case "darkness", "oscuridad_extra" -> "oscuridad";
            case "dark_poison" -> "veneno_oscuro";
            case "sharp", "afilado_extra" -> "afilado";
            case "armor_pierce", "perforar_armadura" -> "rompe_armadura";
            case "retaliation", "devolver_daño" -> "retorno";
            case "eternal_flame", "fuego_eterno" -> "llama_eterna";
            case "guardian", "protector_extra" -> "guardian";
            case "anchor", "ancla_extra" -> "ancla";
            case "phoenix", "ave_fenix" -> "phoenix";
            case "depth", "agua_profunda" -> "profundidad";
            case "speed", "veloz_extra" -> "veloz";
            case "protector_ally" -> "protector";
            case "glow", "luminescente" -> "luminico";
            case "calm", "tranquilo_extra" -> "tranquilo";
            case "xray", "ver_a_traves" -> "clarividencia";
            case "leech", "sangre_extra" -> "succion";
            case "volatile", "explosivo_extra" -> "volatil";
            case "dragon_blood" -> "sangre_de_dragon";
            case "showy", "llamaroso" -> "llamativo";
            case "static", "electrico" -> "estatico";
            default -> value;
        };
    }

    public static NamespacedKey keyFor(String id) {
        ValhalaCraftPlugin instance = plugin != null ? plugin : ValhalaCraftPlugin.getInstance();
        if (instance == null) {
            return null;
        }
        return new NamespacedKey(instance, "ce_" + id);
    }

    /** Aplica (o actualiza) un encantamiento personalizado a un ítem. */
    public static boolean apply(ItemStack item, String rawId, int level) {
        Definition definition = get(rawId);
        if (item == null || definition == null) {
            return false;
        }
        NamespacedKey key = keyFor(definition.id);
        if (key == null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        int clamped = Math.max(1, Math.min(definition.maxLevel, level));
        meta.getPersistentDataContainer().set(key, PersistentDataType.INTEGER, clamped);
        item.setItemMeta(meta);
        rebuildLore(item);
        return true;
    }

    public static void applyAll(ItemStack item, Map<String, Integer> enchantments) {
        if (item == null || enchantments == null || enchantments.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Integer> entry : enchantments.entrySet()) {
            apply(item, entry.getKey(), entry.getValue());
        }
    }

    public static int levelOf(ItemStack item, String rawId) {
        if (item == null) {
            return 0;
        }
        Definition definition = get(rawId);
        if (definition == null) {
            return 0;
        }
        NamespacedKey key = keyFor(definition.id);
        if (key == null) {
            return 0;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return 0;
        }
        Integer level = meta.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        return level == null ? 0 : Math.max(0, level);
    }

    public static Map<String, Integer> all(ItemStack item) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (item == null) {
            return result;
        }
        for (String id : DEFINITIONS.keySet()) {
            int level = levelOf(item, id);
            if (level > 0) {
                result.put(id, level);
            }
        }
        return result;
    }

    public static boolean hasAny(ItemStack item) {
        return !all(item).isEmpty();
    }

    public static void remove(ItemStack item, String rawId) {
        Definition definition = get(rawId);
        if (item == null || definition == null) {
            return;
        }
        NamespacedKey key = keyFor(definition.id);
        ItemMeta meta = item.getItemMeta();
        if (key == null || meta == null) {
            return;
        }
        meta.getPersistentDataContainer().remove(key);
        item.setItemMeta(meta);
        rebuildLore(item);
    }

    public static void rebuildLore(ItemStack item) {
        if (item == null) {
            return;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return;
        }
        List<Component> lore = meta.lore();
        List<Component> updated = new ArrayList<>();
        if (lore != null) {
            for (Component line : lore) {
                String plain = PlainTextComponentSerializer.plainText().serialize(line);
                if (!plain.startsWith(LORE_MARKER.trim() + " ")) {
                    updated.add(line);
                }
            }
        }
        Map<String, Integer> present = new LinkedHashMap<>();
        for (String id : DEFINITIONS.keySet()) {
            int level = levelOf(item, id);
            if (level > 0) {
                present.put(id, level);
            }
        }
        for (Map.Entry<String, Integer> entry : present.entrySet()) {
            Definition definition = DEFINITIONS.get(entry.getKey());
            if (definition == null) {
                continue;
            }
            Component line = Component.text()
                    .append(Component.text("✦ ").color(net.kyori.adventure.text.format.TextColor.color(155, 89, 182)))
                    .append(Component.text(definition.name))
                    .append(Component.text(" ")
                            .color(net.kyori.adventure.text.format.TextColor.color(100, 100, 100)))
                    .append(Component.text(roman(entry.getValue()))
                            .color(net.kyori.adventure.text.format.TextColor.color(200, 200, 200)))
                    .build();
            if (definition.description != null && !definition.description.isBlank()) {
                line = line.hoverEvent(HoverEvent.showText(Component.text(definition.description)));
            }
            updated.add(line);
        }
        meta.lore(updated.isEmpty() ? null : updated);
        item.setItemMeta(meta);
    }

    public static String roman(int number) {
        if (number <= 0) {
            return "0";
        }
        if (number >= 20) {
            return String.valueOf(number);
        }
        String[] numerals = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
                "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX"};
        return numerals[Math.min(number, 20)];
    }

    /** Crea un libro encantado con el encantamiento personalizado indicado. */
    public static ItemStack createEnchantedBook(String rawId, int level) {
        Definition definition = get(rawId);
        if (definition == null) {
            return null;
        }
        int clamped = Math.max(1, Math.min(definition.maxLevel, level));
        ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
        ItemMeta meta = book.getItemMeta();
        if (meta == null) {
            return null;
        }
        meta.displayName(MiniMessage.miniMessage().deserialize("<yellow>Libro de " + definition.name + "</yellow>"));
        List<Component> lore = new ArrayList<>();
        lore.add(MiniMessage.miniMessage().deserialize("<gray>" + definition.description + "</gray>"));
        lore.add(MiniMessage.miniMessage().deserialize("<gray>Nivel: <white>" + clamped + "</white>"));
        lore.add(MiniMessage.miniMessage().deserialize("<gray>Tipo: <white>" + definition.getEffectType() + "</white>"));
        lore.add(MiniMessage.miniMessage().deserialize("<gray>Aplica en yunque sobre un ítem compatible.</gray>"));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(keyFor(definition.id), PersistentDataType.INTEGER, clamped);
        book.setItemMeta(meta);
        return book;
    }
}
