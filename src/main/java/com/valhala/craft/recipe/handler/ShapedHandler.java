package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.ItemResult;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manejador para recetas con forma (shaped).
 */
public class ShapedHandler implements CraftTypeHandler {

    @Override
    public String getTypeName() {
        return "shaped";
    }

    @Override
    public List<String> getAliases() {
        return List.of("con_forma", "shaped");
    }

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getShape() == null || recipe.getShape().isEmpty()) {
            return "El patrón (shape) está vacío.";
        }
        if (recipe.getShape().size() > 3) {
            return "El patrón no puede tener más de 3 filas.";
        }
        for (String row : recipe.getShape()) {
            if (row == null || row.isEmpty() || row.length() > 3) {
                return "Cada fila del patrón debe tener entre 1 y 3 caracteres.";
            }
            for (char symbol : row.toCharArray()) {
                if (symbol != ' ' && !recipe.getIngredients().containsKey(symbol)) {
                    return "Falta el ingrediente para el símbolo '" + symbol + "'.";
                }
            }
        }
        if (recipe.getIngredients().isEmpty()) {
            return "Coloca al menos un ingrediente en la cuadrícula 3x3.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        @SuppressWarnings("unchecked")
        List<String> shape = (List<String>) data.get("shape");
        recipe.setShape(shape != null ? shape : new ArrayList<>());

        @SuppressWarnings("unchecked")
        Map<?, ?> rawIngredients = (Map<?, ?>) data.get("ingredients");
        if (rawIngredients != null) {
            for (Map.Entry<?, ?> entry : rawIngredients.entrySet()) {
                char symbol = String.valueOf(entry.getKey()).charAt(0);
                ItemStack item = CraftRecipe.toItemStack(entry.getValue());
                if (item != null) {
                    recipe.getIngredients().put(symbol, item);
                }
            }
        }
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        data.put("shape", recipe.getShape());
        Map<String, Object> ingredientsData = new LinkedHashMap<>();
        for (Map.Entry<Character, ItemStack> entry : recipe.getIngredients().entrySet()) {
            ingredientsData.put(String.valueOf(entry.getKey()),
                    CraftRecipe.serializeItem(entry.getValue()));
        }
        data.put("ingredients", ingredientsData);
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        ShapedRecipe bukkitRecipe = new ShapedRecipe(key, recipe.getResult().toItemStack());
        bukkitRecipe.shape(recipe.getShape().toArray(new String[0]));
        for (Map.Entry<Character, ItemStack> entry : recipe.getIngredients().entrySet()) {
            bukkitRecipe.setIngredient(entry.getKey(), choiceFor(entry.getValue()));
        }
        return bukkitRecipe;
    }
}
