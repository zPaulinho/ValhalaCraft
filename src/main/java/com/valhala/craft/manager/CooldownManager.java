package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Guarda los cooldowns por jugador y craft en {@code cooldowns.yml}.
 */
public class CooldownManager {

    private final ValhalaCraftPlugin plugin;
    private final File file;
    private final Map<UUID, Map<String, Long>> expiry = new HashMap<>();

    public CooldownManager(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "cooldowns.yml");
        load();
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("cooldowns");
        if (root == null) {
            return;
        }
        for (String rawUuid : root.getKeys(false)) {
            ConfigurationSection playerSection = root.getConfigurationSection(rawUuid);
            if (playerSection == null) {
                continue;
            }
            try {
                UUID uuid = UUID.fromString(rawUuid);
                Map<String, Long> crafts = new HashMap<>();
                for (String craftId : playerSection.getKeys(false)) {
                    crafts.put(craftId, playerSection.getLong(craftId, 0L));
                }
                expiry.put(uuid, crafts);
            } catch (IllegalArgumentException ignored) {
                // UUID inválido
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Map<String, Long>> playerEntry : expiry.entrySet()) {
            for (Map.Entry<String, Long> craftEntry : playerEntry.getValue().entrySet()) {
                if (craftEntry.getValue() > now) {
                    yaml.set("cooldowns." + playerEntry.getKey() + "." + craftEntry.getKey(),
                            craftEntry.getValue());
                }
            }
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(file);
        } catch (Exception e) {
            plugin.logSevere("No se pudieron guardar los cooldowns: " + e.getMessage());
        }
    }

    /** Segundos que le quedan al jugador para ese craft (0 si puede). */
    public long remaining(Player player, CraftRecipe recipe) {
        if (recipe == null || recipe.getCooldown() <= 0) {
            return 0;
        }
        Map<String, Long> crafts = expiry.get(player.getUniqueId());
        if (crafts == null) {
            return 0;
        }
        long until = crafts.getOrDefault(recipe.getId(), 0L);
        long remaining = until - System.currentTimeMillis();
        if (remaining <= 0) {
            return 0;
        }
        return (remaining + 999) / 1000;
    }

    public void mark(Player player, CraftRecipe recipe) {
        if (recipe == null || recipe.getCooldown() <= 0) {
            return;
        }
        expiry.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>())
                .put(recipe.getId(), System.currentTimeMillis() + recipe.getCooldown() * 1000L);
        save();
    }

    /** Borra el cooldown de un jugador (útil para administración). */
    public void clear(Player player) {
        expiry.remove(player.getUniqueId());
        save();
    }
}
