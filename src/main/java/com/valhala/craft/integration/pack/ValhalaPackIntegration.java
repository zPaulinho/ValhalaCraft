package com.valhala.craft.integration.pack;

import com.valhala.craft.ValhalaCraftPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * Integración con ValhalaPack.
 *
 * <p>Permite verificar si un jugador tiene el resource pack necesario para
 * ver ítems personalizados en los crafts. ValhalaPack gestiona resource packs
 * por versión de cliente y servidor desde Velocity.</p>
 */
public class ValhalaPackIntegration {

    private final ValhalaCraftPlugin plugin;
    private boolean enabled = false;
    private boolean requireResourcePack = false;

    public ValhalaPackIntegration(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void enable() {
        if (plugin.getServer().getPluginManager().getPlugin("ValhalaPack") == null) {
            plugin.logInfo("ValhalaPack no encontrado: integración de resource pack desactivada.");
            return;
        }
        enabled = true;
        requireResourcePack = plugin.getConfig().getBoolean("pack.require-resource-pack", false);
        plugin.logInfo("ValhalaPack integrado: requiere-pack=" + requireResourcePack);
    }

    public void disable() {
        enabled = false;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isRequireResourcePack() {
        return requireResourcePack && enabled;
    }

    /**
     * Verifica si un jugador tiene el resource pack necesario.
     * Como ValhalaPack gestiona los packs desde Velocity, aquí solo verificamos
     * si el plugin está activo y si el jugador tiene los datos de pack cargados.
     */
    public boolean hasResourcePack(Player player) {
        if (!requireResourcePack) {
            return true;
        }
        // Verificar si el jugador tiene datos de resource pack cargados
        // (ValhalaPack desde Velocity puede establecer metadatos en el jugador)
        var metadata = player.getMetadata("valhala:pack");
        return !metadata.isEmpty();
    }

    /** Notifica a un jugador que necesita instalar un resource pack. */
    public void notifyMissingPack(Player player) {
        if (player != null) {
            player.sendMessage(plugin.prefix().append(Component.text(
                    " Se requiere un resource pack para ver algunos ítems. Contacta con el administrador.")));
        }
    }
}
