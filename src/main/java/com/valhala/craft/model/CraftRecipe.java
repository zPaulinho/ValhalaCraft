package com.valhala.craft.model;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.CustomEnchantments;
import com.valhala.craft.integration.CustomItems;
import com.valhala.craft.model.ItemResult;
import com.valhala.craft.recipe.handler.CraftTypeHandlerRegistry;
import com.valhala.craft.util.ItemCodec;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public class CraftRecipe {

    private static final MiniMessage mini = MiniMessage.miniMessage();
    private static final Yaml yaml = new Yaml();
    private static final NamespacedKey TAG_KEY = NamespacedKey.fromString("valhalacraft:ingredient_tag");

    /** Tipos de receta admitidos. */
    public static final List<String> TYPES = List.of(
            "shaped", "shapeless", "furnace", "smoker", "blast_furnace", "campfire",
            "stonecutter", "smithing", "smithing_trim", "grindstone", "brewing");

    /**
     * Acepta texto en MiniMessage, hex legacy ({@code &#00FF30},
     * {@code &x&0&0&F&F&3&0}) o códigos clásicos ({@code &7}).
     */
    public static Component deserializeText(String text) {
        return Text.deserialize(text);
    }

    private String id;
    private String name;
    private String type;
    private String category = "General";
    private String mode = "check";
    private int dailyLimit = 0;
    private int stock = 0;
    private List<String> worlds = new ArrayList<>();
    private String sound;
    private String particle;
    private ItemResult result;
    private List<String> shape;
    private Map<Character, ItemStack> ingredients;
    private ItemStack input;
    private ItemStack smithingTemplate;
    private ItemStack smithingBase;
    private ItemStack smithingAddition;
    private ItemStack grindstoneUpper;
    private ItemStack grindstoneLower;
    private ItemStack brewingBase;
    private boolean brewingBaseExact;
    private ItemStack brewingIngredient;
    private float experience = 0.1f;
    private int cookTime = 200;
    private double cost = 0;
    private int cooldown = 0;
    private CraftRequirements requirements = new CraftRequirements();

    public CraftRecipe() {
        this.shape = new ArrayList<>();
        this.ingredients = new LinkedHashMap<>();
        this.result = new ItemResult();
    }

    // --- Getters y Setters ---

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = normalizeType(type);
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category == null || category.isBlank() ? "General" : category.trim();
    }

    /** {@code check} (solo comprobar) o {@code charge} (cobrar el coste al craftear). */
    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = normalizeMode(mode);
    }

    public boolean isChargeMode() {
        return "charge".equals(normalizeMode(mode));
    }

    /** Límite diario por jugador (0 = sin límite). */
    public int getDailyLimit() {
        return dailyLimit;
    }

    public void setDailyLimit(int dailyLimit) {
        this.dailyLimit = Math.max(0, dailyLimit);
    }

    /** Stock diario global del servidor (0 = sin límite). */
    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = Math.max(0, stock);
    }

    /** Mundos donde se permite usar el craft (vacío = todos). */
    public List<String> getWorlds() {
        return worlds;
    }

    public void setWorlds(List<String> worlds) {
        this.worlds = worlds == null ? new ArrayList<>() : new ArrayList<>(worlds);
    }

    public String getSound() {
        return sound;
    }

    public void setSound(String sound) {
        this.sound = sound == null || sound.isBlank() ? null : sound.trim();
    }

    public String getParticle() {
        return particle;
    }

    public void setParticle(String particle) {
        this.particle = particle == null || particle.isBlank() ? null : particle.trim();
    }

    public ItemResult getResult() {
        return result;
    }

    public void setResult(ItemResult result) {
        this.result = result;
    }

    public List<String> getShape() {
        return shape;
    }

    public void setShape(List<String> shape) {
        this.shape = shape;
    }

    public Map<Character, ItemStack> getIngredients() {
        return ingredients;
    }

    public void setIngredients(Map<Character, ItemStack> ingredients) {
        this.ingredients = ingredients;
    }

    public ItemStack getInput() {
        return input;
    }

    public void setInput(ItemStack input) {
        this.input = input;
    }

    public ItemStack getSmithingTemplate() {
        return smithingTemplate;
    }

    public void setSmithingTemplate(ItemStack smithingTemplate) {
        this.smithingTemplate = smithingTemplate;
    }

    public ItemStack getSmithingBase() {
        return smithingBase;
    }

    public void setSmithingBase(ItemStack smithingBase) {
        this.smithingBase = smithingBase;
    }

    public ItemStack getSmithingAddition() {
        return smithingAddition;
    }

    public void setSmithingAddition(ItemStack smithingAddition) {
        this.smithingAddition = smithingAddition;
    }

    public ItemStack getGrindstoneUpper() {
        return grindstoneUpper;
    }

    public void setGrindstoneUpper(ItemStack grindstoneUpper) {
        this.grindstoneUpper = grindstoneUpper;
    }

    public ItemStack getGrindstoneLower() {
        return grindstoneLower;
    }

    public void setGrindstoneLower(ItemStack grindstoneLower) {
        this.grindstoneLower = grindstoneLower;
    }

    public ItemStack getBrewingBase() {
        return brewingBase;
    }

    public void setBrewingBase(ItemStack brewingBase) {
        this.brewingBase = brewingBase;
    }

    public boolean isBrewingBaseExact() {
        return brewingBaseExact;
    }

    public void setBrewingBaseExact(boolean brewingBaseExact) {
        this.brewingBaseExact = brewingBaseExact;
    }

    public ItemStack getBrewingIngredient() {
        return brewingIngredient;
    }

    public void setBrewingIngredient(ItemStack brewingIngredient) {
        this.brewingIngredient = brewingIngredient;
    }

    public float getExperience() {
        return experience;
    }

    public void setExperience(float experience) {
        this.experience = experience;
    }

    public int getCookTime() {
        return cookTime;
    }

    public void setCookTime(int cookTime) {
        this.cookTime = cookTime;
    }

    public double getCost() {
        return cost;
    }

    public void setCost(double cost) {
        this.cost = Math.max(0, cost);
    }

    /** Cooldown por jugador en segundos (0 = sin cooldown). */
    public int getCooldown() {
        return cooldown;
    }

    public void setCooldown(int cooldown) {
        this.cooldown = Math.max(0, cooldown);
    }

    public CraftRequirements getRequirements() {
        return requirements;
    }

    public void setRequirements(CraftRequirements requirements) {
        this.requirements = requirements == null ? new CraftRequirements() : requirements;
    }

    // --- Cargar desde archivo YAML ---

    public static CraftRecipe load(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            Map<String, Object> data = yaml.load(fis);
            if (data == null) {
                return null;
            }

            CraftRecipe recipe = new CraftRecipe();
            recipe.id = file.getName().replace(".yml", "");
            recipe.name = String.valueOf(data.getOrDefault("name", recipe.id));
            recipe.type = normalizeType(String.valueOf(data.getOrDefault("type", "shaped")));
            recipe.category = String.valueOf(data.getOrDefault("category", "General"));
            recipe.mode = normalizeMode(String.valueOf(data.getOrDefault("mode", "check")));
            recipe.dailyLimit = Math.max(0, asInt(data.get("daily-limit"), 0));
            recipe.stock = Math.max(0, asInt(data.get("stock"), 0));
            recipe.worlds = stringList(data.get("worlds")).stream()
                    .map(w -> w.trim().toLowerCase(Locale.ROOT))
                    .filter(w -> !w.isEmpty())
                    .collect(Collectors.toCollection(ArrayList::new));
            if (data.get("sound") != null) {
                recipe.sound = String.valueOf(data.get("sound"));
            }
            if (data.get("particle") != null) {
                recipe.particle = String.valueOf(data.get("particle"));
            }

            // Resultado
            @SuppressWarnings("unchecked")
            Map<String, Object> resultData = (Map<String, Object>) data.get("result");
            if (resultData != null) {
                recipe.result = parseResult(resultData);
            }

            recipe.cost = asFloat(data.get("cost"), 0f);
            recipe.cooldown = asInt(data.get("cooldown"), 0);
            recipe.requirements = CraftRequirements.load(data.get("requirements"));

            // Ingredientes según el tipo de receta (delegado al handler)
            CraftTypeHandlerRegistry.get(recipe).loadIngredients(recipe, data);

            return recipe;
        }
    }

    private static ItemResult parseResult(Map<String, Object> data) {
        ItemResult result = new ItemResult();
        result.material = String.valueOf(data.getOrDefault("material", "STONE"));
        result.amount = Math.max(1, Math.min(64, asInt(data.get("amount"), 1)));
        result.name = data.get("name") == null ? null : String.valueOf(data.get("name"));
        result.lore = stringList(data.get("lore"));
        result.enchantments = parseEnchantments(data.get("enchantments"));
        result.customEnchantments = parseEnchantments(data.get("custom-enchantments"));
        result.potionType = data.get("potion") == null ? null : String.valueOf(data.get("potion"));
        result.effects = parseEffectList(data.get("effects"));
        result.color = data.get("color") == null ? null : String.valueOf(data.get("color"));
        result.glow = asBoolean(data.get("glow"), false);
        return result;
    }

    public static List<String> parseEffectList(Object raw) {
        List<String> effects = new ArrayList<>();
        if (raw == null) {
            return effects;
        }
        if (raw instanceof Iterable<?> iterable) {
            for (Object entry : iterable) {
                if (entry instanceof Map<?, ?> map) {
                    String type = str(map.get("type"));
                    if (type == null || type.isBlank()) {
                        continue;
                    }
                    int duration = asInt(map.get("duration"), 600);
                    int amplifier = asInt(map.get("amplifier"), 0);
                    boolean ambient = asBoolean(map.get("ambient"), false);
                    boolean particles = asBoolean(map.get("particles"), true);
                    boolean icon = asBoolean(map.get("icon"), true);
                    effects.add(type.toUpperCase(Locale.ROOT) + ":" + duration + ":" + amplifier
                            + ":" + ambient + ":" + particles + ":" + icon);
                } else if (entry != null) {
                    String spec = String.valueOf(entry).trim();
                    if (!spec.isEmpty()) {
                        effects.add(spec);
                    }
                }
            }
        } else if (raw instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String type = String.valueOf(entry.getKey());
                if (entry.getValue() instanceof Map<?, ?> config) {
                    int duration = asInt(config.get("duration"), 600);
                    int amplifier = asInt(config.get("amplifier"), 0);
                    boolean ambient = asBoolean(config.get("ambient"), false);
                    boolean particles = asBoolean(config.get("particles"), true);
                    boolean icon = asBoolean(config.get("icon"), true);
                    effects.add(type.toUpperCase(Locale.ROOT) + ":" + duration + ":" + amplifier
                            + ":" + ambient + ":" + particles + ":" + icon);
                } else {
                    effects.add(type + ":" + String.valueOf(entry.getValue()));
                }
            }
        } else {
            String spec = String.valueOf(raw).trim();
            if (!spec.isEmpty()) {
                effects.add(spec);
            }
        }
        return effects;
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * Construye un ItemStack a partir de una entrada de ingrediente.
     */
    public static ItemStack toItemStack(Object raw) {
        if (raw == null) {
            return null;
        }

        String materialName;
        int amount = 1;
        String name = null;
        List<?> lore = null;
        Object rawEnchants = null;
        Object rawCustomEnchants = null;
        String potionType = null;
        List<?> effects = null;
        String color = null;
        boolean glow = false;

        if (raw instanceof Map<?, ?> map) {
            Object materialObj = map.get("material");
            materialName = materialObj != null ? String.valueOf(materialObj) : "STONE";
            amount = asInt(map.get("amount"), 1);
            name = str(map.get("name"));
            Object loreObj = map.get("lore");
            if (loreObj instanceof List<?> list) {
                lore = list;
            }
            rawEnchants = map.get("enchantments");
            rawCustomEnchants = map.get("custom-enchantments");
            potionType = str(map.get("potion"));
            Object effectsObj = map.get("effects");
            if (effectsObj instanceof List<?> list) {
                effects = list;
            }
            color = str(map.get("color"));
            glow = asBoolean(map.get("glow"), false);
        } else {
            // Formato corto: 'I': IRON_INGOT  (también admite IRON_INGOT:2)
            String value = String.valueOf(raw).trim();
            int colon = value.lastIndexOf(':');
            if (colon > 0 && !value.startsWith("#")) {
                try {
                    amount = Integer.parseInt(value.substring(colon + 1).trim());
                    value = value.substring(0, colon).trim();
                } catch (NumberFormatException ignored) {
                    // sin cantidad explícita
                }
            }
            materialName = value;
        }

        ItemStack item = buildItem(materialName, amount);
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            applyMeta(meta, name, lore, rawEnchants, rawCustomEnchants, potionType, effects, color, glow);
            item.setItemMeta(meta);
        }
        if (rawCustomEnchants != null) {
            CustomEnchantments.applyAll(item, parseEnchantments(rawCustomEnchants));
        }
        return item;
    }

    public static void applyMeta(ItemMeta meta, String name, List<?> lore, Object rawEnchants,
                                  Object rawCustomEnchants, String potionType, List<?> effects,
                                  String color, boolean glow) {
        if (name != null && !name.isBlank()) {
            meta.displayName(deserializeText(name));
        }
        if (lore != null && !lore.isEmpty()) {
            List<Component> loreComponents = lore.stream()
                    .filter(Objects::nonNull)
                    .map(s -> deserializeText(String.valueOf(s)))
                    .collect(Collectors.toList());
            meta.lore(loreComponents);
        }
        for (Map.Entry<String, Integer> entry : parseEnchantments(rawEnchants).entrySet()) {
            Enchantment enchant = resolveEnchantment(entry.getKey());
            if (enchant != null) {
                meta.addEnchant(enchant, entry.getValue(), true);
            }
        }
        if (meta instanceof PotionMeta potionMeta) {
            if (potionType != null && !potionType.isBlank()) {
                potionMeta.setBasePotionType(parsePotionType(potionType));
            }
            if (effects != null) {
                for (Object effect : effects) {
                    PotionEffect parsed = parseEffect(effect);
                    if (parsed != null) {
                        potionMeta.addCustomEffect(parsed, true);
                    }
                }
            }
            if (color != null && !color.isBlank()) {
                Color parsedColor = parseColor(color);
                if (parsedColor != null) {
                    potionMeta.setColor(parsedColor);
                }
            }
        }
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
    }

    /** Aplica la poción base a un ítem (para el ingrediente base de brewing). */
    public static void applyBasePotion(ItemStack item, String potionType) {
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof PotionMeta potionMeta) {
            potionMeta.setBasePotionType(parsePotionType(potionType));
            item.setItemMeta(meta);
        }
    }

    public static record TryPotion(String name) {
        public static TryPotion parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            try {
                String normalized = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
                PotionType.valueOf(normalized);
                return new TryPotion(normalized);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }

    private static PotionType parsePotionType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return PotionType.valueOf(raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static Color parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        } else if (value.toLowerCase(Locale.ROOT).startsWith("0x")) {
            value = value.substring(2);
        }
        try {
            return Color.fromRGB(Integer.parseInt(value, 16));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static PotionEffect parseEffect(Object raw) {
        if (raw == null) {
            return null;
        }
        String spec;
        if (raw instanceof Map<?, ?> map) {
            String type = str(map.get("type"));
            if (type == null) {
                return null;
            }
            int duration = asInt(map.get("duration"), 600);
            int amplifier = asInt(map.get("amplifier"), 0);
            boolean ambient = asBoolean(map.get("ambient"), false);
            boolean particles = asBoolean(map.get("particles"), true);
            boolean icon = asBoolean(map.get("icon"), true);
            PotionEffectType effectType = resolveEffectType(type);
            if (effectType == null) {
                return null;
            }
            return new PotionEffect(effectType, Math.max(1, duration), Math.max(0, amplifier),
                    ambient, particles, icon);
        }
        spec = String.valueOf(raw).trim();
        if (spec.isEmpty()) {
            return null;
        }
        // Acepta "SPEED:600:1", "POTION_SPEED:600", "speed 600 1"
        String[] parts = spec.split("[:;,\\s]+");
        PotionEffectType type = resolveEffectType(parts[0]);
        if (type == null) {
            return null;
        }
        int duration = parts.length > 1 ? asInt(parts[1], 600) : 600;
        int amplifier = parts.length > 2 ? asInt(parts[2], 0) : 0;
        boolean ambient = parts.length > 3 && asBoolean(parts[3], false);
        boolean particles = parts.length <= 4 || asBoolean(parts[4], true);
        boolean icon = parts.length <= 5 || asBoolean(parts[5], true);
        return new PotionEffect(type, Math.max(1, duration), Math.max(0, amplifier),
                ambient, particles, icon);
    }

    private static PotionEffectType resolveEffectType(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (normalized.startsWith("potion_")) {
            normalized = normalized.substring("potion_".length());
        }
        try {
            PotionEffectType byKey = resolveEffectViaRegistry(normalized);
            if (byKey != null) {
                return byKey;
            }
        } catch (Throwable ignored) {
            // sigue con getByName
        }
        return PotionEffectType.getByName(normalized.toUpperCase(Locale.ROOT));
    }

    /**
     * Resuelve un tipo de efecto de poción accediendo a {@code Registry.MOB_EFFECT}
     * mediante reflexión, para seguir compilando en versiones de Paper donde ese
     * campo no exista (ej. 1.20.x).
     */
    @SuppressWarnings("unchecked")
    private static PotionEffectType resolveEffectViaRegistry(String normalized) {
        try {
            Class<?> registryCls = Class.forName("org.bukkit.Registry");
            java.lang.reflect.Field mobEffectField = registryCls.getField("MOB_EFFECT");
            Object registry = mobEffectField.get(null);
            if (registry == null) {
                return null;
            }
            java.lang.reflect.Method getMethod = registry.getClass().getMethod(
                    "get", NamespacedKey.class);
            Object result = getMethod.invoke(registry, NamespacedKey.minecraft(normalized));
            if (result instanceof PotionEffectType effect) {
                return effect;
            }
        } catch (Throwable ignored) {
            // NO disponible en esta versión
        }
        return null;
    }

    /**
     * Acepta encantamientos en formato mapa ({@code DAMAGE_ALL: 5}) o lista
     * ({@code - DAMAGE_ALL:5} / {@code - DAMAGE_ALL: 5}).
     */
    public static Map<String, Integer> parseEnchantments(Object raw) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (raw == null) {
            return result;
        }

        if (raw instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                int level = asLevel(entry.getValue());
                if (level > 0) {
                    result.put(String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT), level);
                }
            }
            return result;
        }

        if (raw instanceof Iterable<?> iterable) {
            for (Object obj : iterable) {
                if (obj instanceof Map<?, ?> map) {
                    for (Map.Entry<?, ?> entry : map.entrySet()) {
                        int level = asLevel(entry.getValue());
                        if (level > 0) {
                            result.put(String.valueOf(entry.getKey()).toLowerCase(Locale.ROOT), level);
                        }
                    }
                } else if (obj != null) {
                    String text = String.valueOf(obj).trim();
                    int colon = text.lastIndexOf(':');
                    String key = colon > 0 ? text.substring(0, colon).trim() : text;
                    int level = colon > 0 ? asLevel(text.substring(colon + 1)) : 1;
                    if (!key.isEmpty() && level > 0) {
                        result.put(key.toLowerCase(Locale.ROOT), level);
                    }
                }
            }
        }

        return result;
    }

    private static int asLevel(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Resuelve un encantamiento por su clave moderna ({@code sharpness}) o por
     * su nombre clásico de Bukkit ({@code DAMAGE_ALL}).
     */
    @SuppressWarnings("deprecation")
    private static Enchantment resolveEnchantment(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        String normalized = key.toLowerCase(Locale.ROOT).replace(' ', '_');
        Enchantment byKey = Enchantment.getByKey(NamespacedKey.minecraft(normalized));
        if (byKey != null) {
            return byKey;
        }
        return Enchantment.getByName(normalized.toUpperCase(Locale.ROOT));
    }

    // --- Guardar a archivo YAML ---

    public void save(File file) throws IOException {
        String saveType = normalizeType(type);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("name", name);
        data.put("type", saveType);
        if (category != null && !category.isBlank() && !"General".equals(category)) {
            data.put("category", category);
        }
        if (isChargeMode()) {
            data.put("mode", "charge");
        }
        if (cost > 0) {
            data.put("cost", cost);
        }
        if (cooldown > 0) {
            data.put("cooldown", cooldown);
        }
        if (dailyLimit > 0) {
            data.put("daily-limit", dailyLimit);
        }
        if (stock > 0) {
            data.put("stock", stock);
        }
        if (worlds != null && !worlds.isEmpty()) {
            data.put("worlds", new ArrayList<>(worlds));
        }
        if (sound != null) {
            data.put("sound", sound);
        }
        if (particle != null) {
            data.put("particle", particle);
        }
        if (requirements != null && !requirements.isEmpty()) {
            data.put("requirements", requirements.toMap());
        }

        Map<String, Object> resultData = new LinkedHashMap<>();
        resultData.put("material", result.material);
        resultData.put("amount", result.amount);
        resultData.put("name", result.name);
        if (!result.lore.isEmpty()) {
            resultData.put("lore", result.lore);
        }
        if (!result.enchantments.isEmpty()) {
            resultData.put("enchantments", result.enchantments);
        }
        if (!result.customEnchantments.isEmpty()) {
            resultData.put("custom-enchantments", result.customEnchantments);
        }
        if (result.potionType != null && !result.potionType.isBlank()) {
            resultData.put("potion", result.potionType);
        }
        if (!result.effects.isEmpty()) {
            resultData.put("effects", result.effects);
        }
        if (result.color != null && !result.color.isBlank()) {
            resultData.put("color", result.color);
        }
        if (result.glow) {
            resultData.put("glow", true);
        }
        data.put("result", resultData);

        // Ingredientes según el tipo de receta (delegado al handler)
        CraftTypeHandlerRegistry.get(this).saveIngredients(this, data);

        try (OutputStreamWriter fos = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            yaml.dump(data, fos);
        }
    }

    /**
     * Serializa la base de alquimia de una receta (público para los handlers).
     */
    public static Object serializeBrewingBase(CraftRecipe recipe) {
        if (recipe.brewingBase == null) {
            return "POTION";
        }
        if (!recipe.brewingBaseExact && isPotionMaterial(recipe.brewingBase.getType().name())) {
            return recipe.brewingBase.getType().name();
        }
        return serializeItem(recipe.brewingBase);
    }

    // --- Convertir a Recipe de Bukkit ---

    /**
     * Comprueba que el craft sea utilizable en una mesa de crafteo.
     *
     * @return {@code null} si es válido, o el motivo del error.
     */
    public String validate() {
        if (result == null || !result.isValid()) {
            String error = result.validate();
            return error != null ? error : "Falta el item de resultado.";
        }
        return CraftTypeHandlerRegistry.get(this).validate(this);
    }

    public boolean isValid() {
        return validate() == null;
    }

    /** Devuelve una copia independiente de este craft. */
    public CraftRecipe copy() {
        CraftRecipe copy = new CraftRecipe();
        copy.id = this.id;
        copy.name = this.name;
        copy.type = this.type;
        copy.category = this.category;
        copy.mode = this.mode;
        copy.dailyLimit = this.dailyLimit;
        copy.stock = this.stock;
        copy.worlds = new ArrayList<>(this.worlds);
        copy.sound = this.sound;
        copy.particle = this.particle;

        copy.result = this.result.copy();

        copy.shape = new ArrayList<>(this.shape);
        copy.ingredients = new LinkedHashMap<>();
        this.ingredients.forEach((symbol, item) -> copy.ingredients.put(symbol, item.clone()));
        copy.input = this.input == null ? null : this.input.clone();
        copy.smithingTemplate = this.smithingTemplate == null ? null : this.smithingTemplate.clone();
        copy.smithingBase = this.smithingBase == null ? null : this.smithingBase.clone();
        copy.smithingAddition = this.smithingAddition == null ? null : this.smithingAddition.clone();
        copy.grindstoneUpper = this.grindstoneUpper == null ? null : this.grindstoneUpper.clone();
        copy.grindstoneLower = this.grindstoneLower == null ? null : this.grindstoneLower.clone();
        copy.brewingBase = this.brewingBase == null ? null : this.brewingBase.clone();
        copy.brewingBaseExact = this.brewingBaseExact;
        copy.brewingIngredient = this.brewingIngredient == null ? null : this.brewingIngredient.clone();
        copy.experience = this.experience;
        copy.cookTime = this.cookTime;
        copy.cost = this.cost;
        copy.cooldown = this.cooldown;
        copy.requirements = this.requirements.copy();
        return copy;
    }

    public Recipe toBukkitRecipe(NamespacedKey key) {
        String error = validate();
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
        return CraftTypeHandlerRegistry.get(this).toBukkitRecipe(this, key);
    }

    /**
     * Elección de ingrediente para Bukkit.
     *
     * <p>Los items sin personalizar usan {@link RecipeChoice.MaterialChoice}
     * para que cualquier unidad del material sirva; las etiquetas
     * ({@code #planks}, {@code #logs}...) aceptan cualquier material de la
     * etiqueta; los items con nombre, lore o encantamientos exigen
     * coincidencia exacta.</p>
     */
    public static RecipeChoice choiceFor(ItemStack item) {
        Tag<Material> tag = tagOf(item);
        if (tag != null) {
            return new RecipeChoice.MaterialChoice(tag);
        }
        ItemMeta meta = item.getItemMeta();
        boolean custom = CustomItems.isCustom(item)
                || (meta != null
                && (meta.hasDisplayName() || meta.hasLore() || !meta.getEnchants().isEmpty()
                || CustomEnchantments.hasAny(item)));
        if (custom) {
            return new RecipeChoice.ExactChoice(item);
        }
        return new RecipeChoice.MaterialChoice(item.getType());
    }

    /** Etiqueta de material de un ingrediente (si se definió con {@code #tag}). */
    public static Tag<Material> tagOf(ItemStack item) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        String raw = meta.getPersistentDataContainer().get(TAG_KEY, PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return resolveTag(raw);
    }

    /** Resuelve una etiqueta tipo {@code #planks} o {@code #minecraft:logs}. */
    public static Tag<Material> resolveTag(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            value = value.substring(1);
        }
        NamespacedKey key;
        if (value.contains(":")) {
            key = NamespacedKey.fromString(value.toLowerCase(Locale.ROOT));
        } else {
            key = NamespacedKey.minecraft(value.toLowerCase(Locale.ROOT));
        }
        if (key == null) {
            return null;
        }
        Tag<Material> tag = Bukkit.getTag("items", key, Material.class);
        if (tag == null) {
            tag = Bukkit.getTag("blocks", key, Material.class);
        }
        return tag == null ? null : tag;
    }

    // --- Tipos de receta ---

    /** Normaliza el nombre del tipo y admite alias en español. */
    public static String normalizeType(String raw) {
        if (raw == null) {
            return "shaped";
        }
        String value = raw.toLowerCase(Locale.ROOT).trim().replace(' ', '_').replace('-', '_');
        return switch (value) {
            case "shapeless", "sin_forma" -> "shapeless";
            case "furnace", "horno" -> "furnace";
            case "smoker", "smoking", "ahumador" -> "smoker";
            case "blast", "blasting", "blast_furnace", "alto_horno" -> "blast_furnace";
            case "campfire", "fogata" -> "campfire";
            case "stonecutter", "cortapiedras" -> "stonecutter";
            case "smithing", "smithing_transform", "forja" -> "smithing";
            case "smithing_trim", "trim", "recorte", "adorno", "forja_recorte" -> "smithing_trim";
            case "grindstone", "afiladora", "piedra_de_afilar", "amolar" -> "grindstone";
            case "brewing", "brew", "alquimia", "pocion", "pociones", "brewing_stand" -> "brewing";
            default -> "shaped";
        };
    }

    public static String normalizeMode(String raw) {
        if (raw == null) {
            return "check";
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "charge", "cobrar", "cobro", "pay", "pagar" -> "charge";
            default -> "check";
        };
    }

    /** Recetas con una sola entrada (horno, ahumador, campfire, cortapiedras). */
    public static boolean isSingleInput(String type) {
        return switch (normalizeType(type)) {
            case "furnace", "smoker", "blast_furnace", "campfire", "stonecutter" -> true;
            default -> false;
        };
    }

    /** Forja (transformación o recorte de armadura). */
    public static boolean isSmithing(String type) {
        String normalized = normalizeType(type);
        return "smithing".equals(normalized) || "smithing_trim".equals(normalized);
    }

    public static boolean isSmithingTrim(String type) {
        return "smithing_trim".equals(normalizeType(type));
    }

    public static boolean isGrindstone(String type) {
        return "grindstone".equals(normalizeType(type));
    }

    public static boolean isBrewing(String type) {
        return "brewing".equals(normalizeType(type));
    }

    public static boolean isPotionMaterial(String raw) {
        if (raw == null) {
            return false;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "POTION", "SPLASH_POTION", "LINGERING_POTION" -> true;
            default -> false;
        };
    }

    /** Tiempo de cocción por defecto en ticks. */
    public static int defaultCookTime(String type) {
        return switch (normalizeType(type)) {
            case "smoker", "blast_furnace" -> 100;
            case "campfire" -> 600;
            default -> 200;
        };
    }

    /** Nombre legible del tipo para menús y mensajes. */
    public static String typeLabel(String type) {
        return switch (normalizeType(type)) {
            case "shapeless" -> "Sin forma";
            case "furnace" -> "Horno";
            case "smoker" -> "Ahumador";
            case "blast_furnace" -> "Alto horno";
            case "campfire" -> "Fogata";
            case "stonecutter" -> "Cortapiedras";
            case "smithing" -> "Forja";
            case "smithing_trim" -> "Recorte de armadura";
            case "grindstone" -> "Afiladora";
            case "brewing" -> "Alquimia";
            default -> "Con forma";
        };
    }

    public static ItemStack firstIngredient(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            for (Object value : map.values()) {
                ItemStack item = toItemStack(value);
                if (item != null) {
                    return item;
                }
            }
        } else if (raw instanceof List<?> list) {
            for (Object value : list) {
                ItemStack item = toItemStack(value);
                if (item != null) {
                    return item;
                }
            }
        }
        return null;
    }

    public static List<String> stringList(Object raw) {
        List<String> result = new ArrayList<>();
        if (raw instanceof Iterable<?> iterable) {
            for (Object entry : iterable) {
                if (entry != null) {
                    result.add(String.valueOf(entry));
                }
            }
        } else if (raw != null) {
            result.add(String.valueOf(raw));
        }
        return result;
    }

    public static boolean asBoolean(Object value, boolean fallback) {
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        if (value != null) {
            String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
            if (text.equals("true") || text.equals("si") || text.equals("sí") || text.equals("1")) {
                return true;
            }
            if (text.equals("false") || text.equals("no") || text.equals("0")) {
                return false;
            }
        }
        return fallback;
    }

    private static float asFloat(Object value, float fallback) {
        if (value instanceof Number number) {
            return number.floatValue();
        }
        try {
            return Float.parseFloat(String.valueOf(value));
        } catch (Exception e) {
            return fallback;
        }
    }

    public static int asInt(Object value, int fallback) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    public static Map<String, Object> serializeItem(ItemStack item) {
        Map<String, Object> itemData = new LinkedHashMap<>();
        if (item == null) {
            itemData.put("material", "STONE");
            itemData.put("amount", 1);
            return itemData;
        }
        itemData.put("material", materialId(item));
        itemData.put("amount", item.getAmount());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            Component displayName = meta.displayName();
            if (displayName != null) {
                itemData.put("name", mini.serialize(displayName));
            }
            List<Component> lore = meta.lore();
            if (lore != null && !lore.isEmpty()) {
                List<String> lines = new ArrayList<>();
                for (Component line : lore) {
                    String plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
                            .plainText().serialize(line);
                    if (!plain.startsWith("✦ ")) {
                        lines.add(mini.serialize(line));
                    }
                }
                if (!lines.isEmpty()) {
                    itemData.put("lore", lines);
                }
            }
            Map<String, Integer> ench = new LinkedHashMap<>();
            meta.getEnchants().forEach((e, l) -> ench.put(e.getKey().getKey(), l));
            if (!ench.isEmpty()) {
                itemData.put("enchantments", ench);
            }
            Map<String, Integer> customEnchants = CustomEnchantments.all(item);
            if (!customEnchants.isEmpty()) {
                itemData.put("custom-enchantments", customEnchants);
            }
            if (meta instanceof PotionMeta potionMeta) {
                PotionType base = potionMeta.getBasePotionType();
                if (base != null) {
                    itemData.put("potion", base.name());
                }
                if (potionMeta.hasCustomEffects()) {
                    List<String> effects = new ArrayList<>();
                    for (PotionEffect effect : potionMeta.getCustomEffects()) {
                        effects.add(effect.getType().getKey().getKey().toUpperCase(Locale.ROOT)
                                + ":" + effect.getDuration() + ":" + effect.getAmplifier()
                                + ":" + effect.isAmbient() + ":" + effect.hasParticles()
                                + ":" + effect.hasIcon());
                    }
                    if (!effects.isEmpty()) {
                        itemData.put("effects", effects);
                    }
                }
                if (potionMeta.hasColor() && potionMeta.getColor() != null) {
                    itemData.put("color", String.format("#%06X", potionMeta.getColor().asRGB()));
                }
            }
            if (Boolean.TRUE.equals(meta.getEnchantmentGlintOverride())) {
                itemData.put("glow", true);
            }
        }
        return itemData;
    }

    // --- Materiales personalizados ---

    /**
     * Acepta materiales de vanilla, etiquetas ({@code #planks}), IDs de
     * ItemsAdder/CraftEngine/Oraxen/Nexo e ítems codificados en Base64.
     */
    public static boolean isKnownMaterial(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        if (raw.startsWith("#")) {
            return resolveTag(raw) != null;
        }
        if (ItemCodec.isEncoded(raw)) {
            return ItemCodec.decode(raw) != null;
        }
        if (raw.contains(":") && CustomItems.resolve(raw) != null) {
            return true;
        }
        Material material = Material.matchMaterial(raw);
        if (material == null && raw.toLowerCase(Locale.ROOT).startsWith("minecraft:")) {
            material = Material.matchMaterial(raw.substring("minecraft:".length()));
        }
        return material != null && !material.isAir();
    }

    /** Construye el ítem base de un ingrediente o resultado. */
    public static ItemStack buildItem(String raw, int amount) {
        int size = Math.max(1, amount);
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (value.startsWith("#")) {
            Tag<Material> tag = resolveTag(value);
            if (tag == null) {
                return null;
            }
            Material first = null;
            for (Material member : tag.getValues()) {
                if (member.isItem() && !member.isAir()) {
                    if (first == null || member.name().compareTo(first.name()) < 0) {
                        first = member;
                    }
                }
            }
            if (first == null) {
                return null;
            }
            ItemStack tagged = new ItemStack(first, size);
            ItemMeta meta = tagged.getItemMeta();
            if (meta != null) {
                String tagName = value.startsWith("#") ? value.substring(1) : value;
                meta.getPersistentDataContainer().set(TAG_KEY, PersistentDataType.STRING, tagName);
                tagged.setItemMeta(meta);
            }
            return tagged;
        }
        if (ItemCodec.isEncoded(value)) {
            ItemStack decoded = ItemCodec.decode(value);
            if (decoded != null) {
                decoded.setAmount(size);
            }
            return decoded;
        }
        if (value.contains(":")) {
            ItemStack custom = CustomItems.resolve(value);
            if (custom != null) {
                custom.setAmount(size);
                return custom;
            }
        }
        Material material = Material.matchMaterial(value);
        if (material == null && value.toLowerCase(Locale.ROOT).startsWith("minecraft:")) {
            material = Material.matchMaterial(value.substring("minecraft:".length()));
        }
        if (material == null || material.isAir()) {
            return null;
        }
        return new ItemStack(material, size);
    }

    /** Material legible para guardar en el YAML. */
    public static String materialId(ItemStack item) {
        Tag<Material> tag = tagOf(item);
        if (tag != null) {
            ItemMeta meta = item.getItemMeta();
            String raw = meta.getPersistentDataContainer().get(TAG_KEY, PersistentDataType.STRING);
            if (raw != null && !raw.isBlank()) {
                return "#" + raw;
            }
        }
        String custom = CustomItems.idOf(item);
        if (custom != null) {
            return custom.contains(":") ? custom : "craftengine:" + custom;
        }
        if (ItemCodec.hasCustomData(item)) {
            return ItemCodec.encode(item);
        }
        return item.getType().name();
    }

}
