package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.listener.CraftListener;
import com.valhala.craft.manager.CraftManager;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.ItemResult;
import com.valhala.craft.util.Feedback;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * GUI de edición de crafts: 5 líneas (45 slots) con una cuadrícula 3x3,
 * una flecha y el slot de resultado a la derecha, igual que una mesa de
 * crafteo.
 *
 * <p>El botón de tipo permite cambiar entre receta con forma, sin forma,
 * horno, ahumador, alto horno, fogata, cortapiedras y forja. Los slots
 * editables se adaptan a cada tipo.</p>
 */
public class CraftGUI {

    private static final MiniMessage mini = MiniMessage.miniMessage();

    public static final int SIZE = 45;

    /** Cuadrícula 3x3 (filas 1-3, columnas 2-4). */
    public static final int[] GRID_SLOTS = {
            11, 12, 13,
            20, 21, 22,
            29, 30, 31
    };

    /** Entrada única para horno/ahumador/alto horno/fogata/cortapiedras. */
    public static final int[] SINGLE_SLOTS = {21};

    /** Plantilla, base y aditivo para la forja. */
    public static final int[] SMITHING_SLOTS = {11, 12, 13};

    public static final int ARROW_SLOT = 23;
    public static final int RESULT_SLOT = 24;

    public static final int BUTTON_SAVE = 36;
    public static final int BUTTON_CANCEL = 37;
    public static final int BUTTON_TYPE = 38;
    public static final int BUTTON_CLEAR = 39;
    public static final int BUTTON_HELP = 40;
    public static final int BUTTON_REQUIREMENTS = 41;

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener craftListener;
    private final String craftId;
    private final Inventory inventory;
    private final CraftRecipe recipe;
    private final NamespacedKey uiKey;

    public CraftGUI(ValhalaCraftPlugin plugin, Player player, CraftListener craftListener, String craftId) {
        this.plugin = plugin;
        this.player = player;
        this.craftListener = craftListener;
        this.craftId = craftId;
        this.uiKey = new NamespacedKey(plugin, "ui_tag");

        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<b><color:#00FF30>Craft</color></b> <dark_gray>·</dark_gray> <white>"
                        + craftId + "</white>"));

        CraftManager manager = plugin.getCraftManager();
        CraftRecipe existing = manager.getCraft(craftId);
        if (existing != null) {
            this.recipe = existing;
        } else {
            this.recipe = new CraftRecipe();
            this.recipe.setId(craftId);
            this.recipe.setName(craftId);
            this.recipe.setType("shaped");
            for (int row = 0; row < 3; row++) {
                this.recipe.getShape().add("   ");
            }
        }

        setupInventory();
    }

    // --- Construcción de la interfaz ---

    public void setupInventory() {
        for (int i = 0; i < inventory.getSize(); i++) {
            inventory.setItem(i, null);
        }

        // Fondo general
        ItemStack filler = createFiller();
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, filler);
        }

        // Slots editables según el tipo
        int[] active = activeSlots();
        for (int slot : GRID_SLOTS) {
            inventory.setItem(slot, contains(active, slot) ? placeholderFor(slot) : filler);
        }

        // Flecha
        inventory.setItem(ARROW_SLOT, createSlotItem(Material.ARROW, "&7→", "arrow"));

        // Resultado
        inventory.setItem(RESULT_SLOT, createResultPlaceholder());

        // Botones
        inventory.setItem(BUTTON_SAVE, createButton(Material.LIME_WOOL, "&aGuardar",
                "&7Guarda el craft y lo registra", "&7para usarlo en la mesa de crafteo"));
        inventory.setItem(BUTTON_CANCEL, createButton(Material.RED_WOOL, "&cCancelar",
                "&7Cierra sin guardar cambios"));
        refreshTypeButton();
        inventory.setItem(BUTTON_CLEAR, createButton(Material.YELLOW_WOOL, "&eBorrar todo",
                "&7Limpia los ingredientes y el resultado"));
        inventory.setItem(BUTTON_HELP, createButton(Material.BOOK, "&bAyuda",
                "&7Coloca los ingredientes y el resultado",
                "&7Después pulsa &aGuardar"));
        refreshRequirementsButton();

        loadExisting();

        // Cabecera informativa (después de cargar los items, para contar bien)
        inventory.setItem(4, createInfoItem());
    }

    /** Slots editables según el tipo de receta actual. */
    public int[] activeSlots() {
        if (CraftRecipe.isSingleInput(recipe.getType())) {
            return SINGLE_SLOTS;
        }
        if (CraftRecipe.isSmithing(recipe.getType())) {
            return SMITHING_SLOTS;
        }
        return GRID_SLOTS;
    }

    public boolean isEditableSlot(int slot) {
        if (slot == RESULT_SLOT) {
            return true;
        }
        return contains(activeSlots(), slot);
    }

    private static boolean contains(int[] values, int value) {
        for (int v : values) {
            if (v == value) {
                return true;
            }
        }
        return false;
    }

    private void loadExisting() {
        // Resultado
        if (recipe.getResult() != null && CraftRecipe.isKnownMaterial(recipe.getResult().material)) {
            inventory.setItem(RESULT_SLOT, recipe.getResult().toItemStack());
        }

        int[] active = activeSlots();
        if (CraftRecipe.isSingleInput(recipe.getType())) {
            ItemStack input = recipe.getInput();
            if (input == null) {
                input = recipe.getIngredients().get('A');
            }
            if (input != null) {
                inventory.setItem(active[0], input.clone());
            }
            return;
        }

        if (CraftRecipe.isSmithing(recipe.getType())) {
            ItemStack template = recipe.getSmithingTemplate();
            ItemStack base = recipe.getSmithingBase();
            ItemStack addition = recipe.getSmithingAddition();
            if (template != null) {
                inventory.setItem(active[0], template.clone());
            }
            if (base != null) {
                inventory.setItem(active[1], base.clone());
            }
            if (addition != null) {
                inventory.setItem(active[2], addition.clone());
            }
            return;
        }

        if ("shaped".equals(recipe.getType())) {
            List<String> shape = recipe.getShape();
            if (shape == null) {
                return;
            }
            for (int row = 0; row < Math.min(3, shape.size()); row++) {
                String line = shape.get(row);
                if (line == null) {
                    continue;
                }
                for (int col = 0; col < Math.min(3, line.length()); col++) {
                    char symbol = line.charAt(col);
                    if (symbol == ' ') {
                        continue;
                    }
                    ItemStack ingredient = recipe.getIngredients().get(symbol);
                    if (ingredient != null) {
                        inventory.setItem(GRID_SLOTS[row * 3 + col], ingredient.clone());
                    }
                }
            }
            return;
        }

        // Shapeless: en orden
        int index = 0;
        for (ItemStack item : recipe.getIngredients().values()) {
            if (index >= GRID_SLOTS.length) {
                break;
            }
            inventory.setItem(GRID_SLOTS[index], item.clone());
            index++;
        }
    }

    /** Refresca el botón de requisitos y la cabecera informativa. */
    public void refreshRequirements() {
        refreshRequirementsButton();
        inventory.setItem(4, createInfoItem());
    }

    /** Actualiza el botón de requisitos con el resumen actual. */
    public void refreshRequirementsButton() {
        var requirements = recipe.getRequirements();
        List<String> lore = new ArrayList<>();
        boolean empty = requirements.isEmpty();
        lore.add(empty ? "&7Sin requisitos: se puede craftear libremente."
                : "&7Este craft pide requisitos para desbloquearlo:");
        if (requirements.getMoney() > 0) {
            lore.add("&6Dinero necesario: &f"
                    + com.valhala.craft.integration.EconomyHook.format(requirements.getMoney())
                    + " &7(no se gasta)");
        }
        if (requirements.getLevel() > 0) {
            lore.add("&aNivel necesario: &f" + requirements.getLevel());
        }
        if (requirements.getPermission() != null) {
            lore.add("&bPermiso: &f" + requirements.getPermission());
        }
        if (requirements.getMission() != null) {
            lore.add("&dMisión: &f" + requirements.getMission());
        }
        if (!requirements.getItems().isEmpty()) {
            lore.add("&eÍtems a llevar: &f" + requirements.getItems().size());
        }
        lore.add("");
        lore.add("&eClic: &7configurar requisitos");
        inventory.setItem(BUTTON_REQUIREMENTS, createButton(Material.NETHER_STAR,
                "&dRequisitos", lore.toArray(new String[0])));
    }

    /** Actualiza solo el botón de tipo para no perder lo que hay en la cuadrícula. */
    public void refreshTypeButton() {
        String label = CraftRecipe.typeLabel(recipe.getType());
        inventory.setItem(BUTTON_TYPE, createButton(Material.BLUE_WOOL,
                "&9Tipo: &f" + label,
                "&7Clic para cambiar de tipo de receta.",
                "&7Actual: &f" + CraftRecipe.normalizeType(recipe.getType())));
    }

    private ItemStack createInfoItem() {
        ItemStack item = new ItemStack(Material.NAME_TAG);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.deserialize("<b><color:#00FF30>ValhalaCraft</color></b>"));
            List<Component> lore = new ArrayList<>();
            lore.add(Text.deserialize("<gray>ID: <white>" + craftId + "</white>"));
            lore.add(Text.deserialize("<gray>Tipo: <white>" + CraftRecipe.typeLabel(recipe.getType()) + "</white>"));
            lore.add(Text.deserialize("<gray>Ingredientes: <white>" + countGridItems() + "</white>"));
            if (CraftRecipe.isSingleInput(recipe.getType()) || "furnace".equals(recipe.getType())
                    || "smoker".equals(recipe.getType()) || "blast_furnace".equals(recipe.getType())
                    || "campfire".equals(recipe.getType())) {
                lore.add(Text.deserialize("<gray>Tiempo: <white>" + recipe.getCookTime() + " ticks</white>"));
            }
            if (!requirementsEmpty()) {
                lore.add(Component.empty());
                lore.add(Text.deserialize("<gray>Requisitos: <white>"
                        + requirementsSummary() + "</white>"));
            }
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return tagUi(item, "info");
    }

    private boolean requirementsEmpty() {
        return recipe.getRequirements().isEmpty();
    }

    private String requirementsSummary() {
        var req = recipe.getRequirements();
        List<String> parts = new ArrayList<>();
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

    private int countGridItems() {
        int count = 0;
        for (int slot : activeSlots()) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.getType() != Material.AIR && !isUiItem(item)) {
                count++;
            }
        }
        return count;
    }

    private ItemStack createFiller() {
        ItemStack item = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return tagUi(item, "filler");
    }

    public ItemStack createGridPlaceholder() {
        return placeholderFor(GRID_SLOTS[0]);
    }

    public ItemStack createResultPlaceholder() {
        return createSlotItem(Material.YELLOW_STAINED_GLASS_PANE, "&eResultado", "result");
    }

    private ItemStack createSlotItem(Material material, String name, String tag) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.deserialize(name));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return tagUi(item, tag);
    }

    private ItemStack createButton(Material material, String name, String... desc) {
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
        return tagUi(item, "button");
    }

    private ItemStack tagUi(ItemStack item, String tag) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(uiKey, PersistentDataType.STRING, tag);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Devuelve true si el item es un adorno/botón interno de la GUI. */
    public boolean isUiItem(ItemStack item) {
        if (item == null) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        return meta.getPersistentDataContainer().has(uiKey, PersistentDataType.STRING);
    }

    public static boolean isGridSlot(int slot) {
        return contains(GRID_SLOTS, slot);
    }

    /** Slot vacío correspondiente (placeholder) para un slot editable. */
    public ItemStack placeholderFor(int slot) {
        if (slot == RESULT_SLOT) {
            return createResultPlaceholder();
        }
        String label = switch (CraftRecipe.normalizeType(recipe.getType())) {
            case "smithing" -> switch (slot) {
                case 11 -> "&bPlantilla";
                case 12 -> "&bBase";
                default -> "&bAditivo";
            };
            case "furnace", "smoker", "blast_furnace", "campfire", "stonecutter" -> "&7Entrada";
            default -> "&7Ingrediente";
        };
        return createSlotItem(Material.GRAY_STAINED_GLASS_PANE, label, "grid");
    }

    // --- Acciones ---

    public void toggleType() {
        List<ItemStack> items = collectActiveItems();
        ItemStack result = inventory.getItem(RESULT_SLOT);
        boolean hasResult = result != null && result.getType() != Material.AIR && !isUiItem(result);

        String current = CraftRecipe.normalizeType(recipe.getType());
        int index = CraftRecipe.TYPES.indexOf(current);
        String next = CraftRecipe.TYPES.get((index + 1) % CraftRecipe.TYPES.size());
        recipe.setType(next);
        if (CraftRecipe.isSingleInput(next)) {
            recipe.setCookTime(CraftRecipe.defaultCookTime(next));
        }

        setupInventory();

        int[] active = activeSlots();
        for (int i = 0; i < items.size() && i < active.length; i++) {
            inventory.setItem(active[i], items.get(i));
        }
        if (hasResult) {
            inventory.setItem(RESULT_SLOT, result);
        }
        inventory.setItem(4, createInfoItem());
    }

    private List<ItemStack> collectActiveItems() {
        List<ItemStack> items = new ArrayList<>();
        for (int slot : activeSlots()) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && item.getType() != Material.AIR && !isUiItem(item)) {
                items.add(item.clone());
            }
        }
        return items;
    }

    public void clearAll() {
        for (int slot : activeSlots()) {
            inventory.setItem(slot, placeholderFor(slot));
        }
        inventory.setItem(RESULT_SLOT, createResultPlaceholder());
        recipe.getIngredients().clear();
        recipe.setShape(new ArrayList<>());
        recipe.setInput(null);
        recipe.setSmithingTemplate(null);
        recipe.setSmithingBase(null);
        recipe.setSmithingAddition(null);
        inventory.setItem(4, createInfoItem());
    }

    public void open() {
        craftListener.registerGUI(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public CraftRecipe getRecipe() {
        return recipe;
    }

    public String getCraftId() {
        return craftId;
    }

    public Player getPlayer() {
        return player;
    }

    /** Guarda el craft leyendo los slots activos y el resultado. */
    public void saveAndClose() {
        // Resultado
        ItemStack resultItem = inventory.getItem(RESULT_SLOT);
        if (resultItem == null || resultItem.getType() == Material.AIR || isUiItem(resultItem)) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Falta el item de resultado. Coloca lo que quieres que salga en el slot amarillo de la derecha.</red>")));
            return;
        }

        List<ItemStack> items = collectActiveItems();
        String type = CraftRecipe.normalizeType(recipe.getType());

        if (CraftRecipe.isSingleInput(type) && items.isEmpty()) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Coloca el ingrediente de entrada en el slot central.</red>")));
            return;
        }
        if (CraftRecipe.isSmithing(type) && items.size() < 3) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>La forja necesita plantilla, base y aditivo (3 ítems).</red>")));
            return;
        }
        if (!CraftRecipe.isSingleInput(type) && !CraftRecipe.isSmithing(type) && items.isEmpty()) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Coloca al menos un ingrediente en la cuadrícula 3x3.</red>")));
            return;
        }

        CraftRecipe updated = new CraftRecipe();
        updated.setId(craftId);
        updated.setName(recipe.getName() != null ? recipe.getName() : craftId);
        updated.setType(type);
        updated.setExperience(recipe.getExperience());
        updated.setCookTime(recipe.getCookTime());
        updated.setCost(recipe.getCost());
        updated.setCooldown(recipe.getCooldown());
        updated.setRequirements(recipe.getRequirements().copy());

        if (CraftRecipe.isSingleInput(type)) {
            ItemStack input = items.get(0);
            updated.setInput(input.clone());
            updated.getIngredients().put('A', input.clone());
        } else if (CraftRecipe.isSmithing(type)) {
            updated.setSmithingTemplate(items.get(0).clone());
            updated.setSmithingBase(items.get(1).clone());
            updated.setSmithingAddition(items.get(2).clone());
            updated.getIngredients().put('T', items.get(0).clone());
            updated.getIngredients().put('B', items.get(1).clone());
            updated.getIngredients().put('A', items.get(2).clone());
        } else if ("shaped".equals(type)) {
            Map<Character, ItemStack> ingredients = new LinkedHashMap<>();
            List<String> shape = new ArrayList<>();
            for (int row = 0; row < 3; row++) {
                StringBuilder line = new StringBuilder();
                for (int col = 0; col < 3; col++) {
                    ItemStack item = inventory.getItem(GRID_SLOTS[row * 3 + col]);
                    if (item != null && item.getType() != Material.AIR && !isUiItem(item)) {
                        char symbol = (char) ('A' + ingredients.size());
                        line.append(symbol);
                        ingredients.put(symbol, item.clone());
                    } else {
                        line.append(' ');
                    }
                }
                shape.add(line.toString());
            }
            // Quitar filas vacías del final para que la receta sea válida
            while (!shape.isEmpty() && shape.get(shape.size() - 1).isBlank()) {
                shape.remove(shape.size() - 1);
            }
            if (shape.isEmpty()) {
                Feedback.error(player);
                player.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<red>La cuadrícula está vacía.</red>")));
                return;
            }
            updated.setShape(shape);
            updated.setIngredients(ingredients);
        } else {
            Map<Character, ItemStack> ingredients = new LinkedHashMap<>();
            int i = 0;
            for (ItemStack item : items) {
                ingredients.put((char) ('A' + i++), item.clone());
            }
            updated.setShape(new ArrayList<>());
            updated.setIngredients(ingredients);
        }

        // Resultado
        ItemResult itemResult = new ItemResult();
        itemResult.material = CraftRecipe.materialId(resultItem);
        itemResult.amount = Math.max(1, Math.min(64, resultItem.getAmount()));
        ItemMeta meta = resultItem.getItemMeta();
        if (meta != null) {
            if (meta.hasDisplayName()) {
                Component displayName = meta.displayName();
                if (displayName != null) {
                    itemResult.name = mini.serialize(displayName);
                }
            }
            List<Component> lore = meta.lore();
            if (lore != null && !lore.isEmpty()) {
                itemResult.lore = lore.stream().map(mini::serialize).collect(Collectors.toList());
            }
            meta.getEnchants().forEach((ench, level) ->
                    itemResult.enchantments.put(ench.getKey().getKey(), level));
        }
        updated.setResult(itemResult);

        try {
            plugin.getCraftManager().updateCraft(craftId, updated);
            Feedback.success(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft <white>" + craftId + "</white> guardado y registrado como </green><white>"
                            + CraftRecipe.typeLabel(type) + "</white><green>.</green> "
                            + "<click:run_command:'/vc menu'><gray>[</gray><yellow>Ver menú</yellow><gray>]</gray></click>")));
        } catch (Exception e) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error guardando: " + e.getMessage() + "</red>")));
            return;
        }

        player.closeInventory();
    }
}
