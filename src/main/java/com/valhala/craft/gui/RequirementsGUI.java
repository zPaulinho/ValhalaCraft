package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.listener.CraftListener;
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
 * Editor de requisitos de desbloqueo de un craft: dinero, nivel, permiso,
 * misión e ítems. Nada se gasta: solo se comprueba para desbloquear.
 */
public class RequirementsGUI {

    public static final int SIZE = 27;
    public static final int MONEY_SLOT = 10;
    public static final int LEVEL_SLOT = 12;
    public static final int PERMISSION_SLOT = 14;
    public static final int MISSION_SLOT = 16;
    public static final int ITEMS_SLOT = 22;
    public static final int INFO_SLOT = 24;
    public static final int BACK_SLOT = 26;

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener listener;
    private final CraftGUI editor;
    private final Inventory inventory;

    public RequirementsGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener, CraftGUI editor) {
        this.plugin = plugin;
        this.player = player;
        this.listener = listener;
        this.editor = editor;
        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<b><color:#00FF30>Requisitos</color></b> <dark_gray>·</dark_gray> <white>"
                        + editor.getCraftId() + "</white>"));
        refresh();
    }

    public CraftRequirements requirements() {
        return editor.getRecipe().getRequirements();
    }

    public void refresh() {
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, null);
        }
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

        CraftRequirements requirements = requirements();
        double money = requirements.getMoney();
        int level = requirements.getLevel();
        String permission = requirements.getPermission();
        String mission = requirements.getMission();

        inventory.setItem(MONEY_SLOT, create(Material.GOLD_INGOT, "&6Dinero necesario",
                "&7Debe tener al menos: &f" + EconomyHook.format(money),
                "&7No se gasta: solo se comprueba.",
                "",
                "&eClic izq: &7+100",
                "&eClic der: &7-100",
                "&eShift izq: &7+1000",
                "&eShift der: &7poner a 0",
                EconomyHook.isAvailable() ? "&aVault conectado" : "&cVault no disponible"));

        inventory.setItem(LEVEL_SLOT, create(Material.EXPERIENCE_BOTTLE, "&aNivel necesario",
                "&7Nivel mínimo: &f" + level,
                "&7No se quitan niveles: solo se comprueba.",
                "",
                "&eClic izq: &7+1",
                "&eClic der: &7-1",
                "&eShift izq: &7+10",
                "&eShift der: &7poner a 0"));

        inventory.setItem(PERMISSION_SLOT, create(Material.PAPER, "&bPermiso",
                "&7Actual: " + (permission == null || permission.isBlank()
                        ? "&8ninguno" : "&f" + permission),
                "",
                "&eClic: &7escribir el permiso en el chat",
                "&7Escribe &fninguno&7 para quitarlo."));

        inventory.setItem(MISSION_SLOT, create(Material.WRITTEN_BOOK, "&dMisión previa",
                "&7Actual: " + (mission == null || mission.isBlank()
                        ? "&8ninguna" : "&f" + mission),
                "",
                "&eClic: &7elegir una misión en el chat",
                "&7Escribe &fninguno&7 para quitarla."));

        inventory.setItem(ITEMS_SLOT, create(Material.CHEST, "&eÍtems a llevar",
                "&7Cantidad: &f" + requirements.getItems().size(),
                "&7No se entregan: solo se comprueba",
                "&7que los lleve encima.",
                "",
                "&eClic: &7editar los ítems"));

        inventory.setItem(INFO_SLOT, create(Material.BOOK, "&fResumen",
                "&7Dinero: &f" + EconomyHook.format(money),
                "&7Nivel: &f" + level,
                "&7Permiso: &f" + (permission == null ? "-" : permission),
                "&7Misión: &f" + (mission == null ? "-" : mission),
                "&7Ítems: &f" + requirements.getItems().size(),
                "",
                "&7Los requisitos solo desbloquean:",
                "&7no se gasta nada al craftear.",
                "&7Se comprueban en mesa, forja,",
                "&7horno, ahumador, alto horno,",
                "&7cortapiedras y fogata."));

        inventory.setItem(BACK_SLOT, create(Material.ARROW, "&aVolver al editor",
                "&7Guarda los requisitos y vuelve",
                "&7a la cuadrícula 3x3."));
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

    // --- Edición ---

    public void adjustMoney(double delta) {
        CraftRequirements requirements = requirements();
        requirements.setMoney(Math.max(0, requirements.getMoney() + delta));
        Feedback.click(player);
        refresh();
    }

    public void adjustLevel(int delta) {
        CraftRequirements requirements = requirements();
        requirements.setLevel(Math.max(0, requirements.getLevel() + delta));
        Feedback.click(player);
        refresh();
    }

    public void setPermission(String value) {
        requirements().setPermission(value);
        Feedback.success(player);
        refresh();
    }

    public void setMission(String value) {
        requirements().setMission(value);
        Feedback.success(player);
        refresh();
    }

    /** Vuelve al editor conservando los cambios. */
    public void backToEditor() {
        editor.refreshRequirements();
        editor.open();
    }

    public void open() {
        refresh();
        listener.registerRequirements(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public CraftGUI getEditor() {
        return editor;
    }

    public Player getPlayer() {
        return player;
    }

    public CraftListener getListener() {
        return listener;
    }

    public ValhalaCraftPlugin getPlugin() {
        return plugin;
    }
}
