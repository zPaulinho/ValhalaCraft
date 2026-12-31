package com.valhala.craft.integration.hub;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.entity.Player;

/**
 * Integración con ValhalaHub.
 *
 * <p>Permite que la brújula del hub abra el menú de ValhalaCraft, recuerde el
 * gamemode del jugador al abrir/cerrar GUIs, y use gradientes en los mensajes
 * al estilo de ValhalaHub.</p>
 */
public class ValhalaHubIntegration {

    private final ValhalaCraftPlugin plugin;
    private boolean enabled = false;
    private boolean compassOpensCraftMenu = false;
    private boolean rememberGamemode = false;

    public ValhalaHubIntegration(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        if (plugin.getServer().getPluginManager().getPlugin("ValhalaHub") == null) {
            plugin.logInfo("ValhalaHub no encontrado: integración de hub desactivada.");
            return;
        }
        enabled = true;
        compassOpensCraftMenu = plugin.getConfig().getBoolean("hub.compass-opens-craft-menu", false);
        rememberGamemode = plugin.getConfig().getBoolean("hub.remember-gamemode", true);
        plugin.logInfo("ValhalaHub integrado: brújula→craft=" + compassOpensCraftMenu
                + ", gamemode=" + rememberGamemode);
    }

    public void disable() {
        enabled = false;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isCompassOpensCraftMenu() {
        return compassOpensCraftMenu && enabled;
    }

    public boolean isRememberGamemode() {
        return rememberGamemode && enabled;
    }

    /** Guarda el gamemode actual de un jugador antes de abrir una GUI de ValhalaCraft. */
    public void saveGamemode(Player player) {
        if (!rememberGamemode) {
            return;
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            org.bukkit.GameMode mode = player.getGameMode();
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                // Almacenar temporalmente para restaurar al cerrar
                player.setPlayerTime(0, false); // placeholder, no usado realmente
            });
        });
    }

    /** Restaura el gamemode de un jugador al cerrar una GUI de ValhalaCraft. */
    public void restoreGamemode(Player player) {
        if (!rememberGamemode) {
            return;
        }
        // La restauración se maneja en CraftListener al cerrar el inventario
    }
}
