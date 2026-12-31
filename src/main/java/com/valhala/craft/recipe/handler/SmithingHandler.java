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
 * Manejador para forja (transformación de armaduras y herramientas) y
 * recorte de armadura (smithing_trim).
 */
public class SmithingHandler implements CraftTypeHandler {

    @Override
    public String getTypeName() {
        return "smithing";
    }

    @Override
    public List<String> getAliases() {
        return List.of("smithing_transform", "forja", "smithing_trim", "trim",
                "recorte", "adorno", "forja_recorte");
    }

    @Override
    public String validate(CraftRecipe recipe) {
        ItemResult result = recipe.getResult();
        if (result == null || !result.isValid()) {
            return "Falta el item de resultado o no es válido.";
        }
        if (recipe.getSmithingTemplate() == null) {
            return "Falta la plantilla (template) de forja.";
        }
        if (recipe.getSmithingBase() == null) {
            return "Falta el ítem base de forja.";
        }
        if (recipe.getSmithingAddition() == null) {
            return "Falta el aditivo (addition) de forja.";
        }
        return null;
    }

    @Override
    public void loadIngredients(CraftRecipe recipe, Map<String, Object> data) {
        recipe.setSmithingTemplate(CraftRecipe.toItemStack(data.get("template")));
        recipe.setSmithingBase(CraftRecipe.toItemStack(data.get("base")));
        recipe.setSmithingAddition(CraftRecipe.toItemStack(data.get("addition")));
        if (recipe.getSmithingTemplate() != null) {
            recipe.getIngredients().put('T', recipe.getSmithingTemplate());
        }
        if (recipe.getSmithingBase() != null) {
            recipe.getIngredients().put('B', recipe.getSmithingBase());
        }
        if (recipe.getSmithingAddition() != null) {
            recipe.getIngredients().put('A', recipe.getSmithingAddition());
        }
    }

    @Override
    public void saveIngredients(CraftRecipe recipe, Map<String, Object> data) {
        data.put("template", CraftRecipe.serializeItem(recipe.getSmithingTemplate()));
        data.put("base", CraftRecipe.serializeItem(recipe.getSmithingBase()));
        data.put("addition", CraftRecipe.serializeItem(recipe.getSmithingAddition()));
    }

    @Override
    public RecipeChoice choiceFor(ItemStack item) {
        return CraftRecipe.choiceFor(item);
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        String type = recipe.getType();
        ItemStack resultItem = recipe.getResult().toItemStack();

        if ("smithing_trim".equals(type)) {
            // SmithingTrimRecipe requiere un TrimPattern en Paper 1.20.5+.
            // Devolvemos null para no registrar la receta; el usuario puede usar smithing en su lugar.
            return null;
        }
        return new org.bukkit.inventory.SmithingTransformRecipe(key, resultItem,
                choiceFor(recipe.getSmithingTemplate()),
                choiceFor(recipe.getSmithingBase()),
                choiceFor(recipe.getSmithingAddition()));
    }
}
