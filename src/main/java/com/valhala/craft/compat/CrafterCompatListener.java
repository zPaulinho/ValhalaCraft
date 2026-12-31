package com.valhala.craft.compat;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import org.bukkit.NamespacedKey;
import org.bukkit.event.Listener;

import java.lang.reflect.Method;

/**
 * Listener para {@code CrafterCraftEvent} (Paper 1.21+).
 * Usa reflexión para no depender de la clase en tiempo de compilación.
 * Se registra dinámicamente desde {@link VersionCompat}.
 */
public final class CrafterCompatListener implements Listener {

    private final ValhalaCraftPlugin plugin;

    public CrafterCompatListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    public void onCrafter(Object event) {
        try {
            // Obtener la receta (puede ser Recipe o NamespacedKey según versión)
            Object recipeObj = invoke(event, "getRecipe");
            String craftId = null;
            if (recipeObj instanceof org.bukkit.inventory.Recipe recipe) {
                if (recipe instanceof org.bukkit.Keyed keyed) {
                    NamespacedKey key = keyed.getKey();
                    if (key != null && key.getNamespace().equalsIgnoreCase(plugin.getName())) {
                        craftId = key.getKey();
                    }
                }
            } else if (recipeObj instanceof NamespacedKey key) {
                if (key.getNamespace().equalsIgnoreCase(plugin.getName())) {
                    craftId = key.getKey();
                }
            }
            if (craftId == null) {
                return;
            }

            CraftRecipe craft = plugin.getCraftManager().getCraft(craftId);
            if (craft == null) {
                return;
            }

            // Obtener el resultado
            Object resultObj = invoke(event, "getResult");
            int amount = 1;
            if (resultObj instanceof org.bukkit.inventory.ItemStack result) {
                amount = Math.max(1, result.getAmount());
            }

            // Estadísticas
            plugin.getStats().record(null, craft, amount);
        } catch (Throwable ignored) {
            // Error accediendo al evento de crafter
        }
    }

    @SuppressWarnings("unchecked")
    private static Object invoke(Object target, String methodName) throws Exception {
        Method method = target.getClass().getMethod(methodName);
        return method.invoke(target);
    }
}
