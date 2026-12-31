package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.ItemResult;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Manejador para recetas sin forma (shapeless).
 */
public class ShapelessHandler implements CraftTypeHandler {

    @Override
    public String getTypeName() {
        return "shapeless";
    }

    @Override
    public List<String> getAliases() {
        return List.of("sin_forma", "shapeless");
    }

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getIngredients() == null || recipe.getIngredients().isEmpty()) {
            return "Coloca al menos un ingrediente en la cuadrícula 3x3.";
        }
        if (recipe.getIngredients().size() > 9) {
            return "Una receta sin forma (shapeless) admite como máximo 9 ingredientes.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        @SuppressWarnings("unchecked")
        List<?> rawList = (List<?>) data.get("ingredients");
        if (rawList != null) {
            int i = 0;
            for (Object obj : rawList) {
                ItemStack item = CraftRecipe.toItemStack(obj);
                if (item != null) {
                    char symbol = (char) ('A' + i);
                    recipe.getIngredients().put(symbol, item);
                    i++;
                }
            }
        }
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        List<Object> ingredientsList = new ArrayList<>();
        for (ItemStack item : recipe.getIngredients().values()) {
            ingredientsList.add(CraftRecipe.serializeItem(item));
        }
        data.put("ingredients", ingredientsList);
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        ShapelessRecipe bukkitRecipe = new ShapelessRecipe(key, recipe.getResult().toItemStack());
        for (ItemStack item : recipe.getIngredients().values()) {
            bukkitRecipe.addIngredient(choiceFor(item));
        }
        return bukkitRecipe;
    }
}
