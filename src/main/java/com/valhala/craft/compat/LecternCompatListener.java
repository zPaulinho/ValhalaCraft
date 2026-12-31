package com.valhala.craft.compat;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.event.Listener;

import java.lang.reflect.Method;

/**
 * Listener para {@code PlayerInsertLecternBookEvent} (Paper 1.20.5+).
 * Usa reflexión para no depender de la clase en tiempo de compilación.
 * Se registra dinámicamente desde {@link VersionCompat}.
 */
public final class LecternCompatListener implements Listener {

    private final ValhalaCraftPlugin plugin;

    public LecternCompatListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void onLectern(Object event) {
        try {
            Method getPlayer = event.getClass().getMethod("getPlayer");
            Method getBook = event.getClass().getMethod("getBook");
            Object playerObj = getPlayer.invoke(event);
            Object book = getBook.invoke(event);
            org.bukkit.entity.Player player = (org.bukkit.entity.Player) playerObj;
            String target;
            if (book == null) {
                target = "BOOK";
            } else {
                Method getType = book.getClass().getMethod("getType");
                Object type = getType.invoke(book);
                target = type == null ? "BOOK" : type.toString();
            }
            plugin.getMissions().track(player, "lectern", target, 1);
        } catch (Throwable ignored) {
            // Error accediendo al evento de lectern
        }
    }
}
