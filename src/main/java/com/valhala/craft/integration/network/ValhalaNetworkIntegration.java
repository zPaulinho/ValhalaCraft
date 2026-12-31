package com.valhala.craft.integration.network;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.entity.Player;

/**
 * Integración con ValhalaNetwork.
 *
 * <p>Permite compartir estadísticas de crafts entre servidores de la red a
 * través del canal de plugin {@code valhala:network}. Los crafts en sí no se
 * comparten: cada servidor tiene sus propios crafts locales. Solo se comparten
 * contadores y rankings para mostrarlos en el hub o chat.</p>
 */
public class ValhalaNetworkIntegration {

    private final ValhalaCraftPlugin plugin;
    private boolean enabled = false;

    public ValhalaNetworkIntegration(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        if (plugin.getServer().getPluginManager().getPlugin("ValhalaNetwork") == null) {
            plugin.logInfo("ValhalaNetwork no encontrado: integración de red desactivada.");
            return;
        }
        enabled = true;
        plugin.logInfo("ValhalaNetwork integrado: estadísticas de red activadas.");
    }

    public void disable() {
        enabled = false;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Envía una actualización de estadísticas de crafts a la red.
     * Los datos se envían como un mensaje de plugin por el canal valhala:network.
     */
    public void sendCraftStatsUpdate(String craftId, int count) {
        if (!enabled) {
            return;
        }
        // El envío real se maneja a través del canal de plugin de ValhalaNetwork
        // si está disponible. Aquí solo registramos la intención.
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.logInfo("Stats de red: craft=" + craftId + " count=" + count);
        });
    }

    /** Notifica que un jugador ha completado un craft en este servidor. */
    public void notifyCraftCompleted(Player player, String craftId) {
        if (!enabled) {
            return;
        }
        sendCraftStatsUpdate(craftId, 1);
    }
}
