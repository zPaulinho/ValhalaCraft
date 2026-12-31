package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.listener.CraftListener;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.CraftRequirements;
import com.valhala.craft.util.Feedback;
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
import java.util.List;

/**
 * Editor de los ítems que el jugador debe llevar para desbloquear el craft.
 *
 * <p>No se mueven ítems reales: con un ítem en el cursor se pulsa un slot
 * vacío para añadirlo como requisito, y se pulsa un requisito para quitarlo.
 * Los ítems no se entregan al craftear.</p>
 */
public class RequirementItemsGUI {

    public static final int SIZE = 27;
    public static final int ITEM_SLOTS = 18;
    public static final int SAVE_SLOT = 22;
    public static final int BACK_SLOT = 26;

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener listener;
    private final CraftGUI editor;
    private final RequirementsGUI parent;
    private final Inventory inventory;
    private final List<CraftRequirements.RequiredItem> draft = new ArrayList<>();

    public RequirementItemsGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener,
                               CraftGUI editor, RequirementsGUI parent) {
        this.plugin = plugin;
        this.player = player;
        this.listener = listener;
        this.editor = editor;
        this.parent = parent;
        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<b><color:#00FF30>Ítems requeridos</color></b>"));
        loadDraft();
        refresh();
    }

    private void loadDraft() {
        draft.clear();
        for (CraftRequirements.RequiredItem item : editor.getRecipe().getRequirements().getItems()) {
            draft.add(item.copy());
        }
    }

    public void refresh() {
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, null);
        }

        for (int i = 0; i < ITEM_SLOTS; i++) {
            if (i < draft.size()) {
                CraftRequirements.RequiredItem required = draft.get(i);
                ItemStack icon = CraftRecipe.buildItem(required.getMaterial(), required.getAmount());
                if (icon == null) {
                    icon = new ItemStack(Material.BARRIER);
                }
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    List<Component> lore = new ArrayList<>();
                    lore.add(Text.deserialize("<gray>Material: <white>" + required.getMaterial() + "</white>"));
                    lore.add(Text.deserialize("<gray>Cantidad: <white>" + required.getAmount() + "</white>"));
                    lore.add(Text.deserialize("<gray>Se comprueba, no se entrega."));
                    lore.add(Component.empty());
                    lore.add(Text.deserialize("<yellow>Clic: quitar este requisito"));
                    meta.lore(lore);
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                    icon.setItemMeta(meta);
                }
                inventory.setItem(i, icon);
            } else {
                inventory.setItem(i, create(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "&7Slot libre",
                        "&7Pon un ítem en el cursor",
                        "&7y pulsa aquí para añadirlo.",
                        "&7Se usa la cantidad del stack."));
            }
        }

        for (int i = ITEM_SLOTS; i < SIZE; i++) {
            inventory.setItem(i, create(Material.GRAY_STAINED_GLASS_PANE, " "));
        }

        inventory.setItem(SAVE_SLOT, create(Material.LIME_WOOL, "&aGuardar ítems",
                "&7Guarda los ítems de arriba",
                "&7y vuelve a los requisitos."));
        inventory.setItem(BACK_SLOT, create(Material.RED_WOOL, "&cCancelar",
                "&7Vuelve sin cambiar los ítems."));
    }

    private ItemStack create(Material material, String name, String... desc) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<Component> lore = new ArrayList<>();
            for (String line : desc) {
                lore.add(line.isEmpty() ? Component.empty() : Text.deserialize(line));
            }
            meta.displayName(Text.deserialize(name));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    /** Añade un requisito a partir del ítem del cursor. */
    public void addFromCursor(ItemStack cursor) {
        if (cursor == null || cursor.getType() == Material.AIR || draft.size() >= ITEM_SLOTS) {
            Feedback.error(player);
            return;
        }
        String material = CraftRecipe.materialId(cursor);
        int amount = Math.max(1, Math.min(64, cursor.getAmount()));
        for (CraftRequirements.RequiredItem existing : draft) {
            if (existing.getMaterial().equalsIgnoreCase(material)) {
                existing.setAmount(Math.min(64, existing.getAmount() + amount));
                Feedback.success(player);
                refresh();
                return;
            }
        }
        draft.add(new CraftRequirements.RequiredItem(material, amount));
        Feedback.click(player);
        refresh();
    }

    public void removeAt(int index) {
        if (index < 0 || index >= draft.size()) {
            return;
        }
        draft.remove(index);
        Feedback.click(player);
        refresh();
    }

    public void saveAndBack() {
        CraftRequirements requirements = editor.getRecipe().getRequirements();
        requirements.getItems().clear();
        for (CraftRequirements.RequiredItem item : draft) {
            requirements.getItems().add(item.copy());
        }
        Feedback.success(player);
        parent.open();
    }

    public void open() {
        listener.registerRequirementItems(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public RequirementsGUI getParent() {
        return parent;
    }

    public Player getPlayer() {
        return player;
    }
}
