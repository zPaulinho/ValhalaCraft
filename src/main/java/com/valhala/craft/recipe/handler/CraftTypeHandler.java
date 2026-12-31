package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.ItemResult;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;

import java.util.List;
import java.util.Map;

/**
 * Manejador para un tipo específico de receta de crafteo.
 *
 * <p>Cada tipo de receta (shaped, furnace, smithing, etc.) tiene su propio
 * manejador que se encarga de validar, cargar ingredientes, guardar ingredientes
 * y construir la receta de Bukkit. Esto permite añadir nuevos tipos de receta
 * sin modificar la clase {@link CraftRecipe}.</p>
 */
public interface CraftTypeHandler {

    /** Nombre del tipo de receta (ej. "shaped", "furnace", "smithing"). */
    String getTypeName();

    /** Aliases en español o inglés reconocidos para este tipo. */
    default List<String> getAliases() {
        return List.of();
    }

    /**
     * Valida que la receta tenga todos los campos obligatorios para este tipo.
     *
     * @return {@code null} si es válida, o el mensaje de error.
     */
    String validate(CraftRecipe recipe);

    /**
     * Carga los ingredientes específicos de este tipo desde un mapa YAML.
     */
    void loadIngredients(CraftRecipe recipe, Map<String, Object> data);

    /**
     * Serializa los ingredientes específicos de este tipo a un mapa YAML,
     * añadiendo las entradas al mapa proporcionado.
     */
    void saveIngredients(CraftRecipe recipe, Map<String, Object> data);

    /**
     * Construye la receta de Bukkit a partir de este craft.
     */
    Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key);

    /**
     * Crea una {@link RecipeChoice} para un ítem ingrediente.
     */
    RecipeChoice choiceFor(ItemStack item);
}
