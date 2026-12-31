package com.valhala.craft.command;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.gui.CraftGUI;
import com.valhala.craft.gui.CraftListGUI;
import com.valhala.craft.gui.MissionListGUI;
import com.valhala.craft.gui.RequirementsGUI;
import com.valhala.craft.integration.CustomEnchantments;
import com.valhala.craft.integration.CustomItems;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.manager.CraftManager;
import com.valhala.craft.manager.CraftStats;
import com.valhala.craft.manager.MissionManager;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.model.CraftRequirements;
import com.valhala.craft.util.Feedback;
import com.valhala.craft.util.ItemCodec;
import com.valhala.craft.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Comandos de ValhalaCraft. Todos se usan bajo {@code /valhallacraft} o sus
 * alias {@code /vc} y {@code /craft}.
 */
public class CraftCommand implements CommandExecutor, TabCompleter {

    private final ValhalaCraftPlugin plugin;

    public CraftCommand(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!hasPermission(sender, sub)) {
            return true;
        }

        switch (sub) {
            case "gui", "abrir", "editar" -> {
                Player player = requirePlayer(sender);
                if (player == null) {
                    return true;
                }
                if (args.length < 2) {
                    usage(sender, "/vc gui <nombre>");
                    return true;
                }
                openEditor(player, args[1]);
            }

            case "crear" -> {
                Player player = requirePlayer(sender);
                if (player == null) {
                    return true;
                }
                if (args.length < 2) {
                    usage(sender, "/vc crear <nombre>");
                    return true;
                }
                createCraft(player, args[1]);
            }

            case "ver", "crafts", "lista" -> listCrafts(sender);

            case "menu" -> {
                Player player = requirePlayer(sender);
                if (player == null) {
                    return true;
                }
                new CraftListGUI(plugin, player, plugin.getCraftListener()).open();
            }

            case "buscar", "search" -> {
                Player player = requirePlayer(sender);
                if (player == null) {
                    return true;
                }
                if (args.length < 2) {
                    usage(sender, "/vc buscar <texto>");
                    return true;
                }
                String filter = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                new CraftListGUI(plugin, player, plugin.getCraftListener(), filter).open();
            }

            case "info" -> {
                if (args.length < 2) {
                    usage(sender, "/vc info <nombre>");
                    return true;
                }
                showInfo(sender, args[1]);
            }

            case "renombrar", "rename" -> {
                if (args.length < 3) {
                    usage(sender, "/vc renombrar <viejo> <nuevo>");
                    return true;
                }
                renameCraft(sender, args[1], args[2]);
            }

            case "duplicar", "copiar" -> {
                if (args.length < 3) {
                    usage(sender, "/vc duplicar <origen> <nuevo>");
                    return true;
                }
                duplicateCraft(sender, args[1], args[2]);
            }

            case "dar", "give" -> giveCraft(sender, args);

            case "eliminar", "borrar" -> {
                if (args.length < 2) {
                    usage(sender, "/vc eliminar <nombre>");
                    return true;
                }
                deleteCraft(sender, args[1]);
            }

            case "deshacer", "undo" -> undoDelete(sender, args.length >= 2 ? args[1] : null);

            case "mano", "held", "item" -> heldItemInfo(sender);

            case "items", "ceitems" -> listCustomItems(sender, args.length >= 2 ? args[1] : "");

            case "coste", "cost", "precio" -> {
                if (args.length < 3) {
                    usage(sender, "/vc coste <craft> <precio>");
                    return true;
                }
                setCost(sender, args[1], args[2]);
            }

            case "cooldown", "enfriamiento" -> {
                if (args.length < 3) {
                    usage(sender, "/vc cooldown <craft> <segundos>");
                    return true;
                }
                setCooldown(sender, args[1], args[2]);
            }

            case "economia", "economy" -> economyInfo(sender);

            case "requisitos", "requisito", "req" -> requirementsCommand(sender, args);

            case "misiones" -> {
                Player player = requirePlayer(sender);
                if (player == null) {
                    return true;
                }
                new MissionListGUI(plugin, player, plugin.getCraftListener()).open();
            }

            case "mision", "mission" -> missionCommand(sender, args);

            case "hud", "barra" -> hudCommand(sender, args);

            case "encantar", "enchantar" -> enchantCommand(sender, args);

            case "encantos", "enchants", "ce" -> listEnchantments(sender, args);

            case "efecto", "effect" -> showEnchantEffect(sender, args);
            case "libro" -> handleEnchantBook(sender, args);

            case "estadisticas", "stats" -> showStats(sender, args);

            case "ranking", "top" -> showRanking(sender, args);

            case "validar" -> validateCrafts(sender);

            case "limpiar" -> cleanEmptyCrafts(sender);

            case "recargar", "reload" -> {
                plugin.getCraftManager().reload();
                plugin.getMissions().reloadDefinitions();
                Feedback.success(sender);
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Crafts recargados: </green><white>"
                                + plugin.getCraftManager().getCraftCount() + "</white>"
                                + " <dark_gray>·</dark_gray> <gray>Registrados: </gray><white>"
                                + plugin.getCraftManager().getRegisteredCount() + "</white>")));
            }

            case "ayuda", "help" -> sendHelp(sender);

            default -> sendHelp(sender);
        }

        return true;
    }

    // --- Permisos ---

    private String permissionFor(String sub) {
        return switch (sub) {
            case "ver", "crafts", "lista", "menu", "info", "ayuda", "help", "buscar", "search",
                    "hud", "barra", "estadisticas", "stats", "ranking", "top",
                    "encantos", "enchants", "ce", "efecto", "effect" ->
                    "valhallacraft.use";
            case "gui", "abrir", "editar", "crear", "renombrar", "rename", "duplicar", "copiar",
                    "mano", "held", "item", "items", "ceitems", "coste", "cost", "precio",
                    "cooldown", "enfriamiento", "economia", "economy",
                    "requisitos", "requisito", "req",
                    "encantar", "enchantar" ->
                    "valhallacraft.create";
            case "mision", "misiones", "mission" -> "valhallacraft.use";
            case "eliminar", "borrar", "deshacer", "undo" -> "valhallacraft.delete";
            case "dar", "give" -> "valhallacraft.give";
            default -> "valhallacraft.admin";
        };
    }

    private boolean hasPermission(CommandSender sender, String sub) {
        if (sender.hasPermission("valhallacraft.admin") || sender.hasPermission(permissionFor(sub))) {
            return true;
        }
        Feedback.error(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<red>No tienes permiso para usar eso.</red>")));
        return false;
    }

    // --- Acciones ---

    private void openEditor(Player player, String rawId) {
        String id = CraftManager.sanitizeId(rawId);
        if (id.isEmpty()) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Nombre inválido. Usa letras, números o guiones.</red>")));
            return;
        }
        if (!id.equals(rawId)) {
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<gray>Nombre normalizado a: </gray><white>" + id + "</white>")));
        }
        Feedback.click(player);
        new CraftGUI(plugin, player, plugin.getCraftListener(), id).open();
    }

    private void createCraft(Player player, String rawId) {
        String id = CraftManager.sanitizeId(rawId);
        if (id.isEmpty()) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Nombre inválido. Usa letras, números o guiones.</red>")));
            return;
        }
        if (plugin.getCraftManager().getCraft(id) != null) {
            Feedback.click(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<yellow>Ese craft ya existe. Abriendo el editor...</yellow>")));
            new CraftGUI(plugin, player, plugin.getCraftListener(), id).open();
            return;
        }

        try {
            Feedback.click(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Editor abierto para el craft: </green><white>" + id + "</white>"
                            + "<gray> (pulsa Guardar para crearlo)</gray>")));
            new CraftGUI(plugin, player, plugin.getCraftListener(), id).open();
        } catch (Exception e) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void listCrafts(CommandSender sender) {
        Map<String, CraftRecipe> crafts = plugin.getCraftManager().getCrafts();
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<gray>--- </gray><bold>Crafts registrados</bold> <gray>(" + crafts.size() + ") ---</gray>")));
        if (crafts.isEmpty()) {
            sender.sendMessage(Text.deserialize("<gray>Ningún craft registrado. Usa <white>/vc crear <nombre></white>.</gray>"));
        } else {
            crafts.forEach((id, recipe) -> {
                String status = plugin.getCraftManager().isRegistered(id)
                        ? "<green>✔</green>"
                        : "<red>✘</red>";
                sender.sendMessage(Text.deserialize("  " + status + " <green>" + id + "</green> "
                        + "<gray>-</gray> <white>" + recipe.getType() + "</white> "
                        + "<gray>-</gray> <white>" + recipe.getName() + "</white>"));
            });
        }
        sender.sendMessage(Text.deserialize("<gray>-----------------------------------</gray>"));
    }

    private void showInfo(CommandSender sender, String rawId) {
        String id = CraftManager.sanitizeId(rawId);
        CraftRecipe recipe = plugin.getCraftManager().getCraft(id);
        if (recipe == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe el craft </red><white>" + rawId + "</white>")));
            return;
        }

        sender.sendMessage(plugin.prefix().append(Text.deserialize("<bold>Información del craft</bold>")));
        sender.sendMessage(Text.deserialize("  <gray>ID:</gray> <white>" + id + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Nombre:</gray> <white>" + recipe.getName() + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Tipo:</gray> <white>" + recipe.getType() + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Resultado:</gray> <white>"
                + recipe.getResult().material + " x" + recipe.getResult().amount + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Ingredientes:</gray> <white>"
                + recipe.getIngredients().size() + "</white>"));
        if (recipe.getCost() > 0) {
            sender.sendMessage(Text.deserialize("  <gray>Coste:</gray> <white>"
                    + EconomyHook.format(recipe.getCost()) + "</white>"));
        }
        if (recipe.getCooldown() > 0) {
            sender.sendMessage(Text.deserialize("  <gray>Cooldown:</gray> <white>"
                    + recipe.getCooldown() + "s</white>"));
        }
        showRequirements(sender, recipe);
        sender.sendMessage(Text.deserialize("  <gray>Registrado:</gray> "
                + (plugin.getCraftManager().isRegistered(id) ? "<green>sí</green>" : "<red>no</red>")));
        String error = recipe.validate();
        if (error != null) {
            sender.sendMessage(Text.deserialize("  <red>Problema: " + error + "</red>"));
        }
        if (sender instanceof Player player) {
            player.sendMessage(Text.deserialize("  <click:run_command:'/vc gui " + id + "'>"
                    + "<gray>[</gray><yellow>Editar</yellow><gray>]</gray></click> "
                    + "<click:run_command:'/vc eliminar " + id + "'>"
                    + "<gray>[</gray><red>Eliminar</red><gray>]</gray></click>"));
        }
    }

    private void renameCraft(CommandSender sender, String oldId, String newId) {
        try {
            String result = plugin.getCraftManager().renameCraft(oldId, newId);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft renombrado a </green><white>" + result + "</white>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void duplicateCraft(CommandSender sender, String source, String target) {
        try {
            String result = plugin.getCraftManager().duplicateCraft(source, target);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft duplicado como </green><white>" + result + "</white>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void deleteCraft(CommandSender sender, String rawId) {
        String id = CraftManager.sanitizeId(rawId);
        try {
            plugin.getCraftManager().deleteCraft(rawId);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft eliminado: </green><white>" + id + "</white> "
                            + "<click:run_command:'/vc deshacer " + id + "'>"
                            + "<gray>[</gray><yellow>Deshacer</yellow><gray>]</gray></click>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void undoDelete(CommandSender sender, @Nullable String rawId) {
        try {
            String restored = plugin.getCraftManager().undoDelete(rawId);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Craft restaurado: </green><white>" + restored + "</white>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>" + e.getMessage() + "</red>")));
        }
    }

    private void heldItemInfo(CommandSender sender) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Feedback.error(player);
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No llevas ningún ítem en la mano.</red>")));
            return;
        }

        Feedback.click(player);
        player.sendMessage(plugin.prefix().append(Text.deserialize("<bold>Ítem en la mano</bold>")));
        player.sendMessage(Text.deserialize("  <gray>Material:</gray> <white>" + hand.getType().name() + "</white>"));
        player.sendMessage(Text.deserialize("  <gray>Cantidad:</gray> <white>" + hand.getAmount() + "</white>"));

        String custom = CustomItems.idOf(hand);
        if (custom != null) {
            player.sendMessage(Text.deserialize("  <gray>CraftEngine:</gray> <green>" + custom + "</green>"));
            player.sendMessage(Text.deserialize("  <gray>En el YAML usa:</gray> <white>material: " + custom + "</white>"));
            return;
        }
        if (ItemCodec.hasCustomData(hand)) {
            player.sendMessage(Text.deserialize(
                    "  <gray>Ítem personalizado:</gray> <yellow>se guardará en Base64 automáticamente.</yellow>"));
            return;
        }
        player.sendMessage(Text.deserialize("  <gray>Ítem normal:</gray> <white>material: "
                + hand.getType().name() + "</white>"));
    }

    private void listCustomItems(CommandSender sender, String filter) {
        if (!CustomItems.isAvailable()) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>CraftEngine no está instalado o su API no está disponible.</red>")));
            return;
        }

        String needle = filter.toLowerCase(Locale.ROOT);
        List<String> ids = CustomItems.ids().stream()
                .filter(id -> needle.isEmpty() || id.toLowerCase(Locale.ROOT).contains(needle))
                .toList();

        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Ítems de CraftEngine</bold> <gray>(" + ids.size() + ")</gray>")));
        if (ids.isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>No hay ítems que coincidan con el filtro.</gray>"));
            return;
        }
        int shown = 0;
        for (String id : ids) {
            if (shown++ >= 40) {
                sender.sendMessage(Text.deserialize("  <gray>... y " + (ids.size() - 40)
                        + " más. Afina con </gray><white>/vc items <texto></white><gray>.</gray>"));
                break;
            }
            sender.sendMessage(Text.deserialize("  <green>" + id + "</green>"));
        }
    }

    private void setCost(CommandSender sender, String rawId, String rawValue) {
        String id = CraftManager.sanitizeId(rawId);
        if (plugin.getCraftManager().getCraft(id) == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe el craft </red><white>" + rawId + "</white>")));
            return;
        }
        double value;
        try {
            value = Math.max(0, Double.parseDouble(rawValue.replace(',', '.')));
        } catch (NumberFormatException e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Precio inválido: </red><white>" + rawValue + "</white>")));
            return;
        }
        try {
            plugin.getCraftManager().setCost(id, value);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Dinero necesario de </green><white>" + id + "</white><green> cambiado a </green><white>"
                            + EconomyHook.format(value) + "</white>"
                            + "<gray> (solo se comprueba, no se cobra).</gray>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void setCooldown(CommandSender sender, String rawId, String rawValue) {
        String id = CraftManager.sanitizeId(rawId);
        if (plugin.getCraftManager().getCraft(id) == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe el craft </red><white>" + rawId + "</white>")));
            return;
        }
        int value;
        try {
            value = Math.max(0, Integer.parseInt(rawValue));
        } catch (NumberFormatException e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Segundos inválidos: </red><white>" + rawValue + "</white>")));
            return;
        }
        try {
            plugin.getCraftManager().setCooldown(id, value);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Cooldown de </green><white>" + id + "</white><green> cambiado a </green><white>"
                            + value + "s</white>")));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void economyInfo(CommandSender sender) {
        double total = plugin.getCraftManager().getCrafts().values().stream()
                .mapToDouble(CraftRecipe::getCost)
                .sum();
        long withCooldown = plugin.getCraftManager().getCrafts().values().stream()
                .filter(craft -> craft.getCooldown() > 0)
                .count();

        sender.sendMessage(plugin.prefix().append(Text.deserialize("<bold>Economía de crafts</bold>")));
        sender.sendMessage(Text.deserialize("  <gray>Vault:</gray> "
                + (EconomyHook.isAvailable() ? "<green>conectado</green>" : "<red>no disponible</red>")));
        sender.sendMessage(Text.deserialize("  <gray>Comprobación de saldo:</gray> "
                + (plugin.getConfig().getBoolean("economy.enabled", true)
                ? "<green>sí</green>" : "<red>no</red>")));
        sender.sendMessage(Text.deserialize("  <gray>Dinero total exigido:</gray> <white>"
                + EconomyHook.format(total) + "</white> <gray>(no se cobra)</gray>"));
        sender.sendMessage(Text.deserialize("  <gray>Crafts con cooldown:</gray> <white>" + withCooldown + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Cambia con </gray><white>/vc coste <craft> <precio></white>"
                + "<gray> y </gray><white>/vc cooldown <craft> <segundos></white><gray>.</gray>"));
    }

    private void validateCrafts(CommandSender sender) {
        Map<String, CraftRecipe> crafts = plugin.getCraftManager().getCrafts();
        List<String> invalid = new ArrayList<>();
        for (Map.Entry<String, CraftRecipe> entry : crafts.entrySet()) {
            String error = entry.getValue().validate();
            if (error != null) {
                invalid.add(entry.getKey() + ": " + error);
                continue;
            }
            String mission = entry.getValue().getRequirements().getMission();
            if (mission != null && plugin.getMissions().getDefinition(mission) == null) {
                invalid.add(entry.getKey() + ": la misión '" + mission + "' no existe en missions.yml");
            }
        }

        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Validación de crafts</bold> <dark_gray>·</dark_gray> <gray>Total: </gray><white>"
                        + crafts.size() + "</white>")));
        sender.sendMessage(Text.deserialize("  <green>✔ Válidos:</green> <white>"
                + (crafts.size() - invalid.size()) + "</white> <dark_gray>·</dark_gray> <red>✘ Inválidos:</red> <white>"
                + invalid.size() + "</white>"));
        for (String line : invalid) {
            sender.sendMessage(Text.deserialize("  <red>✘ " + line + "</red>"));
        }
        if (invalid.isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Todos los crafts funcionan en la mesa de crafteo.</gray>"));
        } else {
            sender.sendMessage(Text.deserialize("  <gray>Edita uno con </gray><white>/vc gui <nombre></white>"
                    + "<gray> o borra los vacíos con </gray><white>/vc limpiar</white><gray>.</gray>"));
        }
    }

    private void cleanEmptyCrafts(CommandSender sender) {
        List<String> removed = new ArrayList<>();
        for (Map.Entry<String, CraftRecipe> entry : new ArrayList<>(
                plugin.getCraftManager().getCrafts().entrySet())) {
            CraftRecipe recipe = entry.getValue();
            if (recipe.validate() == null) {
                continue;
            }
            boolean empty = recipe.getIngredients() == null || recipe.getIngredients().isEmpty();
            if (!empty) {
                continue;
            }
            try {
                plugin.getCraftManager().deleteCraft(entry.getKey());
                removed.add(entry.getKey());
            } catch (Exception e) {
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<red>No se pudo borrar " + entry.getKey() + ": " + e.getMessage() + "</red>")));
            }
        }

        if (removed.isEmpty()) {
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<gray>No hay crafts vacíos que limpiar.</gray>")));
            return;
        }
        Feedback.success(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<green>Limpiados </green><white>" + removed.size() + "</white><green> crafts vacíos: </green><white>"
                        + String.join(", ", removed) + "</white>")));
        sender.sendMessage(Text.deserialize("  <gray>Puedes recuperarlos con </gray><white>/vc deshacer</white><gray>.</gray>"));
    }

    private void giveCraft(CommandSender sender, String[] args) {
        if (args.length < 3) {
            usage(sender, "/vc dar <jugador> <craft> [cantidad]");
            return;
        }

        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>El jugador no está conectado: </red><white>" + args[1] + "</white>")));
            return;
        }

        String id = CraftManager.sanitizeId(args[2]);
        CraftRecipe recipe = plugin.getCraftManager().getCraft(id);
        if (recipe == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe el craft </red><white>" + args[2] + "</white>")));
            return;
        }

        String error = recipe.validate();
        if (error != null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>El craft no es válido: " + error + "</red>")));
            return;
        }

        int amount = 1;
        if (args.length >= 4) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ignored) {
                amount = 1;
            }
        }

        ItemStack item = recipe.getResult().toItemStack();
        item.setAmount(amount);
        var leftover = target.getInventory().addItem(item);
        leftover.values().forEach(stack ->
                target.getWorld().dropItemNaturally(target.getLocation(), stack));

        Feedback.success(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<green>Entregado </green><white>" + item.getType().name() + " x" + amount
                        + "</white><green> a </green><white>" + target.getName() + "</white>")));
    }


    // --- Requisitos ---

    private void requirementsCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            usage(sender, "/vc requisitos <craft> [dinero|nivel|permiso|mision|item|quititem|limpiar|ver]");
            return;
        }

        String id = CraftManager.sanitizeId(args[1]);
        CraftRecipe recipe = plugin.getCraftManager().getCraft(id);
        if (recipe == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe el craft </red><white>" + args[1] + "</white>")));
            return;
        }

        if (args.length == 2) {
            if (sender instanceof Player player) {
                CraftGUI editor = new CraftGUI(plugin, player, plugin.getCraftListener(), id);
                new RequirementsGUI(plugin, player, plugin.getCraftListener(), editor).open();
            } else {
                showRequirements(sender, recipe);
            }
            return;
        }

        CraftRequirements requirements = recipe.getRequirements().copy();
        String action = args[2].toLowerCase(Locale.ROOT);
        switch (action) {
            case "ver", "info" -> {
                showRequirements(sender, recipe);
                return;
            }
            case "dinero", "money", "coste" -> {
                if (args.length < 4) {
                    usage(sender, "/vc requisitos <craft> dinero <cantidad>");
                    return;
                }
                Double value = parseDouble(args[3]);
                if (value == null) {
                    usage(sender, "Cantidad inválida: " + args[3]);
                    return;
                }
                requirements.setMoney(value);
            }
            case "nivel", "level" -> {
                if (args.length < 4) {
                    usage(sender, "/vc requisitos <craft> nivel <numero>");
                    return;
                }
                Double value = parseDouble(args[3]);
                if (value == null) {
                    usage(sender, "Nivel inválido: " + args[3]);
                    return;
                }
                requirements.setLevel(value.intValue());
            }
            case "permiso", "permission", "perm" -> {
                if (args.length < 4) {
                    usage(sender, "/vc requisitos <craft> permiso <permiso|ninguno>");
                    return;
                }
                String value = String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
                requirements.setPermission(isClear(value) ? null : value.toLowerCase(Locale.ROOT));
            }
            case "mision", "mission" -> {
                if (args.length < 4) {
                    usage(sender, "/vc requisitos <craft> mision <id|ninguno>");
                    return;
                }
                String value = args[3].toLowerCase(Locale.ROOT);
                if (!isClear(value) && plugin.getMissions().getDefinition(value) == null) {
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<yellow>Aviso: la misión </yellow><white>" + value
                                    + "</white><yellow> no está definida en missions.yml.</yellow>")));
                }
                requirements.setMission(isClear(value) ? null : value);
            }
            case "item", "items" -> {
                if (args.length < 5) {
                    usage(sender, "/vc requisitos <craft> item <material> <cantidad>");
                    return;
                }
                Double amount = parseDouble(args[4]);
                if (amount == null) {
                    usage(sender, "Cantidad inválida: " + args[4]);
                    return;
                }
                requirements.getItems().add(new CraftRequirements.RequiredItem(
                        args[3], Math.max(1, amount.intValue())));
            }
            case "quititem", "removeitem" -> {
                if (args.length < 4) {
                    usage(sender, "/vc requisitos <craft> quititem <material>");
                    return;
                }
                requirements.getItems().removeIf(item ->
                        item.getMaterial().equalsIgnoreCase(args[3]));
            }
            case "limpiar", "clear" -> requirements = new CraftRequirements();
            default -> {
                usage(sender, "/vc requisitos <craft> [dinero|nivel|permiso|mision|item|quititem|limpiar|ver]");
                return;
            }
        }

        try {
            plugin.getCraftManager().setRequirements(id, requirements);
            Feedback.success(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Requisitos de </green><white>" + id + "</white><green> actualizados.</green>")));
            showRequirements(sender, plugin.getCraftManager().getCraft(id));
        } catch (Exception e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error: " + e.getMessage() + "</red>")));
        }
    }

    private void showRequirements(CommandSender sender, CraftRecipe recipe) {
        CraftRequirements requirements = recipe.getRequirements();
        if (requirements == null || requirements.isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Requisitos:</gray> <white>ninguno</white>"
                    + " <dark_gray>·</dark_gray> <gray>se puede craftear libremente.</gray>"));
            return;
        }
        sender.sendMessage(Text.deserialize("  <gray>Requisitos:</gray>"));
        if (requirements.getMoney() > 0) {
            sender.sendMessage(Text.deserialize("    <gold>Dinero:</gold> <white>"
                    + EconomyHook.format(requirements.getMoney()) + "</white>"
                    + " <gray>(debe tenerlo, no se gasta)</gray>"));
        }
        if (requirements.getLevel() > 0) {
            sender.sendMessage(Text.deserialize("    <green>Nivel:</green> <white>"
                    + requirements.getLevel() + "</white>"
                    + " <gray>(no se quita)</gray>"));
        }
        if (requirements.getPermission() != null) {
            sender.sendMessage(Text.deserialize("    <aqua>Permiso:</aqua> <white>"
                    + requirements.getPermission() + "</white>"));
        }
        if (requirements.getMission() != null) {
            sender.sendMessage(Text.deserialize("    <light_purple>Misión:</light_purple> <white>"
                    + requirements.getMission() + "</white>"));
        }
        for (CraftRequirements.RequiredItem item : requirements.getItems()) {
            sender.sendMessage(Text.deserialize("    <yellow>Ítem:</yellow> <white>"
                    + item.getAmount() + "x " + item.getMaterial() + "</white>"
                    + " <gray>(debe llevarlo, no se entrega)</gray>"));
        }
    }

    private boolean isClear(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return lower.equals("ninguno") || lower.equals("none") || lower.equals("nada")
                || lower.equals("-");
    }

    private Double parseDouble(String raw) {
        try {
            return Double.parseDouble(raw.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // --- Misiones ---

    private void missionCommand(CommandSender sender, String[] args) {
        if (args.length == 1) {
            listMissions(sender, sender instanceof Player player ? player : null);
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "gui", "menu", "abrir" -> {
                Player player = requirePlayer(sender);
                if (player != null) {
                    new MissionListGUI(plugin, player, plugin.getCraftListener()).open();
                }
            }
            case "info", "detalle" -> {
                if (args.length < 3) {
                    usage(sender, "/vc mision info <mision>");
                    return;
                }
                showMissionInfo(sender, args[2]);
            }
            case "lista", "list", "ver" ->
                    listMissions(sender, sender instanceof Player player ? player : null);
            case "recargar", "reload" -> {
                if (!requireMissionAdmin(sender)) {
                    return;
                }
                plugin.getMissions().reloadDefinitions();
                Feedback.success(sender);
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Misiones recargadas: </green><white>"
                                + plugin.getMissions().getDefinitions().size() + "</white>")));
            }
            case "create", "crear" -> {
                if (!requireMissionAdmin(sender)) {
                    return;
                }
                if (args.length < 6) {
                    usage(sender, "/vc mision create <id> <nombre> <tipo> <target> <cantidad> [categoría] [icono]");
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "  <gray>Tipos: </gray><white>mine, place, kill, craft, smelt, fish, brew, walk, sleep, jump, etc.</white>")));
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "  <gray>Ejemplo: </gray><white>/vc mision create caminar Caminar travel '' 100 General COMPASS</white>")));
                    return;
                }
                String id = args[2].toLowerCase(Locale.ROOT);
                String name = args[3];
                String type = args[4];
                String target = args[5];
                int amount;
                try {
                    amount = Integer.parseInt(args[6]);
                } catch (NumberFormatException e) {
                    Feedback.error(sender);
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<red>Cantidad inválida: </red><white>" + args[6] + "</white>")));
                    return;
                }
                String category = args.length >= 8 ? args[7] : "General";
                String icon = args.length >= 9 ? args[8] : "BOOK";
                plugin.getMissions().createMission(id, name, type, target, amount, category, icon);
                Feedback.success(sender);
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Misión creada: </green><white>" + id + "</white> <gray>(" + name + ")</gray>")));
            }
            case "empezar", "start", "iniciar" -> {
                Player target = requirePlayer(sender);
                if (target == null) {
                    return;
                }
                String mission = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : null;
                if (mission == null) {
                    usage(sender, "/vc mision empezar <mision>");
                    return;
                }
                if (plugin.getMissions().getDefinition(mission) == null) {
                    Feedback.error(target);
                    target.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<red>No existe la misión </red><white>" + mission + "</white>")));
                    return;
                }
                plugin.getMissions().startMission(target, mission);
                Feedback.success(target);
                target.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Misión iniciada: </green><white>" + mission + "</white>"
                                + " <gray>el progreso ahora cuenta.</gray>")));
            }
            case "parar", "stop", "pausar" -> {
                Player target = requirePlayer(sender);
                if (target == null) {
                    return;
                }
                String mission = args.length >= 3 ? args[2].toLowerCase(Locale.ROOT) : null;
                if (mission == null) {
                    usage(sender, "/vc mision parar <mision>");
                    return;
                }
                plugin.getMissions().stopMission(target, mission);
                Feedback.success(target);
                target.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<yellow>Misión pausada: </yellow><white>" + mission + "</white>")));
            }
            case "dar", "give" -> {
                if (!requireMissionAdmin(sender)) {
                    return;
                }
                if (args.length < 4) {
                    usage(sender, "/vc mision dar <jugador> <mision>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    Feedback.error(sender);
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<red>El jugador no está conectado: </red><white>" + args[2] + "</white>")));
                    return;
                }
                String mission = args[3].toLowerCase(Locale.ROOT);
                plugin.getMissions().grant(target, mission);
                Feedback.success(sender);
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Misión </green><white>" + mission + "</white><green> dada a </green><white>"
                                + target.getName() + "</white>")));
                target.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Has recibido la misión </green><white>" + mission + "</white>")));
            }
            case "quitar", "revoke" -> {
                if (!requireMissionAdmin(sender)) {
                    return;
                }
                if (args.length < 4) {
                    usage(sender, "/vc mision quitar <jugador> <mision>");
                    return;
                }
                Player target = Bukkit.getPlayerExact(args[2]);
                if (target == null) {
                    Feedback.error(sender);
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<red>El jugador no está conectado: </red><white>" + args[2] + "</white>")));
                    return;
                }
                String mission = args[3].toLowerCase(Locale.ROOT);
                plugin.getMissions().revoke(target, mission);
                Feedback.success(sender);
                sender.sendMessage(plugin.prefix().append(Text.deserialize(
                        "<green>Misión </green><white>" + mission + "</white><green> quitada a </green><white>"
                                + target.getName() + "</white>")));
            }
            case "progreso", "progress" -> {
                Player target = args.length >= 3
                        ? Bukkit.getPlayerExact(args[2])
                        : (sender instanceof Player player ? player : null);
                if (target == null) {
                    Feedback.error(sender);
                    sender.sendMessage(plugin.prefix().append(Text.deserialize(
                            "<red>Indica un jugador conectado.</red>")));
                    return;
                }
                listMissions(sender, target);
            }
            default -> listMissions(sender, sender instanceof Player player ? player : null);
        }
    }

    /** Muestra u oculta la barra de misiones al jugador. */
    private void hudCommand(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null || plugin.getMissions() == null) {
            return;
        }
        boolean hide;
        if (args.length >= 2) {
            String value = args[1].toLowerCase(Locale.ROOT);
            switch (value) {
                case "on", "activar", "mostrar", "si", "sí" -> hide = false;
                case "off", "desactivar", "ocultar", "no" -> hide = true;
                default -> {
                    usage(sender, "/vc hud [on|off]");
                    return;
                }
            }
        } else {
            hide = !plugin.getMissions().isHudHidden(player);
        }
        plugin.getMissions().setHudHidden(player, hide);
        if (plugin.getMissionHud() != null) {
            if (hide) {
                plugin.getMissionHud().clear(player);
            } else {
                plugin.getMissionHud().update(player, true);
            }
        }
        Feedback.success(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(hide
                ? "<yellow>Barra de misiones ocultada.</yellow> <gray>Actívala con <white>/vc hud on</white>.</gray>"
                : "<green>Barra de misiones activada.</green>")));
    }

    // --- Encantamientos personalizados ---

    /** Aplica un encantamiento personalizado al ítem en la mano del jugador. */
    private void enchantCommand(CommandSender sender, String[] args) {
        if (requirePlayer(sender) == null) {
            return;
        }
        Player player = (Player) sender;
        if (args.length < 3) {
            usage(sender, "/vc encantar <jugador> <id> <nivel>");
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "  <gray>Ejemplo: </gray><white>/vc encantar %player% vampiro 3</white>")));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>El jugador no está conectado: </red><white>" + args[1] + "</white>")));
            return;
        }
        String id = args[2].toLowerCase(Locale.ROOT);
        if (!CustomEnchantments.exists(id)) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Encantamiento desconocido: </red><white>" + id + "</white>")));
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "  <gray>Usa </gray><white>/vc encantos</white><gray> para ver la lista.</gray>")));
            return;
        }
        int level;
        try {
            level = Integer.parseInt(args.length >= 4 ? args[3] : "1");
        } catch (NumberFormatException e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Nivel inválido: </red><white>" + args[3] + "</white>")));
            return;
        }
        ItemStack hand = target.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) {
            Feedback.error(target);
            target.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No llevas ningún ítem en la mano para encantarlo.</red>")));
            return;
        }
        CustomEnchantments.apply(hand, id, level);
        CustomEnchantments.Definition def = CustomEnchantments.get(id);
        Feedback.success(target);
        target.sendMessage(plugin.prefix().append(Text.deserialize(
                "<green>Encantamiento aplicado: </green><white>" + def.getName()
                        + " <gray>nivel </gray><white>" + level + "</white>")));
        if (sender != target) {
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>Encantamiento aplicado a </green><white>" + target.getName()
                            + "</white><green>: </green><white>" + def.getName()
                            + "</white> <gray>nivel </gray><white>" + level + "</white>")));
        }
    }

    /** Lista los encantamientos personalizados disponibles. */
    private void listEnchantments(CommandSender sender, String[] args) {
        Map<String, Integer> handEnchants = null;
        if (sender instanceof Player player) {
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand != null && !hand.getType().isAir()) {
                handEnchants = CustomEnchantments.all(hand);
            }
        }
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Encantamientos personalizados</bold> <gray>("
                        + CustomEnchantments.getDefinitions().size() + ")</gray>")));
        if (CustomEnchantments.getDefinitions().isEmpty()) {
            sender.sendMessage(Text.deserialize(
                    "  <gray>No hay encantamientos definidos. Edita </gray>"
                            + "<white>enchants.yml</white><gray> y usa </gray>"
                            + "<white>/vc recargar</white><gray>.</gray>"));
            return;
        }
        int shown = 0;
        for (Map.Entry<String, CustomEnchantments.Definition> entry :
                CustomEnchantments.getDefinitions().entrySet()) {
            if (shown++ >= 30) {
                sender.sendMessage(Text.deserialize(
                        "  <gray>... y más. Usa </gray><white>/vc encantos <filtro></white>"
                                + "<gray> para filtrar.</gray>"));
                break;
            }
            CustomEnchantments.Definition def = entry.getValue();
            int handLevel = handEnchants != null
                    ? handEnchants.getOrDefault(def.getId(), 0) : 0;
            String status = handLevel > 0
                    ? " <green>[en tu mano x" + handLevel + "]</green>" : "";
            sender.sendMessage(Text.deserialize(
                    "  <white>" + def.getId() + "</white> <gray>-</green> "
                            + def.getName() + " <gray>(máx. </gray><white>"
                            + def.getMaxLevel() + "</white><gray>)</gray>" + status));
        }
    }

    /** Muestra información detallada de un efecto de encantamiento. */
    private void showEnchantEffect(CommandSender sender, String[] args) {
        if (args.length < 2) {
            usage(sender, "/vc efecto <id>");
            return;
        }
        CustomEnchantments.Definition def = CustomEnchantments.get(args[1]);
        if (def == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Encantamiento desconocido: </red><white>" + args[1] + "</white>")));
            return;
        }
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>" + def.getName() + "</bold> <gray>(" + def.getId() + ")</gray>")));
        sender.sendMessage(Text.deserialize(
                "  <gray>Descripción:</gray> <white>" + def.getDescription() + "</white>"));
        sender.sendMessage(Text.deserialize(
                "  <gray>Tipo:</gray> <white>" + def.getEffectType() + "</white>"
                        + " <gray>·</gray> <gray>Nivel máximo:</gray> <white>"
                        + def.getMaxLevel() + "</white>"));
        sender.sendMessage(Text.deserialize(
                "  <gray>Probabilidad base:</gray> <white>"
                        + (def.getBaseChance() * 100) + "%</white>"
                        + " <gray>·</gray> <gray>Duración:</gray> <white>"
                        + def.getBaseDuration() + " ticks</white>"));
        if (def.getDamageBonus() > 0) {
            sender.sendMessage(Text.deserialize(
                    "  <gray>Daño extra:</gray> <white>+" + def.getDamageBonus()
                            + "</white> por nivel"));
        }
        if (def.getArmorIgnore() > 0) {
            sender.sendMessage(Text.deserialize(
                    "  <gray>Ignora armadura:</gray> <white>"
                            + (def.getArmorIgnore() * 100) + "%</white> por nivel"));
        }
        if (def.getHealAmount() > 0) {
            sender.sendMessage(Text.deserialize(
                    "  <gray>Cura:</gray> <white>+" + def.getHealAmount()
                            + "</white> corazones por nivel"));
        }
    }

    /** Muestra las estadísticas de crafteo de un jugador (o del emisor). */
    private void showStats(CommandSender sender, String[] args) {
        Player target = sender instanceof Player player && (args.length < 2 || args[1].equalsIgnoreCase("yo"))
                ? player : null;
        if (target == null && args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
        }
        if (target == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Indica un jugador conectado (o usa </red><white>/vc stats yo</white><red>).</red>")));
            return;
        }
        CraftStats stats = plugin.getStats();
        if (stats == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>El sistema de estadísticas no está disponible.</red>")));
            return;
        }
        String quien = target.equals(sender) ? "tus" : "de " + target.getName();
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Estadísticas de crafteo " + quien + "</bold>")));
        sender.sendMessage(Text.deserialize("  <gray>Total de crafts: </gray><white>"
                + stats.totalAll(target) + "</white>"));
        sender.sendMessage(Text.deserialize("  <gray>Hoy (día " + stats.getDay() + "): </gray><white>"
                + stats.dailyFor(target).values().stream().mapToInt(Integer::intValue).sum()
                + "</white>"));
        List<Map.Entry<String, Integer>> top = stats.topCrafts(target, 5);
        if (!top.isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Tus crafts favoritos:</gray>"));
            for (Map.Entry<String, Integer> entry : top) {
                sender.sendMessage(Text.deserialize("    <white>" + entry.getKey() + "</white> <gray>-</gray> <green>" + entry.getValue() + "</green>"));
            }
        }
        if (sender instanceof Player player && player.equals(target)) {
            sender.sendMessage(Text.deserialize("  <click:run_command:'/vc ranking'>"
                    + "<gray>[</gray><yellow>Ver ranking del servidor</yellow><gray>]</gray></click>"));
        }
    }

    /** Da un libro encantado personalizado al jugador. */
    private void handleEnchantBook(CommandSender sender, String[] args) {
        Player player = requirePlayer(sender);
        if (player == null) {
            return;
        }
        if (args.length < 2) {
            usage(sender, "/vc libro <id> <nivel>");
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "  <gray>Ejemplo: </gray><white>/vc libro vampiro 3</white>")));
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "  <gray>Usa </gray><white>/vc encantos</white><gray> para ver la lista.</gray>")));
            return;
        }
        String id = args[1].toLowerCase(java.util.Locale.ROOT);
        if (!CustomEnchantments.exists(id)) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Encantamiento desconocido: </red><white>" + id + "</white>")));
            return;
        }
        int level;
        try {
            level = args.length >= 3 ? Integer.parseInt(args[2]) : 1;
        } catch (NumberFormatException e) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Nivel inválido: </red><white>" + args[2] + "</white>")));
            return;
        }
        CustomEnchantments.Definition def = CustomEnchantments.get(id);
        ItemStack book = CustomEnchantments.createEnchantedBook(id, level);
        if (book == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>Error creando el libro encantado.</red>")));
            return;
        }
        var leftover = player.getInventory().addItem(book);
        leftover.values().forEach(stack ->
                player.getWorld().dropItemNaturally(player.getLocation(), stack));
        Feedback.success(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<green>Libro encantado entregado: </green><white>" + def.getName()
                        + " <gray>nivel </gray><white>" + level + "</white>")));
    }

    /** Muestra el ranking de jugadores y crafts más hechos en el servidor. */
    private void showRanking(CommandSender sender, String[] args) {
        CraftStats stats = plugin.getStats();
        if (stats == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>El sistema de estadísticas no está disponible.</red>")));
            return;
        }
        String scope = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "jugadores";
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Ranking de crafteo</bold> <dark_gray>·</dark_gray> <gray>día "
                        + stats.getDay() + "</gray>")));
        if ("jugadores".equals(scope) || "players".equals(scope)) {
            List<Map.Entry<UUID, Integer>> top = stats.topPlayers(10);
            int pos = 1;
            for (Map.Entry<UUID, Integer> entry : top) {
                Player p = Bukkit.getPlayer(entry.getKey());
                String name = p == null ? entry.getKey().toString().substring(0, 8) : p.getName();
                sender.sendMessage(Text.deserialize("  <white>#" + pos + "</white> <green>"
                        + name + "</green> <gray>-</gray> <white>" + entry.getValue()
                        + "</white> crafts"));
                pos++;
            }
        } else if ("crafts".equals(scope)) {
            List<Map.Entry<String, Integer>> top = stats.topServerCrafts(10);
            int pos = 1;
            for (Map.Entry<String, Integer> entry : top) {
                sender.sendMessage(Text.deserialize("  <white>#" + pos + "</white> <green>"
                        + entry.getKey() + "</green> <gray>-</gray> <white>"
                        + entry.getValue() + "</white> veces"));
                pos++;
            }
        } else {
            usage(sender, "/vc ranking [jugadores|crafts]");
        }
    }

    private boolean requireMissionAdmin(CommandSender sender) {
        if (sender.hasPermission("valhallacraft.admin")
                || sender.hasPermission("valhallacraft.missions")) {
            return true;
        }
        Feedback.error(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<red>No tienes permiso para gestionar misiones.</red>")));
        return false;
    }

    private void showMissionInfo(CommandSender sender, String rawId) {
        MissionManager.MissionDefinition definition = plugin.getMissions().getDefinition(rawId);
        if (definition == null) {
            Feedback.error(sender);
            sender.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<red>No existe la misión </red><white>" + rawId + "</white>"
                            + "<gray>. Revisa </gray><white>missions.yml</white><gray>.</gray>")));
            return;
        }
        Player player = sender instanceof Player online ? online : null;

        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>" + definition.getName() + "</bold> <dark_gray>·</dark_gray> <gray>"
                        + definition.getCategory() + "</gray>")));
        if (!definition.getDescription().isBlank()) {
            sender.sendMessage(Text.deserialize("  <gray>" + definition.getDescription() + "</gray>"));
        }
        sender.sendMessage(Text.deserialize("  <gray>Objetivo:</gray> <white>"
                + definition.goalLabel() + "</white>"));
        if (player != null) {
            if (plugin.getMissions().isCompleted(player, definition.getId())) {
                sender.sendMessage(Text.deserialize("  <green>✔ Completada</green>"));
            } else if (plugin.getMissions().isLocked(player, definition.getId())) {
                sender.sendMessage(Text.deserialize("  <red>🔒 Bloqueada</red> <gray>· antes: </gray><white>"
                        + String.join(", ", definition.getRequires()) + "</white>"));
            } else {
                sender.sendMessage(Text.deserialize("  <gray>Progreso:</gray> "
                        + plugin.getMissions().progressBar(player, definition.getId())));
            }
        }
        if (!definition.getRequires().isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Requiere:</gray> <white>"
                    + String.join(", ", definition.getRequires()) + "</white>"));
        }
        List<String> crafts = plugin.getMissions().craftsRequiring(definition.getId());
        if (!crafts.isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Desbloquea:</gray> <white>"
                    + String.join(", ", crafts) + "</white>"));
        }
        if (definition.getRewardMoney() > 0 || definition.getRewardXp() > 0
                || !definition.getRewardItems().isEmpty()) {
            sender.sendMessage(Text.deserialize("  <gray>Recompensas:</gray> <gold>"
                    + EconomyHook.format(definition.getRewardMoney()) + "</gold>"
                    + " <dark_gray>·</dark_gray> <green>" + definition.getRewardXp() + " niveles</green>"
                    + (definition.getRewardItems().isEmpty() ? ""
                    : " <dark_gray>·</dark_gray> <white>"
                    + String.join(", ", definition.getRewardItems()) + "</white>")));
        }
    }

    private void listMissions(CommandSender sender, @Nullable Player player) {
        Map<String, MissionManager.MissionDefinition> definitions =
                plugin.getMissions().getDefinitions();
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>Misiones</bold> <gray>(" + definitions.size() + ")</gray>")));
        if (definitions.isEmpty()) {
            sender.sendMessage(Text.deserialize(
                    "  <gray>No hay misiones. Edita </gray><white>missions.yml</white>"
                            + "<gray> y usa </gray><white>/vc mision recargar</white><gray>.</gray>"));
            return;
        }
        for (MissionManager.MissionDefinition definition : definitions.values()) {
            String status;
            if (player == null) {
                status = "<gray>—</gray>";
            } else if (plugin.getMissions().isCompleted(player, definition.getId())) {
                status = "<green>✔</green>";
            } else {
                status = plugin.getMissions().progressBar(player, definition.getId());
            }
            sender.sendMessage(Text.deserialize("  " + status + " <white>" + definition.getId()
                    + "</white> <gray>-</gray> <white>" + definition.getName() + "</white>"
                    + (definition.getDescription().isBlank()
                    ? "" : " <dark_gray>·</dark_gray> <gray>" + definition.getDescription() + "</gray>")));
            sender.sendMessage(Text.deserialize("      <gray>Objetivo:</gray> <white>"
                    + definition.goalLabel() + "</white>"
                    + (definition.getRewardMoney() > 0 ? " <gray>· premio </gray><gold>"
                    + EconomyHook.format(definition.getRewardMoney()) + "</gold>" : "")
                    + (definition.getRewardXp() > 0 ? " <gray>· </gray><green>"
                    + definition.getRewardXp() + " niveles</green>" : "")));
        }
    }

    private void usage(CommandSender sender, String text) {
        Feedback.error(sender);
        sender.sendMessage(plugin.prefix().append(Text.deserialize("<red>Uso: " + text + "</red>")));
    }

    private Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        sender.sendMessage(Text.deserialize("<red>Este comando solo puede usarse en el juego.</red>"));
        return null;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(plugin.prefix().append(Text.deserialize(
                "<bold>ValhalaCraft</bold> <gray>-</gray> <white>v"
                        + plugin.getPluginMeta().getVersion() + "</white>")));
        sender.sendMessage(Text.deserialize("  <yellow>/vc menu</yellow> <gray>- Menú visual de crafts</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc buscar <texto></yellow> <gray>- Buscar en el menú</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc crear <nombre></yellow> <gray>- Crear un craft nuevo</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc gui <nombre></yellow> <gray>- Abrir el editor de un craft</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc ver</yellow> <gray>- Listar todos los crafts</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc info <nombre></yellow> <gray>- Ver detalles de un craft</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc renombrar <viejo> <nuevo></yellow> <gray>- Renombrar un craft</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc duplicar <origen> <nuevo></yellow> <gray>- Duplicar un craft</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc dar <jugador> <craft> [cantidad]</yellow> <gray>- Dar el resultado</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc eliminar <nombre></yellow> <gray>- Eliminar un craft</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc deshacer [nombre]</yellow> <gray>- Recuperar el último borrado</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc mano</yellow> <gray>- Ver el ID del ítem que llevas</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc items [texto]</yellow> <gray>- Listar ítems de CraftEngine</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc coste <craft> <precio></yellow> <gray>- Dinero necesario para desbloquear (no se cobra)</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc cooldown <craft> <segundos></yellow> <gray>- Poner cooldown</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc economia</yellow> <gray>- Estado de la economía</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc requisitos <craft></yellow> <gray>- Editor de requisitos (dinero, nivel, permiso, misión, ítems)</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc misiones</yellow> <gray>- Menú visual de misiones</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc encantar <jugador> <id> <nivel></yellow> <gray>- Aplicar encantamiento al ítem en la mano</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc encantos</yellow> <gray>- Listar encantamientos disponibles</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc efecto <id></yellow> <gray>- Ver información de un encantamiento</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc libro <id> <nivel></yellow> <gray>- Dar un libro encantado personalizado</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc mision</yellow> <gray>- Ver misiones y progreso en texto</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc mision create <id> <nombre> <tipo> <target> <cantidad></yellow> <gray>- Crear una misión</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc mision dar <jugador> <mision></yellow> <gray>- Dar una misión</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc hud [on|off]</yellow> <gray>- Mostrar u ocultar la barra de misiones</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc validar</yellow> <gray>- Comprobar todos los crafts</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc limpiar</yellow> <gray>- Borrar crafts vacíos</gray>"));
        sender.sendMessage(Text.deserialize("  <yellow>/vc recargar</yellow> <gray>- Recargar crafts desde archivos</gray>"));
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            completions.addAll(List.of("gui", "crear", "ver", "menu", "buscar", "info",
                    "renombrar", "duplicar", "dar", "eliminar", "deshacer", "mano", "items",
                    "coste", "cooldown", "economia", "requisitos", "mision", "misiones",
                    "hud", "estadisticas", "stats", "ranking", "top", "validar", "limpiar",
                    "recargar", "ayuda", "encantar", "encantos", "efecto", "libro"));
        } else if (args.length == 2) {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "gui", "abrir", "editar", "info", "eliminar", "borrar", "duplicar", "copiar",
                        "renombrar", "rename", "requisitos", "requisito", "req" ->
                        plugin.getCraftManager().getCrafts().keySet().forEach(completions::add);
                case "mision", "mission" ->
                        completions.addAll(List.of("gui", "lista", "info", "create", "crear",
                                "empezar", "start", "parar", "stop", "dar", "quitar",
                                "progreso", "recargar"));
                case "deshacer", "undo" ->
                        plugin.getCraftManager().getTrash().keySet().forEach(completions::add);
                case "dar", "give" ->
                        Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
                case "hud", "barra" ->
                        completions.addAll(List.of("on", "off"));
                case "estadisticas", "stats", "ranking", "top" ->
                        completions.addAll(List.of("yo", "jugadores", "crafts"));
                case "encantar", "enchantar" ->
                        Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
                case "encantos", "enchants", "ce" ->
                        CustomEnchantments.getDefinitions().keySet().forEach(completions::add);
                case "efecto", "effect" ->
                        CustomEnchantments.getDefinitions().keySet().forEach(completions::add);
                case "libro" ->
                        CustomEnchantments.getDefinitions().keySet().forEach(completions::add);
                default -> {
                }
            }
        } else if (args.length == 3 && ("dar".equalsIgnoreCase(args[0]) || "give".equalsIgnoreCase(args[0]))) {
            plugin.getCraftManager().getCrafts().keySet().forEach(completions::add);
        } else if (args.length == 3 && ("requisitos".equalsIgnoreCase(args[0])
                || "requisito".equalsIgnoreCase(args[0])
                || "req".equalsIgnoreCase(args[0]))) {
            completions.addAll(List.of("dinero", "nivel", "permiso", "mision", "item",
                    "quititem", "limpiar", "ver"));
        } else if (args.length == 3 && ("mision".equalsIgnoreCase(args[0])
                || "mission".equalsIgnoreCase(args[0]))) {
            if ("info".equalsIgnoreCase(args[1]) || "detalle".equalsIgnoreCase(args[1])) {
                plugin.getMissions().getDefinitions().keySet().forEach(completions::add);
            } else {
                Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
            }
        } else if (args.length == 4 && ("mision".equalsIgnoreCase(args[0])
                || "mission".equalsIgnoreCase(args[0]))) {
            plugin.getMissions().getDefinitions().keySet().forEach(completions::add);
        } else if (args.length == 4 && ("requisitos".equalsIgnoreCase(args[0])
                || "requisito".equalsIgnoreCase(args[0])
                || "req".equalsIgnoreCase(args[0]))) {
            switch (args[2].toLowerCase(Locale.ROOT)) {
                case "mision", "mission" ->
                        plugin.getMissions().getDefinitions().keySet().forEach(completions::add);
                case "item", "items" ->
                        List.of("DIAMOND", "IRON_INGOT", "GOLD_INGOT", "EMERALD", "NETHERITE_INGOT")
                                .forEach(completions::add);
                default -> {
                }
            }
        } else if (args.length == 3 && ("renombrar".equalsIgnoreCase(args[0])
                || "duplicar".equalsIgnoreCase(args[0])
                || "copiar".equalsIgnoreCase(args[0])
                || "rename".equalsIgnoreCase(args[0]))) {
            completions.add("<nuevo_nombre>");
        }
        return completions;
    }
}
