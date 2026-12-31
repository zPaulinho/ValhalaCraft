package com.valhala.craft.integration;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Puente con Vault para cobrar el coste de un craft.
 *
 * <p>Usa reflexión para que el plugin funcione aunque Vault no esté
 * instalado.</p>
 */
public final class EconomyHook {

    private static Boolean available;
    private static Object economy;
    private static Method hasMethod;
    private static Method withdrawMethod;
    private static Method depositMethod;
    private static Method formatMethod;

    private EconomyHook() {
    }

    public static boolean isAvailable() {
        if (available != null) {
            return available;
        }
        try {
            if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
                available = false;
                return false;
            }
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            Object registration = Bukkit.getServicesManager().getRegistration(economyClass);
            if (registration == null) {
                available = false;
                return false;
            }
            economy = registration.getClass().getMethod("getProvider").invoke(registration);
            if (economy == null) {
                available = false;
                return false;
            }
            hasMethod = economy.getClass().getMethod("has", OfflinePlayer.class, double.class);
            withdrawMethod = economy.getClass().getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            try {
                depositMethod = economy.getClass().getMethod("depositPlayer", OfflinePlayer.class, double.class);
            } catch (NoSuchMethodException ignored) {
                depositMethod = null;
            }
            try {
                formatMethod = economy.getClass().getMethod("format", double.class);
            } catch (NoSuchMethodException ignored) {
                formatMethod = null;
            }
            available = true;
        } catch (Throwable ignored) {
            available = false;
        }
        return available;
    }

    /** ¿El jugador tiene al menos {@code amount}? */
    public static boolean has(Player player, double amount) {
        if (!isAvailable() || amount <= 0) {
            return true;
        }
        try {
            return (boolean) hasMethod.invoke(economy, player, amount);
        } catch (Throwable ignored) {
            return true;
        }
    }

    /** Cobra {@code amount}. Devuelve {@code false} si no se pudo cobrar. */
    public static boolean withdraw(Player player, double amount) {
        if (!isAvailable() || amount <= 0) {
            return true;
        }
        try {
            Object response = withdrawMethod.invoke(economy, player, amount);
            if (response == null) {
                return false;
            }
            return (boolean) response.getClass().getMethod("transactionSuccess").invoke(response);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Ingresa {@code amount}. Devuelve {@code false} si no se pudo ingresar. */
    public static boolean deposit(Player player, double amount) {
        if (!isAvailable() || amount <= 0 || depositMethod == null) {
            return false;
        }
        try {
            Object response = depositMethod.invoke(economy, player, amount);
            if (response == null) {
                return false;
            }
            return (boolean) response.getClass().getMethod("transactionSuccess").invoke(response);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Formatea el dinero con el plugin de economía. */
    public static String format(double amount) {
        if (!isAvailable()) {
            return String.format(Locale.US, "%.2f", amount);
        }
        try {
            if (formatMethod != null) {
                return String.valueOf(formatMethod.invoke(economy, amount));
            }
        } catch (Throwable ignored) {
            // usa el formato por defecto
        }
        return String.format(Locale.US, "%.2f", amount);
    }
}
