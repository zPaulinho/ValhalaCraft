package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registro de manejadores de tipos de receta. Permite obtener el
 * {@link CraftTypeHandler} adecuado para cada tipo de receta y registrar
 * manejadores personalizados.
 */
public final class CraftTypeHandlerRegistry {

    private static final Map<String, CraftTypeHandler> HANDLERS = new HashMap<>();

    static {
        register(new ShapedHandler());
        register(new ShapelessHandler());
        register(new FurnaceHandler());
        register(new SmithingHandler());
        register(new GrindstoneHandler());
        register(new BrewingHandler());
    }

    private CraftTypeHandlerRegistry() {
    }

    private static void register(CraftTypeHandler handler) {
        HANDLERS.put(handler.getTypeName().toLowerCase(Locale.ROOT), handler);
        for (String alias : handler.getAliases()) {
            HANDLERS.put(alias.toLowerCase(Locale.ROOT), handler);
        }
    }

    /**
     * Obtiene el manejador para un tipo de receta.
     *
     * @param type nombre del tipo (ej. "furnace", "ahumador", "smithing_trim")
     * @return el manejador, o {@code null} si no se encuentra (se usará shaped por defecto)
     */
    public static CraftTypeHandler get(String type) {
        if (type == null) {
            return HANDLERS.get("shaped");
        }
        String normalized = type.toLowerCase(Locale.ROOT).trim()
                .replace(' ', '_').replace('-', '_');
        return HANDLERS.getOrDefault(normalized, HANDLERS.get("shaped"));
    }

    /**
     * Obtiene el manejador para un objeto {@link CraftRecipe}.
     */
    public static CraftTypeHandler get(CraftRecipe recipe) {
        return get(recipe == null ? null : recipe.getType());
    }

    /**
     * Lista todos los nombres de tipo registrados.
     */
    public static List<String> getRegisteredTypes() {
        return new ArrayList<>(HANDLERS.keySet());
    }

    /**
     * Registra un manejador personalizado (para extensiones o plugins externos).
     */
    public static void registerHandler(CraftTypeHandler handler) {
        register(handler);
    }
}
