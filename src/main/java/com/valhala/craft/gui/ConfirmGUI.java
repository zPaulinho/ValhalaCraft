package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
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
import java.util.List;

/** Confirmación antes de eliminar un craft. */
public class ConfirmGUI {

    public static final int SIZE = 27;
    public static final int CONFIRM_SLOT = 11;
    public static final int ITEM_SLOT = 13;
    public static final int CANCEL_SLOT = 15;

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener listener;
    private final CraftListGUI menu;
    private final String craftId;
    private final Inventory inventory;

    public ConfirmGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener,
                      CraftListGUI menu, String craftId) {
        this.plugin = plugin;
        this.player = player;
        this.listener = listener;
        this.menu = menu;
        this.craftId = craftId;
        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<bold>¿Eliminar craft?</bold>"));
        setup();
    }

    private void setup() {
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.displayName(Component.empty());
            fillerMeta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, filler);
        }

        CraftRecipe recipe = plugin.getCraftManager().getCraft(craftId);
        ItemStack preview;
        if (recipe != null && recipe.validate() == null) {
            preview = recipe.getResult().toItemStack();
        } else {
            preview = new ItemStack(Material.BARRIER);
        }
        ItemMeta previewMeta = preview.getItemMeta();
        if (previewMeta != null) {
            List<Component> lore = new ArrayList<>();
            lore.add(Text.deserialize("<gray>Craft: <white>" + craftId + "</white>"));
            lore.add(Text.deserialize("<gray>Esta acción se puede deshacer</gray>"));
            lore.add(Text.deserialize("<gray>con <white>/vc deshacer</white>.</gray>"));
            previewMeta.lore(lore);
            preview.setItemMeta(previewMeta);
        }
        inventory.setItem(ITEM_SLOT, preview);

        inventory.setItem(CONFIRM_SLOT, create(Material.LIME_WOOL, "<bold><green>Sí, eliminar</green></bold>",
                "<gray>Borra el craft y su archivo</gray>", "<gray>.yml del disco.</gray>"));
        inventory.setItem(CANCEL_SLOT, create(Material.RED_WOOL, "<bold><red>Cancelar</red></bold>",
                "<gray>Vuelve al menú sin borrar nada.</gray>"));
    }

    private ItemStack create(Material material, String name, String... desc) {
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

    public void open() {
        listener.registerConfirm(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public String getCraftId() {
        return craftId;
    }

    public CraftListGUI getMenu() {
        return menu;
    }

    public Player getPlayer() {
        return player;
    }
}
