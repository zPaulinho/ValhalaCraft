package com.valhala.craft.gui;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.listener.CraftListener;
import com.valhala.craft.manager.MissionManager;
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
import java.util.Map;

/**
 * Menú visual de misiones: estado, progreso, recompensas y requisitos.
 * Se abre con {@code /vc misiones}.
 */
public class MissionListGUI {

    public static final int SIZE = 54;
    public static final int PREV_SLOT = 45;
    public static final int INFO_SLOT = 49;
    public static final int CLOSE_SLOT = 50;
    public static final int NEXT_SLOT = 53;
    private static final int PER_PAGE = 45;

    private final ValhalaCraftPlugin plugin;
    private final Player player;
    private final CraftListener listener;
    private final Inventory inventory;
    private final Map<Integer, String> missionSlots = new LinkedHashMap<>();
    private final List<String> ordered = new ArrayList<>();
    private int page;

    public MissionListGUI(ValhalaCraftPlugin plugin, Player player, CraftListener listener) {
        this.plugin = plugin;
        this.player = player;
        this.listener = listener;
        this.inventory = Bukkit.createInventory(null, SIZE,
                Text.deserialize("<b><color:#00FF30>Misiones</color></b>"));
        computeOrder();
        refresh();
    }

    private void computeOrder() {
        ordered.clear();
        ordered.addAll(plugin.getMissions().getDefinitions().values().stream()
                .filter(definition -> !definition.isHidden()
                        || plugin.getMissions().isCompleted(player, definition.getId()))
                .sorted(Comparator
                        .comparingInt(this::rank)
                        .thenComparing(MissionManager.MissionDefinition::getName,
                                String.CASE_INSENSITIVE_ORDER))
                .map(MissionManager.MissionDefinition::getId)
                .toList());
    }

    private int rank(MissionManager.MissionDefinition definition) {
        if (plugin.getMissions().isCompleted(player, definition.getId())) {
            return 2;
        }
        return plugin.getMissions().isLocked(player, definition.getId()) ? 1 : 0;
    }

    public void refresh() {
        computeOrder();
        missionSlots.clear();
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, null);
        }
        ItemStack filler = create(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < SIZE; i++) {
            inventory.setItem(i, filler);
        }

        int start = page * PER_PAGE;
        for (int i = 0; i < PER_PAGE; i++) {
            int index = start + i;
            if (index >= ordered.size()) {
                break;
            }
            String id = ordered.get(index);
            MissionManager.MissionDefinition definition = plugin.getMissions().getDefinition(id);
            if (definition == null) {
                continue;
            }
            inventory.setItem(i, createMissionItem(definition));
            missionSlots.put(i, id);
        }

        int maxPage = Math.max(1, (ordered.size() + PER_PAGE - 1) / PER_PAGE);
        inventory.setItem(PREV_SLOT, create(Material.ARROW, "&ePágina anterior",
                "&7Página &f" + (page + 1) + "&7/&f" + maxPage));
        inventory.setItem(NEXT_SLOT, create(Material.ARROW, "&ePágina siguiente",
                "&7Página &f" + (page + 1) + "&7/&f" + maxPage));
        inventory.setItem(INFO_SLOT, create(Material.BOOK, "&bResumen",
                "&7Misiones: &f" + ordered.size(),
                "&7Completadas: &a" + plugin.getMissions().completedCount(player),
                "",
                "&7Clic en una misión para ver",
                "&7su progreso y recompensas."));
        inventory.setItem(CLOSE_SLOT, create(Material.BARRIER, "&cCerrar",
                "&7Cierra el menú de misiones."));
    }

    private ItemStack createMissionItem(MissionManager.MissionDefinition definition) {
        boolean completed = plugin.getMissions().isCompleted(player, definition.getId());
        boolean locked = plugin.getMissions().isLocked(player, definition.getId());
        boolean started = plugin.getMissions().isStarted(player, definition.getId());

        Material material = Material.matchMaterial(definition.getIcon());
        if (material == null || material.isAir()) {
            material = completed ? Material.WRITTEN_BOOK : Material.BOOK;
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }

        String color = completed ? "<green>" : locked ? "<red>" : "<yellow>";
        String prefix = completed ? "✔ " : locked ? "🔒 " : started ? "▶ " : "";
        meta.displayName(Text.deserialize(color + "<bold>" + prefix + definition.getName() + "</bold>"
                + (completed ? " <dark_gray>·</dark_gray> <green>completada</green>"
                : started ? " <dark_gray>·</dark_gray> <gray>iniciada</gray>" : "")));

        List<Component> lore = new ArrayList<>();
        lore.add(Text.deserialize("<dark_gray>" + definition.getCategory() + "</dark_gray>"));
        if (!definition.getDescription().isBlank()) {
            lore.add(Text.deserialize("<gray>" + definition.getDescription() + "</gray>"));
        }
        lore.add(Component.empty());
        lore.add(Text.deserialize("<gray>Objetivo: <white>" + definition.goalLabel() + "</white>"));

        if (completed) {
            lore.add(Text.deserialize("<green>✔ Completada</green>"));
        } else if (locked) {
            lore.add(Text.deserialize("<red>🔒 Bloqueada</red>"));
            lore.add(Text.deserialize("<gray>Completa antes: <white>"
                    + String.join(", ", definition.getRequires()) + "</white>"));
        } else {
            lore.add(Text.deserialize("<gray>Progreso: "
                    + plugin.getMissions().progressBar(player, definition.getId())));
            lore.add(Text.deserialize(started
                    ? "<gray>Estado: <green>iniciada (el progreso cuenta)</green>"
                    : "<gray>Estado: <red>no iniciada</green> <dark_gray>·</dark_gray> "
                    + "<gray>clic derecho para iniciar/parar</gray>"));
        }

        if (definition.getRewardMoney() > 0 || definition.getRewardXp() > 0
                || !definition.getRewardItems().isEmpty()) {
            lore.add(Component.empty());
            lore.add(Text.deserialize("<gray>Recompensas:</gray>"));
            if (definition.getRewardMoney() > 0) {
                lore.add(Text.deserialize("  <gold>"
                        + EconomyHook.format(definition.getRewardMoney()) + "</gold>"));
            }
            if (definition.getRewardXp() > 0) {
                lore.add(Text.deserialize("  <green>" + definition.getRewardXp()
                        + " niveles</green>"));
            }
            for (String reward : definition.getRewardItems()) {
                lore.add(Text.deserialize("  <white>" + reward + "</white>"));
            }
        }

        List<String> crafts = plugin.getMissions().craftsRequiring(definition.getId());
        if (!crafts.isEmpty()) {
            lore.add(Component.empty());
            lore.add(Text.deserialize("<gray>Desbloquea: <white>"
                    + String.join(", ", crafts) + "</white>"));
        }

        lore.add(Component.empty());
        lore.add(Text.deserialize("<yellow>Clic: ver detalles</yellow>"));
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack create(Material material, String name, String... desc) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(Text.deserialize(name));
            if (desc.length > 0) {
                List<Component> lore = new ArrayList<>();
                for (String line : desc) {
                    lore.add(Text.deserialize(line));
                }
                meta.lore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    public void sendDetails(String missionId) {
        MissionManager.MissionDefinition definition = plugin.getMissions().getDefinition(missionId);
        if (definition == null) {
            return;
        }
        boolean completed = plugin.getMissions().isCompleted(player, missionId);
        boolean locked = plugin.getMissions().isLocked(player, missionId);

        player.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>" + definition.getName() + "</bold> <dark_gray>·</dark_gray> <gray>"
                        + definition.getCategory() + "</gray>")));
        if (!definition.getDescription().isBlank()) {
            player.sendMessage(Text.deserialize("  <gray>" + definition.getDescription() + "</gray>"));
        }
        player.sendMessage(Text.deserialize("  <gray>Objetivo:</gray> <white>"
                + definition.goalLabel() + "</white>"));
        if (completed) {
            player.sendMessage(Text.deserialize("  <green>✔ Completada</green>"));
        } else if (locked) {
            player.sendMessage(Text.deserialize("  <red>🔒 Bloqueada</red> <gray>· antes: </gray><white>"
                    + String.join(", ", definition.getRequires()) + "</white>"));
        } else {
            player.sendMessage(Text.deserialize("  <gray>Progreso:</gray> "
                    + plugin.getMissions().progressBar(player, missionId)));
        }
        List<String> crafts = plugin.getMissions().craftsRequiring(missionId);
        if (!crafts.isEmpty()) {
            player.sendMessage(Text.deserialize("  <gray>Desbloquea:</gray> <white>"
                    + String.join(", ", crafts) + "</white>"));
        }
        player.playSound(player.getLocation(), "ui.button.click", 1f, 1.3f);
    }

    public void previousPage() {
        if (page > 0) {
            page--;
            refresh();
        }
    }

    public void nextPage() {
        int maxPage = Math.max(1, (ordered.size() + PER_PAGE - 1) / PER_PAGE);
        if (page + 1 < maxPage) {
            page++;
            refresh();
        }
    }

    public String getMissionAt(int slot) {
        return missionSlots.get(slot);
    }

    public void open() {
        refresh();
        listener.registerMissionMenu(player, this);
        player.openInventory(inventory);
    }

    public Inventory getInventory() {
        return inventory;
    }

    public Player getPlayer() {
        return player;
    }
}
