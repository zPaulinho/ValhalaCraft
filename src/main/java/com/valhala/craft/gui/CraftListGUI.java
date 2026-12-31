package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.RequirementChecker;
import com.valhala.craft.listener.CraftListener;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Menú con todos los crafts, con búsqueda, orden, filtros y páginas.
 *
 * <p>Clic izquierdo para editar, clic derecho para eliminar (con confirmación).</p>
 */
public class CraftListGUI {

    public static final int SIZE = 54;
    public static final int ITEMS_PER_PAGE = 45;

    public static final int SEARCH_SLOT = 45;
    public static final int PREV_SLOT = 46;
    public static final int SORT_SLOT = 47;
    public static final int INFO_SLOT = 48;
    public static final int CLOSE_SLOT = 49;
    public static final int NEXT_SLOT = 50;
    public static final int CREATE_SLOT = 51;
    public static final int FILTER_SLOT = 52;

    /** Criterios de ordenación del menú. */
    public enum Sort {
        NAME("Nombre"),
        TYPE("Tipo"),
        STATUS("Estado");

        private final String label;

        Sort(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** Filtros de visualización del menú. */
    public enum Filter {
        ALL("Todos", "&7Mostrar todos los crafts"),
        TYPE("Por tipo", "&7Filtrar por estación / tipo de receta"),
        CAN("Puedo craftear", "&7Solo crafts cuyos requisitos cumples");

        private final String label;
        private final String desc;

        Filter(String label, String desc) {
            this.label = label;
            this.desc = desc;
        }

        public String label() {
            return label;
        }

        public String desc() {
            return desc;
        }

        public Filter next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener listener;
    private final Inventory inventory;
    private final Map<Integer, String> craftSlots = new LinkedHashMap<>();

    private String filter;
    private Sort sort = Sort.NAME;
    private Filter craftFilter = Filter.ALL;
    private int page = 0;
    private int totalPages = 1;

    public CraftListGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener) {
        this(plugin, player, listener, "");
    }

    public CraftListGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener, String filter) {
        this.plugin = plugin;
        this.player = player;
        this.listener = listener;
        this.filter = filter == null ? "" : filter.trim();
        this.craftFilter = Filter.ALL;
        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<bold>Crafts</bold> <dark_gray>·</dark_gray> <white>"
                        + plugin.getCraftManager().getCraftCount() + "</white>"));
        refresh();
    }

    /** Vuelve a dibujar el menú con los crafts, filtro, orden y página actuales. */
    public void refresh() {
        craftSlots.clear();
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, null);
        }

        ItemStack filler = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.empty());
            fillerMeta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, filler);
        }

        List<Map.Entry<String, CraftRecipe>> entries = new ArrayList<>(
                plugin.getCraftManager().getCrafts().entrySet());
        entries.removeIf(entry -> !matches(entry.getKey(), entry.getValue()));
        entries.sort(comparator());

        totalPages = Math.max(1, (entries.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        if (page >= totalPages) {
            page = totalPages - 1;
        }
        if (page < 0) {
            page = 0;
        }

        int from = page * ITEMS_PER_PAGE;
        int to = Math.min(from + ITEMS_PER_PAGE, entries.size());
        int slot = 0;
        for (int i = from; i < to; i++) {
            Map.Entry<String, CraftRecipe> entry = entries.get(i);
            craftSlots.put(slot, entry.getKey());
            inventory.setItem(slot, createEntry(entry.getKey(), entry.getValue()));
            slot++;
        }

        inventory.setItem(SEARCH_SLOT, createInfo(Material.OAK_SIGN, "&bBuscar",
                filter.isEmpty() ? "&7Escribe en el chat el texto a buscar."
                        : "&7Filtro: &f" + filter,
                "&7Clic para cambiar el filtro."));
        if (page > 0) {
            inventory.setItem(PREV_SLOT, createInfo(Material.ARROW, "&ePágina anterior",
                    "&7Página &f" + page + "&7/&f" + totalPages));
        }
        inventory.setItem(SORT_SLOT, createInfo(Material.HOPPER, "&6Orden: &f" + sort.label(),
                "&7Clic para cambiar el orden.",
                "&7Actual: &f" + sort.label()));
        inventory.setItem(INFO_SLOT, createInfo(Material.PAPER, "&fCrafts",
                "&7Total: &f" + plugin.getCraftManager().getCraftCount(),
                "&7Mostrados: &f" + entries.size(),
                "&7Página: &f" + (page + 1) + "&7/&f" + totalPages,
                "&7Registrados: &a" + plugin.getCraftManager().getRegisteredCount(),
                "&7Inválidos: &c" + plugin.getCraftManager().getInvalidCount()));
        inventory.setItem(CLOSE_SLOT, createInfo(Material.BARRIER, "&cCerrar",
                "&7Cierra este menú."));
        if (page < totalPages - 1) {
            inventory.setItem(NEXT_SLOT, createInfo(Material.ARROW, "&ePágina siguiente",
                    "&7Página &f" + (page + 2) + "&7/&f" + totalPages));
        }
        inventory.setItem(CREATE_SLOT, createInfo(Material.WRITABLE_BOOK, "&aCrear un craft",
                "&7Usa &f/vc crear <nombre>&7 para empezar uno nuevo.",
                "&7Luego coloca la cuadrícula 3x3 y guarda."));
        inventory.setItem(FILTER_SLOT, createInfo(Material.COMPARATOR, "&5Filtro: &f" + craftFilter.label(),
                "&7" + craftFilter.desc(),
                "&7Clic para cambiar el filtro."));
    }

    private boolean matches(String id, CraftRecipe recipe) {
        if (filter != null && !filter.isEmpty()) {
            String needle = filter.toLowerCase(Locale.ROOT);
            if (id.toLowerCase(Locale.ROOT).contains(needle)) {
                return true;
            }
            String name = recipe.getName();
            if (name == null || !Text.plain(name).toLowerCase(Locale.ROOT).contains(needle)) {
                return false;
            }
        }
        switch (craftFilter) {
            case TYPE -> {
                // Mostrar solo el primer craft de cada tipo (etiqueta de estación)
                return true;
            }
            case CAN -> {
                if (player == null) {
                    return true;
                }
                RequirementChecker.Result check = RequirementChecker.check(
                        plugin, player, recipe);
                return !check.failed();
            }
            default -> {
            }
        }
        return true;
    }

    private Comparator<Map.Entry<String, CraftRecipe>> comparator() {
        Comparator<Map.Entry<String, CraftRecipe>> byName =
                Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER);
        return switch (sort) {
            case NAME -> byName;
            case TYPE -> Comparator
                    .comparing((Map.Entry<String, CraftRecipe> e) ->
                            e.getValue().getType() == null ? "" : e.getValue().getType().toLowerCase(Locale.ROOT))
                    .thenComparing(byName);
            case STATUS -> Comparator
                    .comparing((Map.Entry<String, CraftRecipe> e) ->
                            plugin.getCraftManager().isRegistered(e.getKey()) ? 0 : 1)
                    .thenComparing(byName);
        };
    }

    private String requirementSummary(CraftRecipe recipe) {
        var req = recipe.getRequirements();
        java.util.List<String> parts = new java.util.ArrayList<>();
        if (req.getMoney() > 0) {
            parts.add(com.valhala.craft.integration.EconomyHook.format(req.getMoney()));
        }
        if (req.getLevel() > 0) {
            parts.add("nivel " + req.getLevel());
        }
        if (req.getPermission() != null) {
            parts.add("permiso");
        }
        if (req.getMission() != null) {
            parts.add("misión " + req.getMission());
        }
        if (!req.getItems().isEmpty()) {
            parts.add(req.getItems().size() + " ítems");
        }
        return String.join(", ", parts);
    }

    private ItemStack createEntry(String id, CraftRecipe recipe) {
        ItemStack item;
        String error = recipe.validate();
        if (error == null) {
            item = recipe.getResult().toItemStack();
        } else {
            item = new ItemStack(Material.BARRIER);
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        List<Component> lore = new ArrayList<>();
        lore.add(Text.deserialize("<gray>ID: <white>" + id + "</white>"));
        lore.add(Text.deserialize("<gray>Tipo: <white>" + CraftRecipe.typeLabel(recipe.getType()) + "</white>"));
        lore.add(Text.deserialize("<gray>Ingredientes: <white>" + recipe.getIngredients().size() + "</white>"));
        if (recipe.getCost() > 0) {
            lore.add(Text.deserialize("<gray>Coste: <white>"
                    + com.valhala.craft.integration.EconomyHook.format(recipe.getCost()) + "</white>"));
        }
        if (recipe.getCooldown() > 0) {
            lore.add(Text.deserialize("<gray>Cooldown: <white>" + recipe.getCooldown() + "s</white>"));
        }
        if (!recipe.getRequirements().isEmpty()) {
            lore.add(Text.deserialize("<gray>Requisitos: <white>"
                    + requirementSummary(recipe) + "</white>"));
        }
        if (error == null) {
            lore.add(Text.deserialize("<green>✔ Registrado en la mesa de crafteo</green>"));
        } else {
            lore.add(Text.deserialize("<red>✘ " + error + "</red>"));
        }
        lore.add(Component.empty());
        lore.add(Text.deserialize("<yellow>Clic izquierdo:</yellow> <gray>editar</gray>"));
        lore.add(Text.deserialize("<red>Clic derecho:</red> <gray>eliminar</gray>"));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createInfo(Material material, String name, String... desc) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<Component> lore = new ArrayList<>();
            for (String line : desc) {
                lore.add(Text.deserialize(line));
            }
            meta.displayName(Text.deserialize(name));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    public String getCraftAt(int slot) {
        return craftSlots.get(slot);
    }

    public String getFilter() {
        return filter;
    }

    public Sort getSort() {
        return sort;
    }

    public int getPage() {
        return page;
    }

    public void nextPage() {
        if (page < totalPages - 1) {
            page++;
            refresh();
        }
    }

    public void previousPage() {
        if (page > 0) {
            page--;
            refresh();
        }
    }

    public void toggleSort() {
        sort = sort.next();
        page = 0;
        refresh();
    }

    public void toggleFilter() {
        craftFilter = craftFilter.next();
        page = 0;
        refresh();
    }

    public Filter getCraftFilter() {
        return craftFilter;
    }

    public void open() {
        listener.registerMenu(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public Player getPlayer() {
        return player;
    }
}
