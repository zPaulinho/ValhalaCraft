package com.valhala.craft.util;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Sonidos de respuesta para dar feedback al jugador. */
public final class Feedback {

    private Feedback() {
    }

    public static void success(CommandSender sender) {
        play(sender, "entity.experience_orb.pickup", 0.6f, 1.4f);
    }

    public static void error(CommandSender sender) {
        play(sender, "entity.villager.no", 0.7f, 0.9f);
    }

    public static void click(CommandSender sender) {
        play(sender, "ui.button.click", 0.5f, 1.2f);
    }

    public static void page(CommandSender sender) {
        play(sender, "item.book.page_turn", 0.7f, 1.2f);
    }

    private static void play(CommandSender sender, String key, float volume, float pitch) {
        if (sender instanceof Player player) {
            player.playSound(player.getLocation(), key, volume, pitch);
        }
    }
}
