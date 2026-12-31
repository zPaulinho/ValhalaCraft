package com.valhala.craft.compat;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

/**
 * Registra listeners que solo existen en ciertas versiones de Paper,
 * usando reflexión para no depender de clases que no estén presentes.
 *
 * <ul>
 *   <li>{@code PlayerInsertLecternBookEvent} (Paper 1.20.5+)</li>
 *   <li>{@code CrafterCraftEvent} (Paper 1.21+)</li>
 * </ul>
 *
 * <p>Si la clase de evento no existe en la versión en ejecución, ese listener
 * simplemente no se registra y el plugin sigue funcionando sin esa función.</p>
 */
public final class VersionCompat {

    private VersionCompat() {
    }

    /**
     * Registra los listeners específicos de versión. Se llama desde
     * {@link ValhalaCraftPlugin#onEnable()}.
     */
    public static void register(ValhalaCraftPlugin plugin) {
        registerLectern(plugin);
        registerCrafter(plugin);
    }

    /** Registra el listener de lectern si Paper lo tiene. */
    private static void registerLectern(ValhalaCraftPlugin plugin) {
        try {
            Class<?> clazz = Class.forName("io.papermc.paper.event.player.PlayerInsertLecternBookEvent");
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass = (Class<? extends Event>) clazz;
            Listener listener = new LecternCompatListener(plugin);
            Plugin pl = plugin;
            plugin.getServer().getPluginManager().registerEvent(
                    eventClass, listener, EventPriority.NORMAL,
                    (l, e) -> ((LecternCompatListener) l).onLectern(e), pl);
        } catch (Throwable ignored) {
            // PlayerInsertLecternBookEvent no existe en esta versión
        }
    }

    /** Registra el listener del bloque crafter si Paper lo tiene. */
    private static void registerCrafter(ValhalaCraftPlugin plugin) {
        try {
            Class<?> clazz = Class.forName("org.bukkit.event.block.CrafterCraftEvent");
            @SuppressWarnings("unchecked")
            Class<? extends Event> eventClass = (Class<? extends Event>) clazz;
            Listener listener = new CrafterCompatListener(plugin);
            Plugin pl = plugin;
            plugin.getServer().getPluginManager().registerEvent(
                    eventClass, listener, EventPriority.NORMAL,
                    (l, e) -> ((CrafterCompatListener) l).onCrafter(e), pl);
        } catch (Throwable ignored) {
            // CrafterCraftEvent no existe en esta versión
        }
    }
}
