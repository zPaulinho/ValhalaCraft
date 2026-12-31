package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.ItemResult;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;

import java.util.List;
import java.util.Map;

/**
 * Clase base para recetas con una sola entrada (horno, ahumador, alto horno,
 * fogata, cortapiedras).
 */
public abstract class SingleInputHandler implements CraftTypeHandler {

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getInput() == null) {
            return "Falta el ingrediente de entrada.";
        }
        if (recipe.getCookTime() <= 0) {
            return "El tiempo de cocción debe ser mayor que 0.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        ItemStack single = CraftRecipe.toItemStack(data.get("input"));
        if (single == null) {
            single = firstIngredient(data.get("ingredients"));
        }
        recipe.setInput(single);
        if (single != null) {
            recipe.getIngredients().put('A', single);
        }
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        data.put("input", CraftRecipe.serializeItem(recipe.getInput()));
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    protected ItemStack firstIngredient(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            for (Object value : map.values()) {
                ItemStack item = CraftRecipe.toItemStack(value);
                if (item != null) {
                    return item;
                }
            }
        } else if (raw instanceof List<?> list) {
            for (Object value : list) {
                ItemStack item = CraftRecipe.toItemStack(value);
                if (item != null) {
                    return item;
                }
            }
        }
        return null;
    }
}
