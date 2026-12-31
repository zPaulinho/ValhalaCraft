package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Barra de progreso mini (tipo {@code |||||||}) que se muestra en la actionbar,
 * encima de la barra del inventario, mientras el jugador avanza misiones.
 *
 * <p>Muestra la última misión en la que el jugador ganó progreso; si ya la
 * completó o no hay ninguna activa, muestra la misión en curso con mayor
 * porcentaje o, si no hay, la primera misión disponible.</p>
 */
public class MissionHud {

    private final ValhalaCraftPlugin plugin;
    private final Map<UUID, String> lastWorked = new HashMap<>();
    private final Map<UUID, Long> holdUntil = new HashMap<>();
    private final Map<UUID, Long> lastSent = new HashMap<>();

    public MissionHud(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    /** Recuerda la última misión trabajada y refresca la barra (con límite). */
    public void onProgress(Player player, String missionId) {
        if (player == null || missionId == null) {
            return;
        }
        lastWorked.put(player.getUniqueId(), missionId.toLowerCase(java.util.Locale.ROOT));
        long now = System.currentTimeMillis();
        Long sent = lastSent.get(player.getUniqueId());
        if (sent != null && now - sent < 300) {
            return;
        }
        update(player, false);
    }

    /** Oculta temporalmente la barra para no tapar otro aviso en la actionbar. */
    public void suppress(Player player, long millis) {
        if (player == null) {
            return;
        }
        holdUntil.put(player.getUniqueId(), System.currentTimeMillis() + millis);
    }

    public boolean isSuppressed(Player player) {
        Long until = holdUntil.get(player.getUniqueId());
        return until != null && System.currentTimeMillis() < until;
    }

    /** Muestra la barra llena al completar una misión durante unos segundos. */
    public void announceComplete(Player player, String label) {
        if (player == null || !plugin.getConfig().getBoolean("missions.hud.enabled", true)) {
            return;
        }
        MissionManager missions = plugin.getMissions();
        if (missions == null || missions.isHudHidden(player)) {
            return;
        }
        int bars = barCount();
        String full = "<green>" + "|".repeat(bars) + "</green>";
        player.sendActionBar(Text.deserialize(full + " <green><bold>¡Misión completada!</bold></green> <white>"
                + label + "</white>"));
        lastSent.put(player.getUniqueId(), System.currentTimeMillis());
        suppress(player, 3000);
    }

    /** Refresca la barra del jugador. */
    public void update(Player player, boolean force) {
        if (player == null || !player.isOnline()) {
            return;
        }
        if (!plugin.getConfig().getBoolean("missions.hud.enabled", true)) {
            return;
        }
        MissionManager missions = plugin.getMissions();
        if (missions == null || !missions.isEnabled() || !missions.hasAnyTrackable()
                || missions.isHudHidden(player)) {
            return;
        }
        if (isSuppressed(player)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long sent = lastSent.get(player.getUniqueId());
        if (!force && sent != null && now - sent < 300) {
            return;
        }

        MissionManager.MissionDefinition definition = choose(player, missions);
        if (definition == null) {
            return;
        }

        int goal = Math.max(1, definition.getAmount());
        int current = Math.max(0, Math.min(missions.getProgress(player, definition.getId()), goal));
        String bar = bar(missions, player, definition);
        String line = bar + " <white>" + definition.getName() + "</white>"
                + " <gray>" + current + "/" + goal + "</gray>";
        player.sendActionBar(Text.deserialize(line));
        lastSent.put(player.getUniqueId(), now);
    }

    /** Barra MiniMessage de la misión indicada, con palos verdes y grises. */
    public String bar(MissionManager missions, Player player, MissionManager.MissionDefinition definition) {
        int bars = barCount();
        int goal = Math.max(1, definition.getAmount());
        int current = Math.max(0, Math.min(missions.getProgress(player, definition.getId()), goal));
        int filled = (int) Math.round(bars * (double) current / goal);
        filled = Math.max(0, Math.min(bars, filled));
        if (current > 0 && filled == 0) {
            filled = 1;
        }
        return "<green>" + "|".repeat(filled) + "</green>"
                + "<dark_gray>" + "|".repeat(bars - filled) + "</dark_gray>";
    }

    /** Misión que se está mostrando en el HUD del jugador (o {@code null}). */
    public MissionManager.MissionDefinition currentMission(Player player) {
        if (player == null || !player.isOnline()) {
            return null;
        }
        MissionManager missions = plugin.getMissions();
        if (missions == null || !missions.isEnabled() || !missions.hasAnyTrackable()) {
            return null;
        }
        return choose(player, missions);
    }

    /** Porcentaje de avance de una misión (0-100). */
    public int percent(MissionManager missions, Player player, MissionManager.MissionDefinition definition) {
        int goal = Math.max(1, definition.getAmount());
        int current = Math.max(0, Math.min(missions.getProgress(player, definition.getId()), goal));
        return (int) Math.round(100.0 * current / goal);
    }

    /** Borra la actionbar del HUD (por ejemplo al ocultarlo). */
    public void clear(Player player) {
        if (player != null && player.isOnline()) {
            player.sendActionBar(Component.empty());
            lastSent.remove(player.getUniqueId());
        }
    }

    private MissionManager.MissionDefinition choose(Player player, MissionManager missions) {
        UUID uuid = player.getUniqueId();

        // 1. La última misión en la que se ganó progreso, si sigue activa.
        String last = lastWorked.get(uuid);
        MissionManager.MissionDefinition lastDef = last == null ? null : missions.getDefinition(last);
        if (isCandidate(player, missions, lastDef)) {
            return lastDef;
        }

        // 2. La misión en curso con mayor porcentaje de avance.
        MissionManager.MissionDefinition best = null;
        double bestRatio = -1;
        for (MissionManager.MissionDefinition definition : missions.getDefinitions().values()) {
            if (!isCandidate(player, missions, definition)) {
                continue;
            }
            int progress = missions.getProgress(player, definition.getId());
            if (progress <= 0) {
                continue;
            }
            double ratio = (double) Math.min(progress, definition.getAmount())
                    / Math.max(1, definition.getAmount());
            if (ratio > bestRatio) {
                bestRatio = ratio;
                best = definition;
            }
        }
        if (best != null) {
            return best;
        }

        // 3. Si no hay progreso, la primera misión disponible (configurable).
        if (!plugin.getConfig().getBoolean("missions.hud.show-when-idle", true)) {
            return null;
        }
        for (MissionManager.MissionDefinition definition : missions.getDefinitions().values()) {
            if (isCandidate(player, missions, definition)) {
                return definition;
            }
        }
        return null;
    }

    private boolean isCandidate(Player player, MissionManager missions,
                                MissionManager.MissionDefinition definition) {
        if (definition == null) {
            return false;
        }
        if ("manual".equalsIgnoreCase(definition.getType())) {
            return false;
        }
        if (missions.isCompleted(player, definition.getId())) {
            return false;
        }
        if (!missions.canStart(player, definition.getId())) {
            return false;
        }
        // Solo se muestran misiones que el jugador ha iniciado manualmente.
        if (!missions.isStarted(player, definition.getId())) {
            return false;
        }
        return !definition.isHidden() || missions.getProgress(player, definition.getId()) > 0;
    }

    private int barCount() {
        return Math.max(5, Math.min(50, plugin.getConfig().getInt("missions.hud.bars", 20)));
    }

    /** Limpia los datos temporales de un jugador que sale del servidor. */
    public void forget(UUID uuid) {
        lastWorked.remove(uuid);
        holdUntil.remove(uuid);
        lastSent.remove(uuid);
    }
}
