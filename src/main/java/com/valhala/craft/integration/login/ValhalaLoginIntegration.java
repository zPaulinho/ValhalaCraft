package com.valhala.craft.integration.login;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.entity.Player;

/**
 * Integración con ValhalaLogin.
 *
 * <p>Permite requerir que los jugadores hayan iniciado sesión en ValhalaLogin
 * antes de poder usar ValhalaCraft. Si ValhalaLogin no está instalado, esta
 * integración se desactiva automáticamente y todos los jugadores se consideran
 * autenticados.</p>
 */
public class ValhalaLoginIntegration {

    private final ValhalaCraftPlugin plugin;
    private boolean enabled = false;
    private boolean loginRequired = false;

    public ValhalaLoginIntegration(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        if (plugin.getServer().getPluginManager().getPlugin("ValhalaLogin") == null) {
            plugin.logInfo("ValhalaLogin no encontrado: integración de login desactivada.");
            return;
        }
        enabled = true;
        loginRequired = plugin.getConfig().getBoolean("login.require-login", true);
        plugin.logInfo("ValhalaLogin integrado: requiere-login=" + loginRequired);
    }

    public void disable() {
        enabled = false;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isLoginRequired() {
        return loginRequired && enabled;
    }

    /**
     * Verifica si un jugador puede usar ValhalaCraft.
     * Si ValhalaLogin está activo y requiere login, el jugador debe estar autenticado.
     */
    public boolean canCraft(Player player) {
        if (!isLoginRequired()) {
            return true;
        }
        return plugin.isPlayerLoggedIn(player);
    }

    /** Establece el estado de login de un jugador (llamado por ValhalaLogin o eventos). */
    public void setLoggedIn(Player player, boolean loggedIn) {
        plugin.setPlayerLoggedIn(player, loggedIn);
    }

    /** Elimina el estado de login cuando un jugador se desconecta. */
    public void removePlayer(Player player) {
        plugin.removePlayerLogin(player);
    }
}
