package com.valhala.craft.util;

import com.valhala.craft.ValhalaCraftPlugin;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;

/**
 * Tema de colores y materiales de la GUI de ValhalaCraft.
 *
 * <p>Se carga desde {@code plugins/ValhalaCraft/gui.yml} (copiado desde
 * {@code gui.yml} embalado si no existe). Permite personalizar los colores
 * de botones, relleno, textos y materiales por idioma del servidor.</p>
 */
public final class GuiTheme {

    /** Material del relleno de fondo de las GUI. */
    public Material fillerMaterial = Material.BLACK_STAINED_GLASS_PANE;
    /** Material de los placeholders de cuadrícula vacía. */
    public Material gridPlaceholderMaterial = Material.GRAY_STAINED_GLASS_PANE;
    /** Material del slot de resultado vacío. */
    public Material resultPlaceholderMaterial = Material.YELLOW_STAINED_GLASS_PANE;

    /** Color del texto del título de la GUI de edición. */
    public String editorTitleColor = "#00FF30";
    /** Color del texto del título del menú de crafts. */
    public String listTitleColor = "#FFFFFF";
    /** Color del botón guardar. */
    public String buttonSaveColor = "&a";
    /** Color del botón cancelar. */
    public String buttonCancelColor = "&c";
    /** Color del botón borrar todo. */
    public String buttonClearColor = "&e";
    /** Color del botón tipo. */
    public String buttonTypeColor = "&9";
    /** Color del botón requisitos. */
    public String buttonRequirementsColor = "&d";
    /** Color del botón crear. */
    public String buttonCreateColor = "&a";
    /** Color del botón cerrar. */
    public String buttonCloseColor = "&c";
    /** Color del texto general de lore. */
    public String loreColor = "&7";
    /** Color del texto de error en lore. */
    public String errorColor = "&c";
    /** Color del texto de éxito en lore. */
    public String successColor = "&a";
    /** Color del texto de información en lore. */
    public String infoColor = "&f";

    private GuiTheme() {
    }

    /** Carga el tema desde {@code gui.yml} o usa valores por defecto. */
    public static GuiTheme load(ValhalaCraftPlugin plugin) {
        GuiTheme theme = new GuiTheme();
        var config = plugin.getConfig();

        theme.fillerMaterial = Material.matchMaterial(
                config.getString("gui.theme.filler-material", "BLACK_STAINED_GLASS_PANE"))
                != null ? Material.matchMaterial(config.getString("gui.theme.filler-material"))
                : Material.BLACK_STAINED_GLASS_PANE;
        theme.gridPlaceholderMaterial = Material.matchMaterial(
                config.getString("gui.theme.grid-placeholder-material", "GRAY_STAINED_GLASS_PANE"))
                != null ? Material.matchMaterial(config.getString("gui.theme.grid-placeholder-material"))
                : Material.GRAY_STAINED_GLASS_PANE;
        theme.resultPlaceholderMaterial = Material.matchMaterial(
                config.getString("gui.theme.result-placeholder-material", "YELLOW_STAINED_GLASS_PANE"))
                != null ? Material.matchMaterial(config.getString("gui.theme.result-placeholder-material"))
                : Material.YELLOW_STAINED_GLASS_PANE;

        theme.editorTitleColor = config.getString("gui.theme.editor-title-color", "#00FF30");
        theme.listTitleColor = config.getString("gui.theme.list-title-color", "#FFFFFF");
        theme.buttonSaveColor = config.getString("gui.theme.button-save-color", "&a");
        theme.buttonCancelColor = config.getString("gui.theme.button-cancel-color", "&c");
        theme.buttonClearColor = config.getString("gui.theme.button-clear-color", "&e");
        theme.buttonTypeColor = config.getString("gui.theme.button-type-color", "&9");
        theme.buttonRequirementsColor = config.getString("gui.theme.button-requirements-color", "&d");
        theme.buttonCreateColor = config.getString("gui.theme.button-create-color", "&a");
        theme.buttonCloseColor = config.getString("gui.theme.button-close-color", "&c");
        theme.loreColor = config.getString("gui.theme.lore-color", "&7");
        theme.errorColor = config.getString("gui.theme.error-color", "&c");
        theme.successColor = config.getString("gui.theme.success-color", "&a");
        theme.infoColor = config.getString("gui.theme.info-color", "&f");

        return theme;
    }

    /**
     * Crea un ItemStack de relleno con el material y color del tema.
     */
    public ItemStack createFiller() {
        ItemStack item = new ItemStack(fillerMaterial);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Component.empty());
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Crea un placeholder de cuadrícula vacía con el material del tema.
     */
    public ItemStack createGridPlaceholder(String label) {
        ItemStack item = new ItemStack(gridPlaceholderMaterial);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.deserialize(loreColor + label));
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Crea un placeholder de resultado vacío con el material del tema.
     */
    public ItemStack createResultPlaceholder(String label) {
        ItemStack item = new ItemStack(resultPlaceholderMaterial);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.deserialize(loreColor + label));
            item.setItemMeta(meta);
        }
        return item;
    }

    /**
     * Crea un botón con el material y color del tema.
     */
    public ItemStack createButton(Material material, String nameColor, String name, String... desc) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            java.util.List<Component> lore = new java.util.ArrayList<>();
            for (String line : desc) {
                lore.add(Text.deserialize(loreColor + line));
            }
            meta.displayName(Text.deserialize(nameColor + name));
            meta.lore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }
}
