package com.valhala.craft.recipe.handler;

import com.valhala.craft.model.CraftRecipe;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.List;
import java.util.Map;

/**
 * Manejador para horno, ahumador, alto horno, fogata y cortapiedras.
 * Todas usan una sola entrada y producen un resultado cocinado/tallado.
 */
public class FurnaceHandler extends SingleInputHandler {

    @Override
    public String getTypeName() {
        return "furnace";
    }

    @Override
    public List<String> getAliases() {
        return List.of("smoker", "smoking", "ahumador", "blast", "blasting", "blast_furnace",
                "alto_horno", "campfire", "fogata", "stonecutter", "cortapiedras");
    }

    @Override
    public Recipe toBukkitRecipe(CraftRecipe recipe, NamespacedKey key) {
        String type = recipe.getType();
        ItemStack resultItem = recipe.getResult().toItemStack();

        switch (type) {
            case "smoker":
                return new org.bukkit.inventory.SmokingRecipe(key, resultItem,
                        choiceFor(recipe.getInput()), recipe.getExperience(), recipe.getCookTime());
            case "blast_furnace":
                return new org.bukkit.inventory.BlastingRecipe(key, resultItem,
                        choiceFor(recipe.getInput()), recipe.getExperience(), recipe.getCookTime());
            case "campfire":
                return new org.bukkit.inventory.CampfireRecipe(key, resultItem,
                        choiceFor(recipe.getInput()), recipe.getExperience(), recipe.getCookTime());
            case "stonecutter":
                return new org.bukkit.inventory.StonecuttingRecipe(key, resultItem,
                        choiceFor(recipe.getInput()));
            default: // furnace
                return new org.bukkit.inventory.FurnaceRecipe(key, resultItem,
                        choiceFor(recipe.getInput()), recipe.getExperience(), recipe.getCookTime());
        }
    }
}
