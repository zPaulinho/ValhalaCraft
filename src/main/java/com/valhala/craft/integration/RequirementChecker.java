package com.valhala.craft.integration;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.manager.CraftStats;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.CraftRequirements;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Comprueba si un jugador cumple los requisitos de un craft.
 *
 * <p>Los requisitos son solo de desbloqueo: no gastan dinero, niveles ni
 * ítems. El único cobro opcional es el {@code cost} del craft cuando se
 * configura {@code mode: charge}; los requisitos nunca se consumen.</p>
 */
public final class RequirementChecker {

    private RequirementChecker() {
    }

    /** Resultado de una comprobación. */
    public record Result(boolean success, String message) {
        public static Result ok() {
            return new Result(true, "");
        }

        public boolean failed() {
            return !success;
        }
    }

    public static Result check(ValhalaCraftPlugin plugin, Player player, CraftRecipe craft) {
        return check(plugin, player, craft, 1);
    }

    /**
     * Comprueba requisitos, mundo, límite diario y stock.
     *
     * @param amount unidades que se van a craftear de una vez (shift-clic, lote)
     */
    public static Result check(ValhalaCraftPlugin plugin, Player player, CraftRecipe craft, int amount) {
        if (craft == null || player == null) {
            return Result.ok();
        }
        int quantity = Math.max(1, amount);
        CraftRequirements requirements = effective(plugin, craft);

        if (requirements.getPermission() != null
                && !player.hasPermission(requirements.getPermission())) {
            return new Result(false, "<red>Necesitas el permiso <white>"
                    + requirements.getPermission() + "</white> para desbloquearlo.</red>");
        }

        if (requirements.getMission() != null
                && !plugin.getMissions().isCompleted(player, requirements.getMission())) {
            return new Result(false, "<red>Necesitas completar la misión <white>"
                    + missionName(plugin, requirements.getMission()) + "</white>.</red>");
        }

        if (requirements.getLevel() > 0 && player.getLevel() < requirements.getLevel()) {
            return new Result(false, "<red>Necesitas nivel <white>"
                    + requirements.getLevel() + "</white> (tienes <white>"
                    + player.getLevel() + "</white>).</red>");
        }

        for (CraftRequirements.RequiredItem item : requirements.getItems()) {
            int have = countItems(player, item);
            if (have < item.getAmount()) {
                return new Result(false, "<red>Necesitas llevar <white>" + item.getAmount() + "x "
                        + pretty(item.getMaterial()) + "</white> (tienes <white>" + have + "</white>).</red>");
            }
        }

        double money = money(plugin, craft, requirements);
        if (money > 0 && !EconomyHook.has(player, money)) {
            return new Result(false, "<red>Necesitas tener <white>" + EconomyHook.format(money)
                    + "</white> para desbloquearlo.</red>");
        }

        // Restricción de mundo
        List<String> worlds = craft.getWorlds();
        if (worlds != null && !worlds.isEmpty()) {
            String currentWorld = player.getWorld().getName();
            boolean allowed = false;
            for (String world : worlds) {
                if (world != null && world.equalsIgnoreCase(currentWorld)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                return new Result(false, "<red>Solo puedes usar este craft en: <white>"
                        + String.join(", ", worlds) + "</white>.</red>");
            }
        }

        // Límite diario por jugador y stock diario global
        if (plugin.getStats() != null) {
            CraftStats stats = plugin.getStats();
            if (craft.getDailyLimit() > 0) {
                int remaining = stats.remainingForPlayer(player, craft);
                if (remaining < quantity) {
                    if (remaining <= 0) {
                        return new Result(false, "<red>Ya alcanzaste el límite diario de <white>"
                                + craft.getDailyLimit() + "</white> para este craft. Vuelve mañana.</red>");
                    }
                    return new Result(false, "<red>Solo te quedan <white>" + remaining
                            + "</white> usos hoy de este craft (límite diario: <white>"
                            + craft.getDailyLimit() + "</white>).</red>");
                }
            }
            if (craft.getStock() > 0) {
                int remaining = stats.remainingStock(craft);
                if (remaining < quantity) {
                    if (remaining <= 0) {
                        return new Result(false, "<red>El stock diario de este craft se agotó. Vuelve mañana.</red>");
                    }
                    return new Result(false, "<red>Solo quedan <white>" + remaining
                            + "</white> unidades en el stock diario.</red>");
                }
            }
        }

        // Modo cobro: el coste del craft se paga (los requisitos siguen sin gastarse)
        if (craft.isChargeMode() && plugin.getConfig().getBoolean("economy.enabled", true)
                && craft.getCost() > 0 && !EconomyHook.has(player, craft.getCost())) {
            return new Result(false, "<red>Necesitas <white>" + EconomyHook.format(craft.getCost())
                    + "</white> para pagar el coste de este craft.</red>");
        }

        return Result.ok();
    }

    /** Intenta cobrar el coste del craft si está en modo {@code charge}. */
    public static boolean charge(ValhalaCraftPlugin plugin, Player player, CraftRecipe craft) {
        if (craft == null || player == null || !craft.isChargeMode()) {
            return true;
        }
        if (!plugin.getConfig().getBoolean("economy.enabled", true)) {
            return true;
        }
        double cost = craft.getCost();
        if (cost <= 0) {
            return true;
        }
        if (!EconomyHook.has(player, cost)) {
            return false;
        }
        return EconomyHook.withdraw(player, cost);
    }

    /** Líneas de lore con los requisitos del craft (para menús). */
    public static List<String> loreLines(ValhalaCraftPlugin plugin, CraftRecipe craft) {
        List<String> lines = new ArrayList<>();
        if (craft == null) {
            return lines;
        }
        CraftRequirements requirements = effective(plugin, craft);
        if (requirements.getPermission() != null) {
            lines.add("<gray>Permiso: <white>" + requirements.getPermission() + "</white>");
        }
        if (requirements.getMission() != null) {
            lines.add("<gray>Misión: <white>" + missionName(plugin, requirements.getMission())
                    + "</white>");
        }
        if (requirements.getLevel() > 0) {
            lines.add("<gray>Nivel: <white>" + requirements.getLevel() + "</white>");
        }
        for (CraftRequirements.RequiredItem item : requirements.getItems()) {
            lines.add("<gray>Llevar: <white>" + item.getAmount() + "x "
                    + pretty(item.getMaterial()) + "</white>");
        }
        double money = money(plugin, craft, requirements);
        if (money > 0) {
            lines.add("<gray>Dinero: <white>" + EconomyHook.format(money)
                    + "</white> <dark_gray>(solo comprobar)</dark_gray>");
        }
        if (craft.isChargeMode() && craft.getCost() > 0) {
            lines.add("<gray>Coste: <white>" + EconomyHook.format(craft.getCost())
                    + "</white> <dark_gray>(se cobra al craftear)</dark_gray>");
        }
        if (craft.getWorlds() != null && !craft.getWorlds().isEmpty()) {
            lines.add("<gray>Mundos: <white>" + String.join(", ", craft.getWorlds()) + "</white>");
        }
        if (craft.getDailyLimit() > 0) {
            lines.add("<gray>Límite diario: <white>" + craft.getDailyLimit() + "</white>");
        }
        if (craft.getStock() > 0) {
            lines.add("<gray>Stock diario: <white>" + craft.getStock() + "</white>");
        }
        return lines;
    }

    /** Requisitos efectivos aplicando la configuración global. */
    public static CraftRequirements effective(ValhalaCraftPlugin plugin, CraftRecipe craft) {
        CraftRequirements requirements = craft.getRequirements().copy();
        if (!plugin.getConfig().getBoolean("requirements.enabled", true)) {
            return new CraftRequirements();
        }

        if (!plugin.getConfig().getBoolean("requirements.money.enabled", true)) {
            requirements.setMoney(0);
        } else if (requirements.getMoney() <= 0) {
            requirements.setMoney(plugin.getConfig().getDouble("requirements.money.default", 0));
        }

        if (!plugin.getConfig().getBoolean("requirements.level.enabled", true)) {
            requirements.setLevel(0);
        } else if (requirements.getLevel() <= 0) {
            requirements.setLevel(plugin.getConfig().getInt("requirements.level.default", 0));
        }

        if (!plugin.getConfig().getBoolean("requirements.items.enabled", true)) {
            requirements.getItems().clear();
        }
        if (!plugin.getConfig().getBoolean("requirements.missions.enabled", true)) {
            requirements.setMission(null);
        } else if (requirements.getMission() == null) {
            String fallback = plugin.getConfig().getString("requirements.missions.default", "");
            if (fallback != null && !fallback.isBlank()) {
                requirements.setMission(fallback.trim().toLowerCase(Locale.ROOT));
            }
        }
        if (!plugin.getConfig().getBoolean("requirements.permission.enabled", true)) {
            requirements.setPermission(null);
        } else if (requirements.getPermission() == null) {
            String fallback = plugin.getConfig().getString("requirements.permission.default", "");
            if (fallback != null && !fallback.isBlank()) {
                requirements.setPermission(fallback.trim());
            }
        }
        return requirements;
    }

    /** Dinero que debe TENER el jugador (no se cobra). */
    public static double money(ValhalaCraftPlugin plugin, CraftRecipe craft,
                               CraftRequirements requirements) {
        if (!plugin.getConfig().getBoolean("economy.enabled", true)) {
            return 0;
        }
        if (requirements.getMoney() > 0) {
            return requirements.getMoney();
        }
        if (craft.isChargeMode()) {
            // En modo cobro el coste se paga aparte; aquí no se exige dos veces.
            return 0;
        }
        return Math.max(0, craft.getCost());
    }

    /** Texto legible del material requerido. */
    public static String pretty(String material) {
        if (material == null) {
            return "?";
        }
        if (material.contains(":") || material.startsWith("#")) {
            return material;
        }
        return material.toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    private static String missionName(ValhalaCraftPlugin plugin, String missionId) {
        var definition = plugin.getMissions() == null ? null : plugin.getMissions().getDefinition(missionId);
        return definition == null ? missionId : definition.getName();
    }

    public static int countItems(Player player, CraftRequirements.RequiredItem item) {
        ItemStack target = CraftRecipe.buildItem(item.getMaterial(), 1);
        if (target == null) {
            return item.getAmount();
        }
        if (CraftRecipe.tagOf(target) != null) {
            // Ítem con etiqueta: contar cualquier material de la etiqueta
            int total = 0;
            org.bukkit.Tag<Material> tag = CraftRecipe.tagOf(target);
            for (ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && tag != null && tag.isTagged(stack.getType())) {
                    total += stack.getAmount();
                }
            }
            return total;
        }
        int total = 0;
        for (ItemStack stack : player.getInventory().getStorageContents()) {
            if (stack != null && stack.isSimilar(target)) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    /** Material del ítem en formato legible. */
    public static String materialName(Material material) {
        return material == null ? "?" : material.name();
    }

    /**
     * Consume los ítems configurados como {@code consumable-items} del inventario
     * del jugador. Devuelve true si se pudieron consumir todos.
     */
    public static boolean consumeItems(ValhalaCraftPlugin plugin, Player player,
                                       CraftRecipe craft) {
        if (player == null || craft == null) {
            return true;
        }
        CraftRequirements requirements = craft.getRequirements();
        if (requirements.getConsumableItems().isEmpty()) {
            return true;
        }
        // Comprobar primero que tiene suficientes de cada ítem
        for (CraftRequirements.RequiredItem item : requirements.getConsumableItems()) {
            int have = countItems(player, item);
            if (have < item.getAmount()) {
                return false;
            }
        }
        // Consumir los ítems
        for (CraftRequirements.RequiredItem item : requirements.getConsumableItems()) {
            int needed = item.getAmount();
            ItemStack target = CraftRecipe.buildItem(item.getMaterial(), 1);
            if (target == null) {
                continue;
            }
            for (org.bukkit.inventory.ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack == null || stack.getType() == Material.AIR) {
                    continue;
                }
                if (stack.isSimilar(target) || (CraftRecipe.tagOf(target) != null
                        && CraftRecipe.tagOf(target).isTagged(stack.getType()))) {
                    int take = Math.min(stack.getAmount(), needed);
                    stack.setAmount(stack.getAmount() - take);
                    needed -= take;
                    if (needed <= 0) {
                        break;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Calcula el coste final del craft aplicando descuentos por permiso e
     * impuestos del servidor.
     *
     * @return un array con [costeParaJugador, impuestoServidor, porcentajeDescuento, porcentajeImpuesto]
     */
    public static double[] calculateFinalCost(ValhalaCraftPlugin plugin, Player player,
                                              CraftRecipe craft) {
        double baseCost = craft.getCost();
        double discountPct = 0;
        if (craft.getRequirements().getDiscountPermission() != null
                && !craft.getRequirements().getDiscountPermission().isBlank()
                && player.hasPermission(craft.getRequirements().getDiscountPermission())) {
            discountPct = craft.getRequirements().getDiscountPercentage();
        }
        double discountedCost = baseCost * (1 - discountPct / 100.0);

        CurrencyManager.TaxResult tax = plugin.getCurrencyManager().applyTax(discountedCost,
                craft.getRequirements().getDiscountPermission() != null
                        && plugin.getCurrencyManager() != null ? "vault" : "vault");

        return new double[] {
                tax.netAmount,      // coste para el jugador
                tax.taxAmount,      // impuesto para el servidor
                discountPct,        // porcentaje de descuento aplicado
                tax.taxPercentage   // porcentaje de impuesto
        };
    }

    /** Líneas de lore con descuento e impuesto (para menús). */
    public static List<String> loreLinesWithTax(ValhalaCraftPlugin plugin, Player player,
                                                CraftRecipe craft) {
        List<String> lines = loreLines(plugin, craft);
        if (craft.getCost() <= 0) {
            return lines;
        }
        double[] costs = calculateFinalCost(plugin, player, craft);
        double baseCost = craft.getCost();
        double playerCost = costs[0];
        double taxAmount = costs[1];
        double discountPct = costs[2];
        double taxPct = costs[3];

        if (discountPct > 0 && player.hasPermission(
                craft.getRequirements().getDiscountPermission())) {
            lines.add(themeColor(plugin, "discount") + "Descuento: &f-" + (int) discountPct + "%");
            lines.add(themeColor(plugin, "info") + "Coste base: &f"
                    + plugin.getCurrencyManager().format(baseCost, "vault"));
        }
        lines.add(themeColor(plugin, "info") + "Tu coste: &f"
                + plugin.getCurrencyManager().format(playerCost, "vault"));
        if (taxAmount > 0) {
            lines.add(themeColor(plugin, "warning") + "Impuesto servidor: &f"
                    + plugin.getCurrencyManager().format(taxAmount, "vault")
                    + " &7(" + (int) taxPct + "%)");
        }
        return lines;
    }

    private static String themeColor(ValhalaCraftPlugin plugin, String key) {
        switch (key) {
            case "discount": return "&a";
            case "info": return "&7";
            case "warning": return "&e";
            default: return "&7";
        }
    }
}
