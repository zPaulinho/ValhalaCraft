package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.model.CraftRecipe;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Recipe;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Carga, guarda y registra las recetas de ValhalaCraft.
 */
public class CraftManager {

    private final ValhalaCraftPlugin plugin;
    private final File craftsFolder;
    private final Map<String, CraftRecipe> crafts = new TreeMap<>();
    private final Set<NamespacedKey> registeredKeys = new HashSet<>();
    private final Map<String, DeletedCraft> trash = new LinkedHashMap<>();

    public CraftManager(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
        this.craftsFolder = new File(plugin.getDataFolder(), "crafts");
    }

    /**
     * Normaliza un nombre de craft para que sea un ID y una clave de Bukkit
     * válidos: minúsculas, letras, números y guiones.
     */
    public static String sanitizeId(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.toLowerCase(Locale.ROOT).trim();
        value = value.replaceAll("[^a-z0-9]+", "-");
        value = value.replaceAll("-+", "-");
        value = value.replaceAll("^-|-$", "");
        if (value.length() > 32) {
            value = value.substring(0, 32).replaceAll("-$", "");
        }
        return value;
    }

    public File getCraftsFolder() {
        return craftsFolder;
    }

    public void loadCrafts() {
        if (!craftsFolder.exists()) {
            craftsFolder.mkdirs();
        }

        File[] files = craftsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }

        for (File file : files) {
            try {
                CraftRecipe recipe = CraftRecipe.load(file);
                if (recipe == null) {
                    continue;
                }
                String id = sanitizeId(recipe.getId());
                if (id.isEmpty()) {
                    id = sanitizeId(file.getName().replace(".yml", ""));
                }
                if (id.isEmpty()) {
                    plugin.logSevere("Archivo de craft con nombre inválido: " + file.getName());
                    continue;
                }
                recipe.setId(id);
                crafts.put(id, recipe);

                String error = recipe.validate();
                if (error != null) {
                    plugin.logSevere("Craft '" + id + "' no registrado: " + error);
                } else {
                    registerRecipe(recipe);
                }
            } catch (Exception e) {
                plugin.logSevere("Error cargando craft " + file.getName() + ": " + e.getMessage());
            }
        }
    }

    public void unregisterAll() {
        for (NamespacedKey key : registeredKeys) {
            Bukkit.removeRecipe(key);
        }
        registeredKeys.clear();
        crafts.clear();
    }

    public void reload() {
        unregisterAll();
        loadCrafts();
    }

    public boolean registerRecipe(CraftRecipe recipe) {
        String error = recipe.validate();
        if (error != null) {
            plugin.logSevere("No se pudo registrar el craft '" + recipe.getId() + "': " + error);
            return false;
        }

        NamespacedKey key = new NamespacedKey(plugin, recipe.getId());
        try {
            Recipe bukkitRecipe = recipe.toBukkitRecipe(key);
            Bukkit.removeRecipe(key);
            Bukkit.addRecipe(bukkitRecipe);
            registeredKeys.add(key);
            return true;
        } catch (Exception e) {
            plugin.logSevere("Error registrando la receta '" + recipe.getId() + "': " + e.getMessage());
            return false;
        }
    }

    public void unregisterRecipe(String id) {
        NamespacedKey key = new NamespacedKey(plugin, id);
        Bukkit.removeRecipe(key);
        registeredKeys.remove(key);
    }

    public CraftRecipe getCraft(String id) {
        return crafts.get(id);
    }

    public Map<String, CraftRecipe> getCrafts() {
        return Collections.unmodifiableMap(crafts);
    }

    public int getCraftCount() {
        return crafts.size();
    }

    /** Número de recetas registradas actualmente en Bukkit. */
    public int getRegisteredCount() {
        return registeredKeys.size();
    }

    /** Número de crafts guardados que no se pudieron registrar. */
    public int getInvalidCount() {
        return Math.max(0, crafts.size() - registeredKeys.size());
    }

    public boolean isRegistered(String id) {
        return registeredKeys.contains(new NamespacedKey(plugin, id));
    }

    public void createCraft(String id, CraftRecipe recipe) throws IOException {
        String normalized = sanitizeId(id);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Nombre de craft inválido. Usa letras, números o guiones.");
        }
        if (crafts.containsKey(normalized)) {
            throw new IllegalArgumentException("El craft ya existe: " + normalized);
        }

        recipe.setId(normalized);
        File file = new File(craftsFolder, normalized + ".yml");
        recipe.save(file);

        crafts.put(normalized, recipe);
        if (recipe.isValid()) {
            registerRecipe(recipe);
        }
    }

    public void updateCraft(String id, CraftRecipe recipe) throws IOException {
        String normalized = sanitizeId(id);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Nombre de craft inválido.");
        }

        String error = recipe.validate();
        if (error != null) {
            throw new IllegalArgumentException(error);
        }

        unregisterRecipe(normalized);
        File file = new File(craftsFolder, normalized + ".yml");
        recipe.setId(normalized);
        recipe.save(file);

        crafts.put(normalized, recipe);
        registerRecipe(recipe);
    }

    public String renameCraft(String oldId, String newId) throws IOException {
        String source = sanitizeId(oldId);
        String target = sanitizeId(newId);
        if (target.isEmpty()) {
            throw new IllegalArgumentException("Nombre nuevo inválido.");
        }
        if (source.equals(target)) {
            return source;
        }

        CraftRecipe recipe = crafts.get(source);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + oldId);
        }
        if (crafts.containsKey(target)) {
            throw new IllegalArgumentException("Ya existe un craft con ese nombre: " + target);
        }

        File oldFile = new File(craftsFolder, source + ".yml");
        File newFile = new File(craftsFolder, target + ".yml");
        if (newFile.exists()) {
            throw new IllegalArgumentException("Ya existe un archivo para: " + target);
        }

        unregisterRecipe(source);
        if (oldFile.exists() && !oldFile.renameTo(newFile)) {
            throw new IOException("No se pudo renombrar el archivo " + oldFile.getName());
        }

        crafts.remove(source);
        recipe.setId(target);
        crafts.put(target, recipe);
        if (recipe.isValid()) {
            registerRecipe(recipe);
            recipe.save(newFile);
        }
        return target;
    }

    public String duplicateCraft(String sourceId, String newId) throws IOException {
        String source = sanitizeId(sourceId);
        String target = sanitizeId(newId);
        if (target.isEmpty()) {
            throw new IllegalArgumentException("Nombre nuevo inválido.");
        }

        CraftRecipe original = crafts.get(source);
        if (original == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + sourceId);
        }
        if (crafts.containsKey(target)) {
            throw new IllegalArgumentException("Ya existe un craft con ese nombre: " + target);
        }

        CraftRecipe copy = original.copy();
        copy.setId(target);
        copy.setName(target);

        File file = new File(craftsFolder, target + ".yml");
        copy.save(file);
        crafts.put(target, copy);
        if (copy.isValid()) {
            registerRecipe(copy);
        }
        return target;
    }

    /** Cambia el nombre visible (display name) de un craft y lo guarda. */
    public void setDisplayName(String id, String displayName) throws IOException {
        String normalized = sanitizeId(id);
        CraftRecipe recipe = crafts.get(normalized);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + id);
        }
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException("El nombre no puede estar vacío.");
        }
        recipe.setName(displayName);
        recipe.save(new File(craftsFolder, normalized + ".yml"));
    }

    /** Guarda los requisitos de un craft. */
    public void setRequirements(String id, com.valhala.craft.model.CraftRequirements requirements)
            throws IOException {
        String normalized = sanitizeId(id);
        CraftRecipe recipe = crafts.get(normalized);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + id);
        }
        recipe.setRequirements(requirements);
        recipe.save(new File(craftsFolder, normalized + ".yml"));
    }

    /** Cambia el coste (Vault) de un craft. */
    public void setCost(String id, double cost) throws IOException {
        String normalized = sanitizeId(id);
        CraftRecipe recipe = crafts.get(normalized);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + id);
        }
        recipe.setCost(cost);
        recipe.save(new File(craftsFolder, normalized + ".yml"));
    }

    /** Cambia el cooldown por jugador (segundos) de un craft. */
    public void setCooldown(String id, int seconds) throws IOException {
        String normalized = sanitizeId(id);
        CraftRecipe recipe = crafts.get(normalized);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + id);
        }
        recipe.setCooldown(seconds);
        recipe.save(new File(craftsFolder, normalized + ".yml"));
    }

    public void deleteCraft(String id) throws IOException {
        String normalized = sanitizeId(id);
        CraftRecipe recipe = crafts.remove(normalized);
        if (recipe == null) {
            throw new IllegalArgumentException("Craft no encontrado: " + id);
        }

        unregisterRecipe(normalized);
        File file = new File(craftsFolder, normalized + ".yml");
        if (file.exists() && !file.delete()) {
            throw new IOException("No se pudo eliminar el archivo: " + file.getAbsolutePath());
        }

        purgeTrash();
        trash.put(normalized, new DeletedCraft(normalized, recipe.copy(), System.currentTimeMillis()));
    }

    // --- Papelera / deshacer ---

    /** Crafts eliminados recientemente, para poder deshacer el borrado. */
    public static final class DeletedCraft {
        private final String id;
        private final CraftRecipe recipe;
        private final long deletedAt;

        DeletedCraft(String id, CraftRecipe recipe, long deletedAt) {
            this.id = id;
            this.recipe = recipe;
            this.deletedAt = deletedAt;
        }

        public String getId() {
            return id;
        }

        public CraftRecipe getRecipe() {
            return recipe;
        }

        public long getDeletedAt() {
            return deletedAt;
        }
    }

    /** Elimina de la papelera los crafts que ya pasaron el tiempo de deshacer. */
    private void purgeTrash() {
        long minutes = Math.max(1, plugin.getConfig().getLong("undo-minutes", 5));
        long limit = System.currentTimeMillis() - minutes * 60_000L;
        trash.entrySet().removeIf(entry -> entry.getValue().deletedAt < limit);
    }

    public Map<String, DeletedCraft> getTrash() {
        purgeTrash();
        return Collections.unmodifiableMap(trash);
    }

    /** Devuelve el último craft eliminado que todavía se puede recuperar. */
    public String getLastDeletedId() {
        purgeTrash();
        return trash.values().stream()
                .max(Comparator.comparingLong((DeletedCraft d) -> d.deletedAt))
                .map(DeletedCraft::getId)
                .orElse(null);
    }

    /**
     * Restaura un craft eliminado. Si {@code id} es nulo o vacío restaura el
     * último que se borró.
     *
     * @return el ID restaurado.
     */
    public String undoDelete(String id) throws IOException {
        purgeTrash();
        String normalized = (id == null || id.isBlank()) ? getLastDeletedId() : sanitizeId(id);
        if (normalized == null || normalized.isEmpty()) {
            throw new IllegalArgumentException("No hay ningún craft eliminado que se pueda recuperar.");
        }

        DeletedCraft deleted = trash.remove(normalized);
        if (deleted == null) {
            throw new IllegalArgumentException("No hay ningún craft eliminado llamado: " + id);
        }
        if (crafts.containsKey(normalized)) {
            throw new IllegalArgumentException("Ya existe un craft con ese nombre: " + normalized);
        }

        CraftRecipe recipe = deleted.recipe;
        recipe.setId(normalized);
        recipe.save(new File(craftsFolder, normalized + ".yml"));
        crafts.put(normalized, recipe);
        if (recipe.isValid()) {
            registerRecipe(recipe);
        }
        return normalized;
    }
}
