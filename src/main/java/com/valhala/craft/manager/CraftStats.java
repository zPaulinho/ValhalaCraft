package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Estadísticas de crafteo, límites diarios por jugador y stock diario global.
 *
 * <p>Se guarda en {@code stats-data.yml}. Los contadores diarios se reinician
 * automáticamente al cambiar de día.</p>
 */
public class CraftStats {

    private final ValhalaCraftPlugin plugin;
    private final File file;
    private final Map<UUID, Map<String, Integer>> total = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> daily = new HashMap<>();
    private final Map<String, Integer> dailyStock = new HashMap<>();
    /** Dinero gastado por jugador y craft (para tablas de clasificación). */
    private final Map<UUID, Map<String, Double>> moneySpent = new HashMap<>();
    private String day = LocalDate.now().toString();
    private boolean dirty;

    public CraftStats(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "stats-data.yml");
        load();
        rollover(false);
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        day = yaml.getString("day", LocalDate.now().toString());
        total.clear();
        readPlayerSection(yaml.getConfigurationSection("total"), total);
        daily.clear();
        readPlayerSection(yaml.getConfigurationSection("daily"), daily);
        dailyStock.clear();
        ConfigurationSection stockSection = yaml.getConfigurationSection("stock");
        if (stockSection != null) {
            for (String id : stockSection.getKeys(false)) {
                dailyStock.put(id.toLowerCase(), stockSection.getInt(id, 0));
            }
        }
        moneySpent.clear();
        ConfigurationSection moneySection = yaml.getConfigurationSection("money-spent");
        if (moneySection != null) {
            for (String rawUuid : moneySection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(rawUuid);
                    ConfigurationSection section = moneySection.getConfigurationSection(rawUuid);
                    if (section == null) {
                        continue;
                    }
                    Map<String, Double> values = new HashMap<>();
                    for (String id : section.getKeys(false)) {
                        double amount = section.getDouble(id, 0);
                        if (amount > 0) {
                            values.put(id.toLowerCase(), amount);
                        }
                    }
                    if (!values.isEmpty()) {
                        moneySpent.put(uuid, values);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
    }

    private void readPlayerSection(ConfigurationSection root, Map<UUID, Map<String, Integer>> target) {
        if (root == null) {
            return;
        }
        for (String rawUuid : root.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(rawUuid);
                ConfigurationSection section = root.getConfigurationSection(rawUuid);
                if (section == null) {
                    continue;
                }
                Map<String, Integer> values = new HashMap<>();
                for (String id : section.getKeys(false)) {
                    int count = section.getInt(id, 0);
                    if (count > 0) {
                        values.put(id.toLowerCase(), count);
                    }
                }
                if (!values.isEmpty()) {
                    target.put(uuid, values);
                }
            } catch (IllegalArgumentException ignored) {
                // UUID inválido
            }
        }
    }

    /** Reinicia los contadores diarios si cambió el día. */
    public boolean rollover() {
        return rollover(true);
    }

    private boolean rollover(boolean markDirty) {
        String today = LocalDate.now().toString();
        if (today.equals(day)) {
            return false;
        }
        day = today;
        daily.clear();
        dailyStock.clear();
        if (markDirty) {
            dirty = true;
            save();
        }
        return true;
    }

    public String getDay() {
        return day;
    }

    public int dailyCount(Player player, String craftId) {
        if (player == null || craftId == null) {
            return 0;
        }
        rollover();
        return daily.getOrDefault(player.getUniqueId(), Map.of())
                .getOrDefault(craftId.toLowerCase(), 0);
    }

    public int globalDailyCount(String craftId) {
        if (craftId == null) {
            return 0;
        }
        rollover();
        return dailyStock.getOrDefault(craftId.toLowerCase(), 0);
    }

    public int totalCount(UUID uuid, String craftId) {
        if (uuid == null || craftId == null) {
            return 0;
        }
        return total.getOrDefault(uuid, Map.of()).getOrDefault(craftId.toLowerCase(), 0);
    }

    public int totalCount(Player player, String craftId) {
        return player == null ? 0 : totalCount(player.getUniqueId(), craftId);
    }

    public int totalAll(Player player) {
        if (player == null) {
            return 0;
        }
        int sum = 0;
        for (int value : total.getOrDefault(player.getUniqueId(), Map.of()).values()) {
            sum += value;
        }
        return sum;
    }

    /** Registra {@code amount} crafteos completados. */
    public void record(Player player, CraftRecipe craft, int amount) {
        if (player == null || craft == null || amount <= 0) {
            return;
        }
        rollover();
        String id = craft.getId().toLowerCase();
        total.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>())
                .merge(id, amount, Integer::sum);
        daily.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>())
                .merge(id, amount, Integer::sum);
        dailyStock.merge(id, amount, Integer::sum);
        dirty = true;
    }

    /** Crafteos que aún puede hacer hoy el jugador (o {@link Integer#MAX_VALUE}). */
    public int remainingForPlayer(Player player, CraftRecipe craft) {
        if (craft == null || craft.getDailyLimit() <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, craft.getDailyLimit() - dailyCount(player, craft.getId()));
    }

    /** Unidades que quedan del stock diario global (o {@link Integer#MAX_VALUE}). */
    public int remainingStock(CraftRecipe craft) {
        if (craft == null || craft.getStock() <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, craft.getStock() - globalDailyCount(craft.getId()));
    }

    /** Ranking de jugadores por crafteos totales: uuid -> total. */
    public List<Map.Entry<UUID, Integer>> topPlayers(int limit) {
        Map<UUID, Integer> sums = new HashMap<>();
        for (Map.Entry<UUID, Map<String, Integer>> entry : total.entrySet()) {
            int sum = 0;
            for (int value : entry.getValue().values()) {
                sum += value;
            }
            if (sum > 0) {
                sums.put(entry.getKey(), sum);
            }
        }
        List<Map.Entry<UUID, Integer>> list = new ArrayList<>(sums.entrySet());
        list.sort(Map.Entry.<UUID, Integer>comparingByValue(Comparator.reverseOrder()));
        return list.subList(0, Math.min(Math.max(1, limit), list.size()));
    }

    /** Crafteos más usados por un jugador: craftId -> total. */
    public List<Map.Entry<String, Integer>> topCrafts(Player player, int limit) {
        if (player == null) {
            return List.of();
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(
                total.getOrDefault(player.getUniqueId(), Map.of()).entrySet());
        list.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()));
        return list.subList(0, Math.min(Math.max(1, limit), list.size()));
    }

    /** Crafteos más usados en todo el servidor. */
    public List<Map.Entry<String, Integer>> topServerCrafts(int limit) {
        Map<String, Integer> sums = new LinkedHashMap<>();
        for (Map<String, Integer> crafts : total.values()) {
            for (Map.Entry<String, Integer> entry : crafts.entrySet()) {
                sums.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(sums.entrySet());
        list.sort(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()));
        return list.subList(0, Math.min(Math.max(1, limit), list.size()));
    }

    /** Estadísticas diarias de un jugador: craftId -> count. */
    public Map<String, Integer> dailyFor(Player player) {
        if (player == null) {
            return Collections.emptyMap();
        }
        rollover();
        return Collections.unmodifiableMap(daily.getOrDefault(player.getUniqueId(), Map.of()));
    }

    public boolean isDirty() {
        return dirty;
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("day", day);
        writePlayerSection(yaml, "total", total);
        writePlayerSection(yaml, "daily", daily);
        writeMoneySection(yaml, "money-spent", moneySpent);
        for (Map.Entry<String, Integer> entry : dailyStock.entrySet()) {
            if (entry.getValue() > 0) {
                yaml.set("stock." + entry.getKey(), entry.getValue());
            }
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(file);
            dirty = false;
        } catch (Exception e) {
            plugin.logSevere("No se pudieron guardar las estadísticas: " + e.getMessage());
        }
    }

    private void writePlayerSection(YamlConfiguration yaml, String root,
                                    Map<UUID, Map<String, Integer>> source) {
        for (Map.Entry<UUID, Map<String, Integer>> playerEntry : source.entrySet()) {
            for (Map.Entry<String, Integer> craftEntry : playerEntry.getValue().entrySet()) {
                if (craftEntry.getValue() > 0) {
                    yaml.set(root + "." + playerEntry.getKey() + "." + craftEntry.getKey(),
                            craftEntry.getValue());
                }
            }
        }
    }

    private void writeMoneySection(YamlConfiguration yaml, String root,
                                   Map<UUID, Map<String, Double>> source) {
        for (Map.Entry<UUID, Map<String, Double>> playerEntry : source.entrySet()) {
            for (Map.Entry<String, Double> craftEntry : playerEntry.getValue().entrySet()) {
                if (craftEntry.getValue() > 0) {
                    yaml.set(root + "." + playerEntry.getKey() + "." + craftEntry.getKey(),
                            craftEntry.getValue());
                }
            }
        }
    }

    /** Número total de crafteos realizados por un jugador para un craft específico. */
    public int playerCraftCount(Player player, String craftId) {
        return totalCount(player, craftId);
    }

    /** Dinero total gastado por un jugador en un craft específico. */
    public double playerMoneySpent(Player player, String craftId) {
        if (player == null || craftId == null) {
            return 0;
        }
        return moneySpent.getOrDefault(player.getUniqueId(), Map.of())
                .getOrDefault(craftId.toLowerCase(), 0.0);
    }

    /** Registra dinero gastado por un jugador en un craft. */
    public void addMoneySpent(Player player, String craftId, double amount) {
        if (player == null || craftId == null || amount <= 0) {
            return;
        }
        moneySpent.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>())
                .merge(craftId.toLowerCase(), amount, Double::sum);
        dirty = true;
    }
}
