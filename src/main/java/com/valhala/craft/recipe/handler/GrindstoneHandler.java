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
 * Manejador para la afiladora (grindstone).
 */
public class GrindstoneHandler implements CraftTypeHandler {

    @Override
    public String getTypeName() {
        return "grindstone";
    }

    @Override
    public List<String> getAliases() {
        return List.of("afiladora", "piedra_de_afilar", "amolar");
    }

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getGrindstoneUpper() == null) {
            return "Falta el ítem superior (upper) de la afiladora.";
        }
        if (recipe.getGrindstoneLower() == null) {
            return "Falta el ítem inferior (lower) de la afiladora.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        recipe.setGrindstoneUpper(CraftRecipe.toItemStack(data.get("upper")));
        recipe.setGrindstoneLower(CraftRecipe.toItemStack(data.get("lower")));
        if (recipe.getGrindstoneUpper() != null) {
            recipe.getIngredients().put('U', recipe.getGrindstoneUpper());
        }
        if (recipe.getGrindstoneLower() != null) {
            recipe.getIngredients().put('L', recipe.getGrindstoneLower());
        }
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        data.put("upper", CraftRecipe.serializeItem(recipe.getGrindstoneUpper()));
        data.put("lower", CraftRecipe.serializeItem(recipe.getGrindstoneLower()));
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        return null; // Grindstone recipes are not registerable as Bukkit recipes
    }
}
