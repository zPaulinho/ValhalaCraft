package com.valhala.craft.integration;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Expansión de PlaceholderAPI para ValhalaCraft.
 *
 * <p>Identificador: {@code valhalacraft}.</p>
 */
public class ValhalaCraftExpansion extends PlaceholderExpansion {

    private final ValhalaCraftPlugin plugin;

    public ValhalaCraftExpansion(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "valhalacraft";
    }

    @Override
    public String getAuthor() {
        return "zPaulinho";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (params == null || params.isEmpty()) {
            return "";
        }

        String key = params.toLowerCase(Locale.ROOT);
        var manager = plugin.getCraftManager();
        if (manager == null) {
            return "";

        }

        // --- Placeholders generales ---
        switch (key) {
            case "total":
                return String.valueOf(manager.getCraftCount());
            case "registered":
                return String.valueOf(manager.getRegisteredCount());
            case "invalid":
                return String.valueOf(manager.getInvalidCount());
            case "version":
                return plugin.getPluginMeta().getVersion();
            case "economy":
            case "vault":
                return com.valhala.craft.integration.EconomyHook.isAvailable() ? "si" : "no";
            case "prefix":
                return LegacyComponentSerializer.legacySection().serialize(plugin.prefix());
            case "shaped":
                return String.valueOf(manager.getCrafts().values().stream()
                        .filter(c -> "shaped".equalsIgnoreCase(c.getType())).count());
            case "shapeless":
                return String.valueOf(manager.getCrafts().values().stream()
                        .filter(c -> !"shaped".equalsIgnoreCase(c.getType())).count());
            case "ids":
                return String.join(", ", manager.getCrafts().keySet());
            case "total_ingredients":
                return String.valueOf(manager.getCrafts().values().stream()
                        .mapToInt(c -> c.getIngredients() == null ? 0 : c.getIngredients().size())
                        .sum());
            case "top_result": {
                Map<String, Integer> counts = new LinkedHashMap<>();
                for (CraftRecipe recipe : manager.getCrafts().values()) {
                    if (recipe.getResult() == null || recipe.getResult().material == null) {
                        continue;
                    }
                    counts.merge(recipe.getResult().material.toUpperCase(Locale.ROOT), 1, Integer::sum);
                }
                return counts.entrySet().stream()
                        .max(Map.Entry.comparingByValue())
                        .map(e -> prettyMaterial(e.getKey()))
                        .orElse("-");
            }
            case "craftable": {
                if (!(player instanceof Player online)) {
                    return "0";
                }
                return String.valueOf(craftableCrafts(online).size());
            }
            case "craftable_ids": {
                if (!(player instanceof Player online)) {
                    return "";
                }
                return String.join(", ", craftableCrafts(online));
            }
            case "mission_current", "mision_actual": {
                if (!(player instanceof Player online) || plugin.getMissions() == null
                        || plugin.getMissionHud() == null) {
                    return "";
                }
                var definition = plugin.getMissionHud().currentMission(online);
                return definition == null ? "" : Text.plain(definition.getName());
            }
            case "mission_current_id", "mision_actual_id": {
                if (!(player instanceof Player online) || plugin.getMissions() == null
                        || plugin.getMissionHud() == null) {
                    return "";
                }
                var definition = plugin.getMissionHud().currentMission(online);
                return definition == null ? "" : definition.getId();
            }
            case "mission_current_progress", "mision_actual_progreso": {
                if (!(player instanceof Player online) || plugin.getMissions() == null
                        || plugin.getMissionHud() == null) {
                    return "0/0";
                }
                var definition = plugin.getMissionHud().currentMission(online);
                return definition == null ? ""
                        : plugin.getMissions().progressLabel(online, definition.getId());
            }
            case "mission_current_percent", "mision_actual_porcentaje": {
                if (!(player instanceof Player online) || plugin.getMissions() == null
                        || plugin.getMissionHud() == null) {
                    return "0%";
                }
                var definition = plugin.getMissionHud().currentMission(online);
                return definition == null ? "0%"
                        : plugin.getMissionHud().percent(plugin.getMissions(), online, definition) + "%";
            }
            case "mission_current_bar", "mision_actual_barra": {
                if (!(player instanceof Player online) || plugin.getMissions() == null
                        || plugin.getMissionHud() == null) {
                    return "";
                }
                var definition = plugin.getMissionHud().currentMission(online);
                if (definition == null) {
                    return "";
                }
                return LegacyComponentSerializer.legacySection().serialize(Text.deserialize(
                        plugin.getMissionHud().bar(plugin.getMissions(), online, definition)));
            }
            case "missions_completed", "mission_completed", "misiones_completadas": {
                if (!(player instanceof Player online) || plugin.getMissions() == null) {
                    return "0";
                }
                return String.valueOf(plugin.getMissions().completedCount(online));
            }
            case "missions_total", "misiones_total": {
                return plugin.getMissions() == null ? "0"
                        : String.valueOf(plugin.getMissions().getDefinitions().size());
            }
            case "missions_pending", "misiones_pendientes": {
                if (!(player instanceof Player online) || plugin.getMissions() == null) {
                    return "0";
                }
                int total = plugin.getMissions().getDefinitions().size();
                return String.valueOf(Math.max(0, total - plugin.getMissions().completedCount(online)));
            }
            case "missions_percent", "misiones_porcentaje": {
                if (!(player instanceof Player online) || plugin.getMissions() == null) {
                    return "0%";
                }
                int total = plugin.getMissions().getDefinitions().size();
                if (total <= 0) {
                    return "0%";
                }
                int completed = plugin.getMissions().completedCount(online);
                return Math.round(100.0 * completed / total) + "%";
            }
            default:
                break;
        }

        // --- Requisitos y misiones ---
        if (key.startsWith("require_money_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "require_money_"));
            return recipe == null ? "0" : String.valueOf(recipe.getRequirements().getMoney());
        }
        if (key.startsWith("require_level_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "require_level_"));
            return recipe == null ? "0" : String.valueOf(recipe.getRequirements().getLevel());
        }
        if (key.startsWith("require_permission_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "require_permission_"));
            if (recipe == null || recipe.getRequirements().getPermission() == null) {
                return "";
            }
            return recipe.getRequirements().getPermission();
        }
        if (key.startsWith("require_mission_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "require_mission_"));
            if (recipe == null || recipe.getRequirements().getMission() == null) {
                return "";
            }
            return recipe.getRequirements().getMission();
        }
        if (key.startsWith("require_items_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "require_items_"));
            return recipe == null ? "0"
                    : String.valueOf(recipe.getRequirements().getItems().size());
        }
        if (key.startsWith("mission_completed_")) {
            if (!(player instanceof Player online) || plugin.getMissions() == null) {
                return "no";
            }
            return yesNo(plugin.getMissions().isCompleted(online,
                    idFrom(key, "mission_completed_")));
        }
        if (key.startsWith("mission_progress_")) {
            if (!(player instanceof Player online) || plugin.getMissions() == null) {
                return "0";
            }
            return plugin.getMissions().progressLabel(online, idFrom(key, "mission_progress_"));
        }
        if (key.startsWith("mission_name_")) {
            var definition = plugin.getMissions() == null ? null
                    : plugin.getMissions().getDefinition(idFrom(key, "mission_name_"));
            return definition == null ? "" : Text.plain(definition.getName());
        }
        if (key.startsWith("mission_desc_")) {
            var definition = plugin.getMissions() == null ? null
                    : plugin.getMissions().getDefinition(idFrom(key, "mission_desc_"));
            return definition == null ? "" : Text.plain(definition.getDescription());
        }
        if (key.startsWith("mission_progress_bar_")) {
            if (!(player instanceof Player online) || plugin.getMissions() == null) {
                return "";
            }
            String id = idFrom(key, "mission_progress_bar_");
            if (plugin.getMissions().getDefinition(id) == null) {
                return "";
            }
            return LegacyComponentSerializer.legacySection().serialize(
                    Text.deserialize(plugin.getMissions().progressBar(online, id)));
        }
        if (key.startsWith("mission_required_by_")) {
            if (plugin.getMissions() == null) {
                return "";
            }
            return String.join(", ", plugin.getMissions().craftsRequiring(
                    idFrom(key, "mission_required_by_")));
        }
        if (key.startsWith("mission_total")) {
            return plugin.getMissions() == null ? "0"
                    : String.valueOf(plugin.getMissions().getDefinitions().size());
        }

        // --- Estadísticas de crafteo ---
        if (key.startsWith("mission_started_")) {
            if (!(player instanceof Player online) || plugin.getMissions() == null) {
                return "no";
            }
            return yesNo(plugin.getMissions().isStarted(online,
                    idFrom(key, "mission_started_")));
        }
        if (key.equals("stats_total") || key.equals("crafts_total")) {
            if (!(player instanceof Player online) || plugin.getStats() == null) {
                return "0";
            }
            return String.valueOf(plugin.getStats().totalAll(online));
        }
        if (key.equals("stats_daily") || key.equals("crafts_daily")) {
            if (!(player instanceof Player online) || plugin.getStats() == null) {
                return "0";
            }
            return String.valueOf(plugin.getStats().dailyFor(online).values().stream()
                    .mapToInt(Integer::intValue).sum());
        }
        if (key.startsWith("stats_craft_")) {
            if (!(player instanceof Player online) || plugin.getStats() == null) {
                return "0";
            }
            return String.valueOf(plugin.getStats().totalCount(online,
                    idFrom(key, "stats_craft_")));
        }

        // --- Placeholders por craft: <accion>_<id> ---
        if (key.startsWith("exists_")) {
            return yesNo(manager.getCraft(idFrom(key, "exists_")) != null);
        }
        if (key.startsWith("valid_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "valid_"));
            return recipe == null ? "no" : yesNo(recipe.isValid());
        }
        if (key.startsWith("status_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "status_"));
            if (recipe == null) {
                return "No existe";
            }
            if (!recipe.isValid()) {
                return "Invalido";
            }
            return manager.isRegistered(recipe.getId()) ? "Registrado" : "Sin registrar";
        }
        if (key.startsWith("name_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "name_"));
            if (recipe == null) {
                return "";
            }
            String name = recipe.getName();
            return name == null || name.isBlank() ? recipe.getId() : Text.plain(name);
        }
        if (key.startsWith("type_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "type_"));
            if (recipe == null) {
                return "";
            }
            return CraftRecipe.typeLabel(recipe.getType());
        }
        if (key.startsWith("result_amount_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "result_amount_"));
            if (recipe == null || recipe.getResult() == null) {
                return "0";
            }
            return String.valueOf(recipe.getResult().amount);
        }
        if (key.startsWith("result_name_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "result_name_"));
            if (recipe == null || recipe.getResult() == null) {
                return "";
            }
            String name = recipe.getResult().name;
            return name == null || name.isBlank()
                    ? prettyMaterial(recipe.getResult().material)
                    : Text.plain(name);
        }
        if (key.startsWith("result_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "result_"));
            if (recipe == null || recipe.getResult() == null) {
                return "";
            }
            return prettyMaterial(recipe.getResult().material);
        }
        if (key.startsWith("cost_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "cost_"));
            return recipe == null ? "0" : String.valueOf(recipe.getCost());
        }
        if (key.startsWith("cooldown_remaining_")) {
            if (!(player instanceof Player online)) {
                return "0";
            }
            CraftRecipe recipe = manager.getCraft(idFrom(key, "cooldown_remaining_"));
            if (recipe == null || plugin.getCooldowns() == null) {
                return "0";
            }
            return String.valueOf(plugin.getCooldowns().remaining(online, recipe));
        }
        if (key.startsWith("cooldown_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "cooldown_"));
            return recipe == null ? "0" : String.valueOf(recipe.getCooldown());
        }
        if (key.startsWith("ingredients_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "ingredients_"));
            if (recipe == null || recipe.getIngredients() == null) {
                return "0";
            }
            return String.valueOf(recipe.getIngredients().size());
        }
        if (key.startsWith("shape_")) {
            CraftRecipe recipe = manager.getCraft(idFrom(key, "shape_"));
            if (recipe == null || recipe.getShape() == null || recipe.getShape().isEmpty()) {
                return "-";
            }
            return String.join(" / ", recipe.getShape());
        }
        if (key.startsWith("can_craft_")) {
            if (!(player instanceof Player online)) {
                return "no";
            }
            CraftRecipe recipe = manager.getCraft(idFrom(key, "can_craft_"));
            if (recipe == null) {
                return "no";
            }
            return yesNo(missingCount(online, recipe) == 0);
        }
        if (key.startsWith("missing_")) {
            if (!(player instanceof Player online)) {
                return "0";
            }
            CraftRecipe recipe = manager.getCraft(idFrom(key, "missing_"));
            if (recipe == null) {
                return "0";
            }
            return String.valueOf(missingCount(online, recipe));
        }

        return null;
    }

    private static String idFrom(String key, String prefix) {
        return key.substring(prefix.length());
    }

    private static String yesNo(boolean value) {
        return value ? "si" : "no";
    }

    private static String prettyMaterial(String material) {
        if (material == null) {
            return "";
        }
        return material.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** Lista de crafts que el jugador puede craftear ahora mismo. */
    private List<String> craftableCrafts(Player player) {
        List<String> result = new ArrayList<>();
        for (CraftRecipe recipe : plugin.getCraftManager().getCrafts().values()) {
            if (recipe.isValid() && missingCount(player, recipe) == 0) {
                result.add(recipe.getId());
            }
        }
        return result;
    }

    /** Cuántos tipos de ingrediente le faltan al jugador para un craft. */
    private static int missingCount(Player player, CraftRecipe recipe) {
        Map<Material, Integer> required = requiredItems(recipe);
        if (required.isEmpty()) {
            return 0;
        }
        int missing = 0;
        for (Map.Entry<Material, Integer> entry : required.entrySet()) {
            int have = countMaterial(player.getInventory(), entry.getKey());
            if (have < entry.getValue()) {
                missing++;
            }
        }
        return missing;
    }

    private static int countMaterial(PlayerInventory inventory, Material material) {
        int total = 0;
        for (ItemStack item : inventory.getStorageContents()) {
            if (item != null && item.getType() == material) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private static Map<Material, Integer> requiredItems(CraftRecipe recipe) {
        Map<Material, Integer> required = new LinkedHashMap<>();
        if (recipe.getIngredients() == null) {
            return required;
        }
        if ("shaped".equalsIgnoreCase(recipe.getType()) && recipe.getShape() != null) {
            for (String row : recipe.getShape()) {
                if (row == null) {
                    continue;
                }
                for (char symbol : row.toCharArray()) {
                    if (symbol == ' ') {
                        continue;
                    }
                    ItemStack item = recipe.getIngredients().get(symbol);
                    if (item != null) {
                        required.merge(item.getType(), Math.max(1, item.getAmount()), Integer::sum);
                    }
                }
            }
        } else {
            for (ItemStack item : recipe.getIngredients().values()) {
                if (item != null) {
                    required.merge(item.getType(), Math.max(1, item.getAmount()), Integer::sum);
                }
            }
        }
        return required;
    }
}
