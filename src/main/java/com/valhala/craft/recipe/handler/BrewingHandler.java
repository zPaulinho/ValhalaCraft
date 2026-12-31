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
 * Manejador para alquimia (brewing stand).
 */
public class BrewingHandler implements CraftTypeHandler {

    @Override
    public String getTypeName() {
        return "brewing";
    }

    @Override
    public List<String> getAliases() {
        return List.of("brew", "alquimia", "pocion", "pociones", "brewing_stand");
    }

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getBrewingBase() == null) {
            return "Falta la poción base (base) de la receta de alquimia.";
        }
        if (!CraftRecipe.isPotionMaterial(recipe.getBrewingBase().getType().name())) {
            return "La base de alquimia debe ser POTION, SPLASH_POTION o LINGERING_POTION.";
        }
        if (recipe.getBrewingIngredient() == null) {
            return "Falta el ingrediente de la receta de alquimia.";
        }
        if (!CraftRecipe.isPotionMaterial(result.material)) {
            return "El resultado de alquimia debe ser POTION, SPLASH_POTION o LINGERING_POTION.";
        }
        if (recipe.getCookTime() <= 0) {
            return "El tiempo de alquimia debe ser mayor que 0.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        Object rawBase = data.get("base");
        String basePotionType = null;
        if (rawBase instanceof Map<?, ?> baseMap) {
            Object potion = baseMap.get("potion");
            if (potion != null) {
                basePotionType = String.valueOf(potion);
            }
        } else if (rawBase instanceof String baseString) {
            int colon = baseString.indexOf(':');
            if (colon > 0) {
                CraftRecipe.TryPotion tryPotion = CraftRecipe.TryPotion.parse(
                        baseString.substring(colon + 1));
                if (tryPotion != null && CraftRecipe.isPotionMaterial(
                        baseString.substring(0, colon))) {
                    basePotionType = tryPotion.name();
                }
            }
        }
        recipe.setBrewingBase(CraftRecipe.toItemStack(rawBase));
        if (recipe.getBrewingBase() != null && basePotionType != null) {
            CraftRecipe.applyBasePotion(recipe.getBrewingBase(), basePotionType);
            recipe.setBrewingBaseExact(true);
        } else if (recipe.getBrewingBase() != null) {
            recipe.setBrewingBaseExact(!CraftRecipe.isPotionMaterial(
                    recipe.getBrewingBase().getType().name())
                    || rawBase instanceof Map<?, ?> map && map.get("potion") != null);
        }
        recipe.setBrewingIngredient(CraftRecipe.toItemStack(data.get("ingredient")));
        if (recipe.getBrewingIngredient() == null) {
            recipe.setBrewingIngredient(CraftRecipe.toItemStack(data.get("ingredients")));
        }
        if (recipe.getBrewingBase() != null) {
            recipe.getIngredients().put('B', recipe.getBrewingBase());
        }
        if (recipe.getBrewingIngredient() != null) {
            recipe.getIngredients().put('A', recipe.getBrewingIngredient());
        }
        recipe.setCookTime(CraftRecipe.asInt(data.get("cook-time"), 200));
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        data.put("base", CraftRecipe.serializeBrewingBase(recipe));
        data.put("ingredient", CraftRecipe.serializeItem(recipe.getBrewingIngredient()));
        data.put("cook-time", recipe.getCookTime());
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        return null; // Brewing recipes are handled by the brewing stand, not Bukkit recipes
    }
}
