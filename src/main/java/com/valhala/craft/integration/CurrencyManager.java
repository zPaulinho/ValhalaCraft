package com.valhala.craft.integration;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/**
 * Gestor de múltiples monedas para ValhalaCraft.
 *
 * <p>Soporta Vault como moneda principal y monedas personalizadas
 * configuradas en {@code config.yml} bajo la sección {@code currencies}.
 * Cada moneda tiene un nombre, un símbolo y un multiplicador para convertir
 * entre monedas si es necesario.</p>
 *
 * <pre>
 * currencies:
 *   vault:
 *     enabled: true
 *     symbol: "$"
 *   emeralds:
 *     enabled: true
 *     symbol: "💎"
 *     item: EMERALD
 *     amount-per-unit: 1
 * </pre>
 */
public final class CurrencyManager {

    private final ValhalaCraftPlugin plugin;
    private final Map<String, Currency> currencies = new HashMap<>();

    private CurrencyManager(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public static CurrencyManager load(ValhalaCraftPlugin plugin) {
        CurrencyManager manager = new CurrencyManager(plugin);
        var config = plugin.getConfig();

        // Vault siempre disponible como moneda por defecto
        Currency vault = new Currency("vault", "$", "vault", true);
        manager.currencies.put("vault", vault);

        var currenciesSection = config.getConfigurationSection("currencies");
        if (currenciesSection != null) {
            for (String id : currenciesSection.getKeys(false)) {
                var section = currenciesSection.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                String symbol = section.getString("symbol", "$");
                String type = section.getString("type", "vault");
                String item = section.getString("item", null);
                int amountPerUnit = Math.max(1, section.getInt("amount-per-unit", 1));
                boolean enabled = section.getBoolean("enabled", true);
                Currency currency = new Currency(id, symbol, type, enabled);
                currency.item = item;
                currency.amountPerUnit = amountPerUnit;
                manager.currencies.put(id.toLowerCase(Locale.ROOT), currency);
            }
        }
        return manager;
    }

    public Map<String, Currency> getCurrencies() {
        return Map.copyOf(currencies);
    }

    public Currency getCurrency(String id) {
        return currencies.get(id.toLowerCase(Locale.ROOT));
    }

    public String getDefaultCurrencyId() {
        return "vault";
    }

    /** Comprueba si el jugador tiene al menos la cantidad indicada en la moneda dada. */
    public boolean has(Player player, String currencyId, double amount) {
        if (amount <= 0) {
            return true;
        }
        Currency currency = getCurrency(currencyId);
        if (currency == null || !currency.enabled) {
            return false;
        }
        if ("vault".equals(currency.type)) {
            return EconomyHook.has(player, amount);
        }
        // Monedas basadas en ítems: contar en el inventario
        if (currency.item != null) {
            int total = 0;
            for (org.bukkit.inventory.ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.getType().name().equalsIgnoreCase(currency.item)) {
                    total += stack.getAmount();
                }
            }
            return total >= (int) Math.ceil(amount * currency.amountPerUnit);
        }
        return false;
    }

    /** Cobra la cantidad indicada en la moneda dada. Devuelve true si se pudo cobrar. */
    public boolean withdraw(Player player, String currencyId, double amount) {
        if (amount <= 0) {
            return true;
        }
        Currency currency = getCurrency(currencyId);
        if (currency == null || !currency.enabled) {
            return false;
        }
        if ("vault".equals(currency.type)) {
            return EconomyHook.withdraw(player, amount);
        }
        if (currency.item != null) {
            int needed = (int) Math.ceil(amount * currency.amountPerUnit);
            int removed = 0;
            for (org.bukkit.inventory.ItemStack stack : player.getInventory().getStorageContents()) {
                if (stack != null && stack.getType().name().equalsIgnoreCase(currency.item)) {
                    int take = Math.min(stack.getAmount(), needed - removed);
                    stack.setAmount(stack.getAmount() - take);
                    removed += take;
                    if (removed >= needed) {
                        break;
                    }
                }
            }
            return removed >= needed;
        }
        return false;
    }

    /** Formatea una cantidad con el símbolo de la moneda. */
    public String format(double amount, String currencyId) {
        Currency currency = getCurrency(currencyId);
        if (currency == null) {
            return String.format(java.util.Locale.US, "%.2f", amount);
        }
        if ("vault".equals(currency.type) && EconomyHook.isAvailable()) {
            return EconomyHook.format(amount);
        }
        return currency.symbol + String.format(java.util.Locale.US, "%.2f", amount);
    }

    /** Aplica un impuesto/comisión y devuelve la cantidad neta para el jugador
     *  y la cantidad del impuesto para el servidor. */
    public TaxResult applyTax(double amount, String currencyId) {
        var config = plugin.getConfig();
        double taxPercentage = Math.max(0, Math.min(100,
                config.getDouble("economy.tax-percentage", 0)));
        double taxAmount = amount * (taxPercentage / 100.0);
        double netAmount = amount - taxAmount;
        return new TaxResult(netAmount, taxAmount, taxPercentage);
    }

    /** Configuración de una moneda. */
    public static class Currency {
        public final String id;
        public final String symbol;
        public final String type; // "vault" o "item"
        public boolean enabled;
        public String item;
        public int amountPerUnit;

        public Currency(String id, String symbol, String type, boolean enabled) {
            this.id = id;
            this.symbol = symbol;
            this.type = type;
            this.enabled = enabled;
        }
    }

    /** Resultado de aplicar impuestos. */
    public static class TaxResult {
        public final double netAmount;
        public final double taxAmount;
        public final double taxPercentage;

        public TaxResult(double netAmount, double taxAmount, double taxPercentage) {
            this.netAmount = netAmount;
            this.taxAmount = taxAmount;
            this.taxPercentage = taxPercentage;
        }
    }
}
