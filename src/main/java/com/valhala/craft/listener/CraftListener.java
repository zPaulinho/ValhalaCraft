package com.valhala.craft.listener;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.gui.ConfirmGUI;
import com.valhala.craft.gui.CraftGUI;
import com.valhala.craft.gui.CraftListGUI;
import com.valhala.craft.gui.MissionListGUI;
import com.valhala.craft.gui.RequirementItemsGUI;
import com.valhala.craft.gui.RequirementsGUI;
import com.valhala.craft.manager.MissionManager;
import com.valhala.craft.util.Feedback;
import com.valhala.craft.util.Text;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Gestiona los clics dentro de la GUI de edición, del menú de crafts, de la
 * confirmación de borrado y del editor de requisitos, además de la entrada de
 * texto para buscar, permisos y misiones.
 */
public class CraftListener implements Listener {

    private final ValhalaCraftPlugin plugin;
    private final Map<UUID, CraftGUI> openGuis = new WeakHashMap<>();
    private final Map<UUID, CraftListGUI> openMenus = new WeakHashMap<>();
    private final Map<UUID, ConfirmGUI> openConfirms = new WeakHashMap<>();
    private final Map<UUID, RequirementsGUI> openRequirements = new WeakHashMap<>();
    private final Map<UUID, RequirementItemsGUI> openRequirementItems = new WeakHashMap<>();
    private final Map<UUID, MissionListGUI> openMissionMenus = new WeakHashMap<>();
    private final Map<UUID, PendingText> pendingText = new HashMap<>();
    private final Set<UUID> awaitingSearch = new HashSet<>();

    private record PendingText(RequirementsGUI gui, String field) {
    }

    public CraftListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    // --- Registro de GUIs ---

    public void registerGUI(Player player, CraftGUI gui) {
        openGuis.put(player.getUniqueId(), gui);
        openMenus.remove(player.getUniqueId());
        openConfirms.remove(player.getUniqueId());
        openRequirements.remove(player.getUniqueId());
        openRequirementItems.remove(player.getUniqueId());
        openMissionMenus.remove(player.getUniqueId());
    }

    public void unregisterGUI(Player player) {
        openGuis.remove(player.getUniqueId());
    }

    public CraftGUI getGUI(Player player) {
        return openGuis.get(player.getUniqueId());
    }

    public void registerMenu(Player player, CraftListGUI menu) {
        openMenus.put(player.getUniqueId(), menu);
        openGuis.remove(player.getUniqueId());
        openConfirms.remove(player.getUniqueId());
        openRequirements.remove(player.getUniqueId());
        openRequirementItems.remove(player.getUniqueId());
    }

    public void unregisterMenu(Player player) {
        openMenus.remove(player.getUniqueId());
    }

    public CraftListGUI getMenu(Player player) {
        return openMenus.get(player.getUniqueId());
    }

    public void registerConfirm(Player player, ConfirmGUI confirm) {
        openConfirms.put(player.getUniqueId(), confirm);
        openMenus.remove(player.getUniqueId());
        openGuis.remove(player.getUniqueId());
        openRequirements.remove(player.getUniqueId());
        openRequirementItems.remove(player.getUniqueId());
    }

    public void registerRequirements(Player player, RequirementsGUI gui) {
        openRequirements.put(player.getUniqueId(), gui);
        openRequirementItems.remove(player.getUniqueId());
        openGuis.remove(player.getUniqueId());
        openMenus.remove(player.getUniqueId());
        openConfirms.remove(player.getUniqueId());
        openMissionMenus.remove(player.getUniqueId());
    }

    public void registerRequirementItems(Player player, RequirementItemsGUI gui) {
        openRequirementItems.put(player.getUniqueId(), gui);
        openRequirements.remove(player.getUniqueId());
        openGuis.remove(player.getUniqueId());
        openMenus.remove(player.getUniqueId());
        openConfirms.remove(player.getUniqueId());
        openMissionMenus.remove(player.getUniqueId());
    }

    public void registerMissionMenu(Player player, MissionListGUI menu) {
        openMissionMenus.put(player.getUniqueId(), menu);
        openGuis.remove(player.getUniqueId());
        openMenus.remove(player.getUniqueId());
        openConfirms.remove(player.getUniqueId());
        openRequirements.remove(player.getUniqueId());
        openRequirementItems.remove(player.getUniqueId());
    }

    public RequirementsGUI getRequirements(Player player) {
        return openRequirements.get(player.getUniqueId());
    }

    // --- Eventos ---

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        CraftGUI gui = openGuis.get(player.getUniqueId());
        if (gui != null && event.getInventory().equals(gui.getInventory())) {
            handleGuiClick(player, gui, event);
            return;
        }

        RequirementsGUI requirements = openRequirements.get(player.getUniqueId());
        if (requirements != null && event.getInventory().equals(requirements.getInventory())) {
            handleRequirementsClick(player, requirements, event);
            return;
        }

        RequirementItemsGUI items = openRequirementItems.get(player.getUniqueId());
        if (items != null && event.getInventory().equals(items.getInventory())) {
            handleRequirementItemsClick(player, items, event);
            return;
        }

        MissionListGUI missionMenu = openMissionMenus.get(player.getUniqueId());
        if (missionMenu != null && event.getInventory().equals(missionMenu.getInventory())) {
            handleMissionMenuClick(player, missionMenu, event);
            return;
        }

        ConfirmGUI confirm = openConfirms.get(player.getUniqueId());
        if (confirm != null && event.getInventory().equals(confirm.getInventory())) {
            handleConfirmClick(player, confirm, event);
            return;
        }

        CraftListGUI menu = openMenus.get(player.getUniqueId());
        if (menu != null && event.getInventory().equals(menu.getInventory())) {
            handleMenuClick(player, menu, event);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (matches(event.getInventory(), player, openGuis, openMenus, openConfirms,
                openRequirements, openRequirementItems, openMissionMenus)) {
            event.setCancelled(true);
        }
    }

    private boolean matches(Inventory inventory, Player player,
                            Map<UUID, CraftGUI> guis, Map<UUID, CraftListGUI> menus,
                            Map<UUID, ConfirmGUI> confirms, Map<UUID, RequirementsGUI> requirements,
                            Map<UUID, RequirementItemsGUI> items,
                            Map<UUID, MissionListGUI> missionMenus) {
        CraftGUI gui = guis.get(player.getUniqueId());
        if (gui != null && gui.getInventory().equals(inventory)) {
            return true;
        }
        CraftListGUI menu = menus.get(player.getUniqueId());
        if (menu != null && menu.getInventory().equals(inventory)) {
            return true;
        }
        ConfirmGUI confirm = confirms.get(player.getUniqueId());
        if (confirm != null && confirm.getInventory().equals(inventory)) {
            return true;
        }
        RequirementsGUI requirement = requirements.get(player.getUniqueId());
        if (requirement != null && requirement.getInventory().equals(inventory)) {
            return true;
        }
        RequirementItemsGUI itemGui = items.get(player.getUniqueId());
        if (itemGui != null && itemGui.getInventory().equals(inventory)) {
            return true;
        }
        MissionListGUI missionMenu = missionMenus.get(player.getUniqueId());
        return missionMenu != null && missionMenu.getInventory().equals(inventory);
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        openGuis.remove(uuid);
        openMenus.remove(uuid);
        openConfirms.remove(uuid);
        openRequirements.remove(uuid);
        openRequirementItems.remove(uuid);
        pendingText.remove(uuid);
        awaitingSearch.remove(uuid);
        openMissionMenus.remove(uuid);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        Player player = (Player) event.getPlayer();
        Inventory closed = event.getInventory();
        UUID uuid = player.getUniqueId();

        CraftGUI gui = openGuis.get(uuid);
        if (gui != null && gui.getInventory().equals(closed)) {
            openGuis.remove(uuid);
        }
        CraftListGUI menu = openMenus.get(uuid);
        if (menu != null && menu.getInventory().equals(closed)) {
            openMenus.remove(uuid);
        }
        ConfirmGUI confirm = openConfirms.get(uuid);
        if (confirm != null && confirm.getInventory().equals(closed)) {
            openConfirms.remove(uuid);
        }
        RequirementsGUI requirements = openRequirements.get(uuid);
        if (requirements != null && requirements.getInventory().equals(closed)) {
            openRequirements.remove(uuid);
        }
        RequirementItemsGUI items = openRequirementItems.get(uuid);
        if (items != null && items.getInventory().equals(closed)) {
            openRequirementItems.remove(uuid);
        }
        MissionListGUI missionMenu = openMissionMenus.get(uuid);
        if (missionMenu != null && missionMenu.getInventory().equals(closed)) {
            openMissionMenus.remove(uuid);
        }
    }

    // --- Entrada de texto por chat ---

    /** Prepara al jugador para escribir el texto de búsqueda en el chat. */
    public void beginSearch(Player player) {
        awaitingSearch.add(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(plugin.prefix().append(Text.deserialize(
                "<gray>Escribe en el chat el texto a buscar, o </gray><white>cancelar</white><gray>.</gray>")));
    }

    public void requestPermission(Player player, RequirementsGUI gui) {
        pendingText.put(player.getUniqueId(), new PendingText(gui, "permission"));
        player.closeInventory();
        player.sendMessage(plugin.prefix().append(Text.deserialize(
                "<gray>Escribe el </gray><white>permiso</white><gray> que se exigirá, "
                        + "o </gray><white>ninguno</white><gray> para quitarlo.</gray>")));
    }

    public void requestMission(Player player, RequirementsGUI gui) {
        pendingText.put(player.getUniqueId(), new PendingText(gui, "mission"));
        player.closeInventory();
        player.sendMessage(plugin.prefix().append(Text.deserialize(
                "<gray>Escribe el </gray><white>ID de la misión</white><gray>, "
                        + "o </gray><white>ninguno</white><gray> para quitarla.</gray>")));

        Map<String, MissionManager.MissionDefinition> definitions =
                plugin.getMissions().getDefinitions();
        if (definitions.isEmpty()) {
            player.sendMessage(Text.deserialize(
                    "  <gray>No hay misiones definidas. Créalas en </gray>"
                            + "<white>missions.yml</white><gray> y usa </gray>"
                            + "<white>/vc mision recargar</white><gray>.</gray>"));
            return;
        }
        StringBuilder available = new StringBuilder();
        for (String id : definitions.keySet()) {
            if (!available.isEmpty()) {
                available.append("<gray>, </gray>");
            }
            available.append("<white>").append(id).append("</white>");
        }
        player.sendMessage(Text.deserialize("  <gray>Disponibles: </gray>" + available));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        PendingText pending = pendingText.remove(uuid);
        if (pending != null) {
            event.setCancelled(true);
            String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
            Bukkit.getScheduler().runTask(plugin, () -> applyText(player, pending, message));
            return;
        }

        if (!awaitingSearch.remove(uuid)) {
            return;
        }

        String message = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        if (message.startsWith("/")) {
            return;
        }

        event.setCancelled(true);
        String filter = message.equalsIgnoreCase("cancelar") || message.equals("-") ? "" : message;
        Bukkit.getScheduler().runTask(plugin, () ->
                new CraftListGUI(plugin, player, this, filter).open());
    }

    private void applyText(Player player, PendingText pending, String message) {
        RequirementsGUI gui = pending.gui();
        if (message.equalsIgnoreCase("cancelar") || message.equals("-") || message.isBlank()) {
            gui.open();
            return;
        }
        boolean clear = message.equalsIgnoreCase("ninguno")
                || message.equalsIgnoreCase("none")
                || message.equalsIgnoreCase("nada");
        if ("permission".equals(pending.field())) {
            gui.setPermission(clear ? null : message.trim().toLowerCase(java.util.Locale.ROOT));
        } else {
            gui.setMission(clear ? null : message.trim().toLowerCase(java.util.Locale.ROOT));
        }
        gui.open();
    }

    // --- GUI de edición ---

    private void handleGuiClick(Player player, CraftGUI gui, InventoryClickEvent event) {
        event.setCancelled(true);

        int rawSlot = event.getRawSlot();
        if (rawSlot < 0) {
            return;
        }

        int size = gui.getInventory().getSize();
        if (rawSlot >= size) {
            handlePlayerInventoryClick(player, gui, event);
            return;
        }

        switch (rawSlot) {
            case CraftGUI.BUTTON_SAVE -> gui.saveAndClose();
            case CraftGUI.BUTTON_CANCEL -> {
                Feedback.click(player);
                player.closeInventory();
            }
            case CraftGUI.BUTTON_TYPE -> {
                gui.toggleType();
                Feedback.click(player);
                player.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<gray>Tipo cambiado a </gray><white>" + gui.getRecipe().getType() + "</white>")));
            }
            case CraftGUI.BUTTON_CLEAR -> {
                gui.clearAll();
                Feedback.click(player);
                player.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<gray>Cuadrícula y resultado borrados.</gray>")));
            }
            case CraftGUI.BUTTON_REQUIREMENTS -> {
                Feedback.click(player);
                new RequirementsGUI(plugin, player, this, gui).open();
            }
            case CraftGUI.BUTTON_HELP -> {
                Feedback.click(player);
                sendGuiHelp(player);
            }
            default -> {
                if (gui.isEditableSlot(rawSlot)) {
                    handleEditableSlot(player, gui, rawSlot, event);
                }
            }
        }
    }

    private void handlePlayerInventoryClick(Player player, CraftGUI gui, InventoryClickEvent event) {
        if (!event.isShiftClick()) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        if (current == null || current.getType() == Material.AIR) {
            return;
        }

        for (int slot : gui.activeSlots()) {
            if (isEmptyOrUi(gui, gui.getInventory().getItem(slot))) {
                gui.getInventory().setItem(slot, current.clone());
                event.setCurrentItem(null);
                player.updateInventory();
                Feedback.click(player);
                return;
            }
        }

        if (isEmptyOrUi(gui, gui.getInventory().getItem(CraftGUI.RESULT_SLOT))) {
            gui.getInventory().setItem(CraftGUI.RESULT_SLOT, current.clone());
            event.setCurrentItem(null);
            player.updateInventory();
            Feedback.click(player);
        }
    }

    private boolean isEmptyOrUi(CraftGUI gui, ItemStack item) {
        return item == null || item.getType() == Material.AIR || gui.isUiItem(item);
    }

    private void handleEditableSlot(Player player, CraftGUI gui, int slot, InventoryClickEvent event) {
        ItemStack current = gui.getInventory().getItem(slot);
        boolean empty = isEmptyOrUi(gui, current);

        ItemStack cursor = event.getCursor();
        boolean cursorEmpty = cursor == null || cursor.getType() == Material.AIR;

        // Shift-click: devolver el item al jugador
        if (event.isShiftClick()) {
            if (!empty) {
                gui.getInventory().setItem(slot, gui.placeholderFor(slot));
                var leftover = player.getInventory().addItem(current.clone());
                if (!leftover.isEmpty()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), current.clone());
                }
            }
            player.updateInventory();
            Feedback.click(player);
            return;
        }

        // Clic derecho
        if (event.isRightClick()) {
            if (!cursorEmpty) {
                if (empty) {
                    ItemStack one = cursor.clone();
                    one.setAmount(1);
                    gui.getInventory().setItem(slot, one);
                }
                int remaining = cursor.getAmount() - 1;
                if (remaining <= 0) {
                    event.setCursor(null);
                } else {
                    ItemStack next = cursor.clone();
                    next.setAmount(remaining);
                    event.setCursor(next);
                }
            } else if (!empty) {
                int amount = current.getAmount();
                if (amount > 1) {
                    ItemStack next = current.clone();
                    next.setAmount(amount - 1);
                    gui.getInventory().setItem(slot, next);
                } else {
                    gui.getInventory().setItem(slot, gui.placeholderFor(slot));
                }
            }
            player.updateInventory();
            Feedback.click(player);
            return;
        }

        // Clic izquierdo
        if (!cursorEmpty) {
            if (empty) {
                gui.getInventory().setItem(slot, cursor.clone());
                event.setCursor(null);
            } else {
                gui.getInventory().setItem(slot, cursor.clone());
                event.setCursor(current.clone());
            }
        } else if (!empty) {
            event.setCursor(current.clone());
            gui.getInventory().setItem(slot, gui.placeholderFor(slot));
        }
        player.updateInventory();
        Feedback.click(player);
    }

    private void sendGuiHelp(Player player) {
        player.sendMessage(plugin.prefix().append(Text.deserialize("<bold>¿Cómo crear un craft?</bold>")));
        player.sendMessage(Text.deserialize("  <gray>1.</gray> <white>Coloca los ingredientes</white> <gray>en la cuadrícula 3x3.</gray>"));
        player.sendMessage(Text.deserialize("  <gray>2.</gray> <white>Pon el resultado</white> <gray>en el slot amarillo de la derecha.</gray>"));
        player.sendMessage(Text.deserialize("  <gray>3.</gray> <white>Ajusta los requisitos</white> <gray>(dinero, nivel, permiso, misión, ítems).</gray>"));
        player.sendMessage(Text.deserialize("  <gray>4.</gray> <white>Pulsa Guardar</white> <gray>y el craft se registrará en la mesa de crafteo.</gray>"));
        player.sendMessage(Text.deserialize("  <gray>Clic derecho:</gray> <white>quitar 1</white> <dark_gray>·</dark_gray> "
                + "<gray>Shift-clic:</gray> <white>devolver el item</white>"));
    }

    // --- Editor de requisitos ---

    private void handleRequirementsClick(Player player, RequirementsGUI gui, InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getRawSlot();

        switch (slot) {
            case RequirementsGUI.MONEY_SLOT -> {
                if (event.isShiftClick() && event.isRightClick()) {
                    gui.adjustMoney(-gui.requirements().getMoney());
                } else if (event.isShiftClick()) {
                    gui.adjustMoney(1000);
                } else if (event.isRightClick()) {
                    gui.adjustMoney(-100);
                } else {
                    gui.adjustMoney(100);
                }
            }
            case RequirementsGUI.LEVEL_SLOT -> {
                if (event.isShiftClick() && event.isRightClick()) {
                    gui.adjustLevel(-gui.requirements().getLevel());
                } else if (event.isShiftClick()) {
                    gui.adjustLevel(10);
                } else if (event.isRightClick()) {
                    gui.adjustLevel(-1);
                } else {
                    gui.adjustLevel(1);
                }
            }
            case RequirementsGUI.PERMISSION_SLOT -> {
                Feedback.click(player);
                requestPermission(player, gui);
            }
            case RequirementsGUI.MISSION_SLOT -> {
                Feedback.click(player);
                requestMission(player, gui);
            }
            case RequirementsGUI.ITEMS_SLOT -> {
                Feedback.click(player);
                new RequirementItemsGUI(plugin, player, this, gui.getEditor(), gui).open();
            }
            case RequirementsGUI.INFO_SLOT -> Feedback.click(player);
            case RequirementsGUI.BACK_SLOT -> gui.backToEditor();
            default -> {
            }
        }
    }

    private void handleRequirementItemsClick(Player player, RequirementItemsGUI gui, InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getRawSlot();

        if (slot >= 0 && slot < RequirementItemsGUI.ITEM_SLOTS) {
            ItemStack cursor = event.getCursor();
            if (cursor != null && cursor.getType() != Material.AIR) {
                gui.addFromCursor(cursor);
            } else {
                gui.removeAt(slot);
            }
            return;
        }

        switch (slot) {
            case RequirementItemsGUI.SAVE_SLOT -> gui.saveAndBack();
            case RequirementItemsGUI.BACK_SLOT -> gui.getParent().open();
            default -> {
            }
        }
    }

    // --- Menú de misiones ---

    private void handleMissionMenuClick(Player player, MissionListGUI menu, InventoryClickEvent event) {
        event.setCancelled(true);
        int slot = event.getRawSlot();
        switch (slot) {
            case MissionListGUI.PREV_SLOT -> {
                menu.previousPage();
                Feedback.page(player);
                return;
            }
            case MissionListGUI.NEXT_SLOT -> {
                menu.nextPage();
                Feedback.page(player);
                return;
            }
            case MissionListGUI.INFO_SLOT -> {
                Feedback.click(player);
                return;
            }
            case MissionListGUI.CLOSE_SLOT -> {
                Feedback.click(player);
                player.closeInventory();
                return;
            }
            default -> {
            }
        }
        String missionId = menu.getMissionAt(slot);
        if (missionId != null) {
            if (event.isRightClick()) {
                Feedback.click(player);
                boolean started = plugin.getMissions().isStarted(player, missionId);
                if (started) {
                    plugin.getMissions().stopMission(player, missionId);
                    player.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<yellow>Misión pausada: </green><white>" + missionId + "</white>")));
                } else {
                    plugin.getMissions().startMission(player, missionId);
                    player.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<green>Misión iniciada: </green><white>" + missionId + "</white>"
                                    + " <gray>el progreso ahora cuenta.</gray>")));
                }
                menu.refresh();
                return;
            }
            menu.sendDetails(missionId);
        }
    }

    // --- Menú de crafts ---

    private void handleMenuClick(Player player, CraftListGUI menu, InventoryClickEvent event) {
        event.setCancelled(true);

        int slot = event.getRawSlot();
        switch (slot) {
            case CraftListGUI.CLOSE_SLOT -> {
                Feedback.click(player);
                player.closeInventory();
                return;
            }
            case CraftListGUI.SEARCH_SLOT -> {
                Feedback.click(player);
                beginSearch(player);
                return;
            }
            case CraftListGUI.PREV_SLOT -> {
                menu.previousPage();
                Feedback.page(player);
                return;
            }
            case CraftListGUI.NEXT_SLOT -> {
                menu.nextPage();
                Feedback.page(player);
                return;
            }
            case CraftListGUI.SORT_SLOT -> {
                menu.toggleSort();
                Feedback.click(player);
                return;
            }
            case CraftListGUI.INFO_SLOT -> {
                Feedback.click(player);
                return;
            }
            case CraftListGUI.CREATE_SLOT -> {
                Feedback.click(player);
                player.closeInventory();
                player.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<gray>Usa </gray><white>/vc crear <nombre></white><gray> para crear un craft nuevo.</gray>")));
                return;
            }
            case CraftListGUI.FILTER_SLOT -> {
                Feedback.click(player);
                menu.toggleFilter();
                return;
            }
            default -> {
            }
        }

        String craftId = menu.getCraftAt(slot);
        if (craftId == null) {
            return;
        }

        if (event.isRightClick()) {
            Feedback.click(player);
            new ConfirmGUI(plugin, player, this, menu, craftId).open();
            return;
        }

        player.closeInventory();
        new CraftGUI(plugin, player, this, craftId).open();
    }

    // --- Confirmación de borrado ---

    private void handleConfirmClick(Player player, ConfirmGUI confirm, InventoryClickEvent event) {
        event.setCancelled(true);

        int slot = event.getRawSlot();
        if (slot == ConfirmGUI.CANCEL_SLOT) {
            Feedback.click(player);
            CraftListGUI menu = confirm.getMenu();
            player.closeInventory();
            Bukkit.getScheduler().runTask(plugin, () -> {
                menu.refresh();
                menu.open();
            });
            return;
        }

        if (slot != ConfirmGUI.CONFIRM_SLOT) {
            return;
        }

        String craftId = confirm.getCraftId();
        CraftListGUI menu = confirm.getMenu();
        player.closeInventory();

        try {
            plugin.getCraftManager().deleteCraft(craftId);
            Feedback.success(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft eliminado: </green><white>" + craftId + "</white> "
                            + "<click:run_command:'/vc deshacer " + craftId + "'>"
                            + "<gray>[</gray><yellow>Deshacer</yellow><gray>]</gray></click>")));
        } catch (Exception e) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error eliminando: " + e.getMessage() + "</red>")));
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            menu.refresh();
            menu.open();
        });
    }
}
