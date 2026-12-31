package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Tablas de clasificación globales de ValhalaCraft.
 *
 * <p>Genera rankings de jugadores por crafts realizados, dinero gastado en
 * crafts, misiones completadas, etc. Los datos se leen de {@link CraftStats}
 * y {@link MissionManager} en tiempo real (no requiere base de datos externa).</p>
 */
public class StatsLeaderboard {

    private final ValhalaCraftPlugin plugin;

    public StatsLeaderboard(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Ranking de jugadores por número total de crafts realizados.
     *
     * @param limit número máximo de entradas
     * @return lista de pares (jugador, cantidad) ordenada descendente
     */
    public List<Entry> topCrafters(int limit) {
        CraftStats stats = plugin.getStats();
        if (stats == null) {
            return List.of();
        }
        Map<String, Integer> totals = new HashMap<>();
        for (CraftRecipe recipe : plugin.getCraftManager().getCrafts().values()) {
            String id = recipe.getId();
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                int count = stats.playerCraftCount(player, id);
                if (count > 0) {
                    totals.merge(player.getName(), count, Integer::sum);
                }
            }
        }
        return totals.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new Entry(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /**
     * Ranking de jugadores por dinero gastado en crafts (Vault).
     *
     * @param limit número máximo de entradas
     * @return lista de pares (jugador, dinero gastado) ordenada descendente
     */
    public List<Entry> topSpenders(int limit) {
        CraftStats stats = plugin.getStats();
        if (stats == null) {
            return List.of();
        }
        Map<String, Double> totals = new HashMap<>();
        for (CraftRecipe recipe : plugin.getCraftManager().getCrafts().values()) {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                double spent = stats.playerMoneySpent(player, recipe.getId());
                if (spent > 0) {
                    totals.merge(player.getName(), spent, Double::sum);
                }
            }
        }
        return totals.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new Entry(e.getKey(), e.getValue().intValue()))
                .collect(Collectors.toList());
    }

    /**
     * Ranking de jugadores por misiones completadas.
     *
     * @param limit número máximo de entradas
     * @return lista de pares (jugador, misiones completadas) ordenada descendente
     */
    public List<Entry> topMissionCompleters(int limit) {
        Map<String, Integer> totals = new HashMap<>();
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            int count = plugin.getMissions().completedCount(player);
            if (count > 0) {
                totals.put(player.getName(), count);
            }
        }
        return totals.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(limit)
                .map(e -> new Entry(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }

    /** Entrada de una tabla de clasificación. */
    public static class Entry {
        public final String player;
        public final int value;

        public Entry(String player, int value) {
            this.player = player;
            this.value = value;
        }
    }
}
