package com.valhala.craft.listener;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.CurrencyManager;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.integration.login.ValhalaLoginIntegration;
import com.valhala.craft.integration.pack.ValhalaPackIntegration;
import com.valhala.craft.integration.RequirementChecker;
import com.valhala.craft.manager.CraftStats;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Campfire;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import com.destroystokyo.paper.event.inventory.PrepareGrindstoneEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Aplica los requisitos de desbloqueo en todos los talleres:
 * mesa de crafteo, forja, horno, ahumador, alto horno, cortapiedras, fogata,
 * brujería, bloque crafter y afiladora.
 *
 * <p>Los requisitos solo comprueban: no se gasta dinero, ni niveles, ni ítems.
 * El cooldown (si está configurado) sí se aplica en la mesa y en la forja.
 * El modo {@code charge} cobra el coste del craft al completarse.</p>
 */
public class CraftUseListener implements Listener {

    private final ValhalaCraftPlugin plugin;
    private final Map<UUID, Map<String, Long>> lastNotice = new HashMap<>();

    public CraftUseListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    // --- Mesa de crafteo ---

    @EventHandler
    public void onPrepare(PrepareItemCraftEvent event) {
        String id = craftId(event.getRecipe());
        if (id == null || !(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        CraftRecipe craft = plugin.getCraftManager().getCraft(id);
        if (craft == null) {
            return;
        }

        // Verificar login (si ValhalaLogin está activo y requiere autenticación)
        if (!plugin.getLoginIntegration().canCraft(player)) {
            event.getInventory().setResult(null);
            notifyOnce(player, id, "<red>Debes iniciar sesión para craftear.</red>");
            return;
        }

        // Verificar resource pack (si ValhalaPack está activo y requiere pack)
        if (!plugin.getPackIntegration().hasResourcePack(player)) {
            event.getInventory().setResult(null);
            plugin.getPackIntegration().notifyMissingPack(player);
            notifyOnce(player, id, "<red>Se requiere un resource pack para ver este ítem.</red>");
            return;
        }

        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
        ItemStack result = event.getInventory().getResult();
        if (result == null || result.getType().isAir()) {
            return;
        }
        if (check.failed()) {
            event.getInventory().setResult(null);
            notifyOnce(player, id, check.message());
            return;
        }
        // Añadir lore de cumplimiento de requisitos al resultado visible en la mesa.
        addRequirementLore(player, craft, result);
        event.getInventory().setResult(result);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        String id = craftId(event.getRecipe());
        if (id == null || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        CraftRecipe craft = plugin.getCraftManager().getCraft(id);
        if (craft == null) {
            return;
        }

        // Verificar login (si ValhalaLogin está activo y requiere autenticación)
        if (!plugin.getLoginIntegration().canCraft(player)) {
            event.setCancelled(true);
            notifyOnce(player, id, "<red>Debes iniciar sesión para craftear.</red>");
            return;
        }

        // Verificar resource pack (si ValhalaPack está activo y requiere pack)
        if (!plugin.getPackIntegration().hasResourcePack(player)) {
            event.setCancelled(true);
            plugin.getPackIntegration().notifyMissingPack(player);
            notifyOnce(player, id, "<red>Se requiere un resource pack para craftear este ítem.</red>");
            return;
        }

        int amount = Math.max(1, event.getRecipe().getResult().getAmount());

        if (plugin.getCooldowns().remaining(player, craft) > 0) {
            event.setCancelled(true);
            notifyOnce(player, id, "<red>Debes esperar <white>"
                    + plugin.getCooldowns().remaining(player, craft)
                    + "s</white> para volver a craftear esto.</red>");
            return;
        }

        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft, amount);
        if (check.failed()) {
            event.setCancelled(true);
            notifyOnce(player, id, check.message());
            return;
        }

        // Modo cobro: descontar el coste del craft con descuento e impuesto
        if (craft.isChargeMode() && craft.getCost() > 0) {
            double[] costs = RequirementChecker.calculateFinalCost(plugin, player, craft);
            double playerCost = costs[0];
            double taxAmount = costs[1];

            if (!plugin.getCurrencyManager().has(player, "vault", playerCost)) {
                event.setCancelled(true);
                notifyOnce(player, id, "<red>No tienes suficiente dinero para pagar el coste.</red>");
                return;
            }
            if (!plugin.getCurrencyManager().withdraw(player, "vault", playerCost)) {
                event.setCancelled(true);
                notifyOnce(player, id, "<red>No se pudo cobrar el coste del craft.</red>");
                return;
            }
            // Depositar el impuesto en una cuenta del servidor (si está configurado)
            String taxRecipient = plugin.getConfig().getString("economy.tax-recipient", "");
            if (taxAmount > 0 && !taxRecipient.isBlank()) {
                plugin.logInfo("Impuesto de " + taxAmount + " recogido para el servidor");
            }

            // Consumir ítems configurados como consumables
            if (!RequirementChecker.consumeItems(plugin, player, craft)) {
                event.setCancelled(true);
                notifyOnce(player, id, "<red>No tienes los ítems necesarios para completar el craft.</red>");
                return;
            }

            // Registrar dinero gastado en estadísticas
            plugin.getStats().addMoneySpent(player, craft.getId(), playerCost);
        }

        plugin.getCooldowns().mark(player, craft);
        recordStat(player, craft, amount);
        playEffects(player, craft);

        // Notificar a la red de stats del craft completado (crafts locales, no compartidos entre servidores)
        plugin.getNetworkIntegration().notifyCraftCompleted(player, id);
    }

    // --- Forja (transformación) ---

    @EventHandler
    public void onPrepareSmithing(PrepareSmithingEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        CraftRecipe craft = smithingCraft(event.getInventory().getRecipe());
        if (craft == null) {
            return;
        }

        // Verificar login (si ValhalaLogin está activo y requiere autenticación)
        if (!plugin.getLoginIntegration().canCraft(player)) {
            event.setResult(null);
            notifyOnce(player, craft.getId(), "<red>Debes iniciar sesión para craftear.</red>");
            return;
        }

        // Verificar resource pack (si ValhalaPack está activo y requiere pack)
        if (!plugin.getPackIntegration().hasResourcePack(player)) {
            event.setResult(null);
            plugin.getPackIntegration().notifyMissingPack(player);
            notifyOnce(player, craft.getId(), "<red>Se requiere un resource pack para craftear este ítem.</red>");
            return;
        }

        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
        if (check.failed()) {
            event.setResult(null);
            notifyOnce(player, craft.getId(), check.message());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSmith(SmithItemEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        CraftRecipe craft = smithingCraft(event.getInventory().getRecipe());
        if (craft == null) {
            return;
        }

        // Verificar login (si ValhalaLogin está activo y requiere autenticación)
        if (!plugin.getLoginIntegration().canCraft(player)) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), "<red>Debes iniciar sesión para craftear.</red>");
            return;
        }

        // Verificar resource pack (si ValhalaPack está activo y requiere pack)
        if (!plugin.getPackIntegration().hasResourcePack(player)) {
            event.setCancelled(true);
            plugin.getPackIntegration().notifyMissingPack(player);
            notifyOnce(player, craft.getId(), "<red>Se requiere un resource pack para craftear este ítem.</red>");
            return;
        }

        if (plugin.getCooldowns().remaining(player, craft) > 0) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), "<red>Debes esperar <white>"
                    + plugin.getCooldowns().remaining(player, craft)
                    + "s</white> para volver a usar esto.</red>");
            return;
        }

        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
        if (check.failed()) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), check.message());
            return;
        }

        // Modo cobro con descuento e impuesto
        if (craft.isChargeMode() && craft.getCost() > 0) {
            double[] costs = RequirementChecker.calculateFinalCost(plugin, player, craft);
            double playerCost = costs[0];

            if (!plugin.getCurrencyManager().has(player, "vault", playerCost)) {
                event.setCancelled(true);
                notifyOnce(player, craft.getId(), "<red>No tienes suficiente dinero para pagar el coste.</red>");
                return;
            }
            if (!plugin.getCurrencyManager().withdraw(player, "vault", playerCost)) {
                event.setCancelled(true);
                notifyOnce(player, craft.getId(), "<red>No se pudo cobrar el coste del craft.</red>");
                return;
            }
            String taxRecipient = plugin.getConfig().getString("economy.tax-recipient", "");
            if (costs[1] > 0 && !taxRecipient.isBlank()) {
                plugin.logInfo("Impuesto de " + costs[1] + " recogido para el servidor");
            }

            if (!RequirementChecker.consumeItems(plugin, player, craft)) {
                event.setCancelled(true);
                notifyOnce(player, craft.getId(), "<red>No tienes los ítems necesarios para completar el craft.</red>");
                return;
            }

            plugin.getStats().addMoneySpent(player, craft.getId(), costs[0]);
        }

        plugin.getCooldowns().mark(player, craft);
        recordStat(player, craft, 1);
        playEffects(player, craft);

        // Notificar a la red de stats del craft completado (crafts locales, no compartidos entre servidores)
        plugin.getNetworkIntegration().notifyCraftCompleted(player, craft.getId());
    }

    private CraftRecipe smithingCraft(Recipe recipe) {
        String id = craftId(recipe);
        return id == null ? null : plugin.getCraftManager().getCraft(id);
    }

    // --- Brujería (pociones personalizadas) ---

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrew(org.bukkit.event.inventory.BrewEvent event) {
        if (!plugin.getConfig().getBoolean("crafts.brewing.enabled", true)) {
            return;
        }
        BrewerInventory contents = event.getContents();
        if (contents == null) {
            return;
        }

        // Ingrediente consumido: la ranura 3
        ItemStack ingredient = contents.getIngredient();
        if (ingredient == null || ingredient.getType().isAir()) {
            return;
        }

        // Buscar una receta de brujería que coincida: base + ingrediente
        CraftRecipe match = null;
        ItemStack basePotion = null;
        for (int slot = 0; slot <= 2; slot++) {
            ItemStack potion = contents.getItem(slot);
            if (potion == null || potion.getType().isAir()) {
                continue;
            }
            for (CraftRecipe craft : plugin.getCraftManager().getCrafts().values()) {
                if (!CraftRecipe.isBrewing(craft.getType())) {
                    continue;
                }
                if (craft.getBrewingIngredient() == null) {
                    continue;
                }
                if (!ingredient.isSimilar(craft.getBrewingIngredient())) {
                    continue;
                }
                // Comprobar base
                if (!matchesBrewingBase(potion, craft.getBrewingBase())) {
                    continue;
                }
                match = craft;
                basePotion = potion;
                break;
            }
            if (match != null) {
                break;
            }
        }

        if (match == null) {
            return;
        }

        // Anular el resultado vanilla y colocar nuestra poción personalizada
        event.setCancelled(true);
        ItemStack result = match.getResult().toItemStack();
        if (result == null || result.getType().isAir()) {
            return;
        }

        // Conservar datos de la poción base (tipo, color, efectos) si no se sobreescriben
        ItemMeta baseMeta = basePotion != null ? basePotion.getItemMeta() : null;
        ItemMeta resultMeta = result.getItemMeta();
        if (baseMeta instanceof PotionMeta bm && resultMeta instanceof PotionMeta rm) {
            if (match.getResult().potionType == null) {
                rm.setBasePotionType(bm.getBasePotionType());
            }
            if (match.getResult().color == null && bm.hasColor()) {
                rm.setColor(bm.getColor());
            }
            // Los efectos personalizados de la receta ya se aplicaron en toItemStack
        }
        result.setAmount(1);

        // Colocar el resultado en las 3 ranuras de poción
        for (int slot = 0; slot <= 2; slot++) {
            contents.setItem(slot, result.clone());
        }

        // Consumir 1 unidad del ingrediente
        if (ingredient.getAmount() > 1) {
            ingredient.setAmount(ingredient.getAmount() - 1);
            contents.setIngredient(ingredient);
        } else {
            contents.setIngredient(new ItemStack(Material.AIR));
        }

        // Estadísticas, efectos y sonido para el jugador que esté interactuando
        Player player = brewingPlayer(event.getBlock());
        if (player != null) {
            recordStat(player, match, 1);
            playEffects(player, match);
        }
    }

    private boolean matchesBrewingBase(ItemStack potion, ItemStack recipeBase) {
        if (potion == null || recipeBase == null) {
            return false;
        }
        if (!isPotionMaterial(potion.getType().name())) {
            return false;
        }
        if (!isPotionMaterial(recipeBase.getType().name())) {
            return false;
        }
        if (recipeBase.getItemMeta() instanceof PotionMeta bm) {
            PotionType baseType = bm.getBasePotionType();
            if (potion.getItemMeta() instanceof PotionMeta pm) {
                if (baseType != null && pm.getBasePotionType() != baseType) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isPotionMaterial(String raw) {
        return switch (raw.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "POTION", "SPLASH_POTION", "LINGERING_POTION" -> true;
            default -> false;
        };
    }

    /** Intenta hallar el jugador que está usando la mesa de brujería. */
    private Player brewingPlayer(Block block) {
        if (block == null) {
            return null;
        }
        for (Player player : block.getWorld().getPlayers()) {
            if (player.getLocation().distanceSquared(block.getLocation()) <= 25) {
                return player;
            }
        }
        return null;
    }

    // --- Horno, ahumador, alto horno y cortapiedras ---

    @EventHandler(ignoreCancelled = true)
    public void onCookTake(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        String craftType = switch (top.getType()) {
            case FURNACE -> "furnace";
            case BLAST_FURNACE -> "blast_furnace";
            case SMOKER -> "smoker";
            case STONECUTTER -> "stonecutter";
            case BREWING -> "brewing";
            default -> null;
        };
        if (craftType == null) {
            return;
        }

        int resultSlot = top.getType() == InventoryType.STONECUTTER ? 1 : 2;
        if (event.getRawSlot() != resultSlot) {
            return;
        }

        ItemStack result = top.getItem(resultSlot);
        if (result == null || result.getType().isAir()) {
            return;
        }

        ItemStack input = top.getItem(0);
        CraftRecipe craft = findCookingCraft(craftType, input, result);
        if (craft == null) {
            return;
        }

        int amount = Math.max(1, result.getAmount());
        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft, amount);
        if (check.failed()) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), check.message());
            return;
        }
        if (!RequirementChecker.charge(plugin, player, craft)) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), "<red>No tienes suficiente dinero para pagar el coste.</red>");
            return;
        }
        recordStat(player, craft, amount);
        playEffects(player, craft);
    }

    // --- Fogata ---

    @EventHandler(ignoreCancelled = true)
    public void onCampfireTake(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block.getType() != Material.CAMPFIRE && block.getType() != Material.SOUL_CAMPFIRE) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!(block.getState() instanceof Campfire campfire)) {
            return;
        }

        if (!hand.getType().isAir()) {
            CraftRecipe craft = findCookingCraft("campfire", hand, null);
            if (craft == null) {
                return;
            }
            RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
            if (check.failed()) {
                event.setCancelled(true);
                notifyOnce(player, craft.getId(), check.message());
            }
            return;
        }

        for (int i = 0; i < campfire.getSize(); i++) {
            ItemStack cooking = campfire.getItem(i);
            if (cooking == null || cooking.getType().isAir()) {
                continue;
            }
            CraftRecipe craft = findCampfireCraft(cooking);
            if (craft == null) {
                continue;
            }
            RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
            if (check.failed()) {
                event.setCancelled(true);
                notifyOnce(player, craft.getId(), check.message());
                return;
            }
        }
    }

    // --- Afiladora (grindstone) ---

    @EventHandler
    public void onPrepareGrindstone(PrepareGrindstoneEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        GrindstoneInventory inv = event.getInventory();
        ItemStack upper = inv.getUpperItem();
        ItemStack lower = inv.getLowerItem();
        if (upper == null || upper.getType().isAir()
                || lower == null || lower.getType().isAir()) {
            return;
        }
        CraftRecipe craft = findGrindstoneCraft(upper, lower);
        if (craft == null) {
            return;
        }
        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft);
        if (check.failed()) {
            event.setResult(null);
            notifyOnce(player, craft.getId(), check.message());
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onGrindstoneTake(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Inventory top = event.getView().getTopInventory();
        if (top.getType() != InventoryType.GRINDSTONE) {
            return;
        }
        if (event.getRawSlot() != 2) {
            return;
        }
        ItemStack result = top.getItem(2);
        if (result == null || result.getType().isAir()) {
            return;
        }
        GrindstoneInventory inv = (GrindstoneInventory) top;
        CraftRecipe craft = findGrindstoneCraft(inv.getUpperItem(), inv.getLowerItem());
        if (craft == null) {
            return;
        }
        int amount = Math.max(1, result.getAmount());
        RequirementChecker.Result check = RequirementChecker.check(plugin, player, craft, amount);
        if (check.failed()) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), check.message());
            return;
        }
        if (!RequirementChecker.charge(plugin, player, craft)) {
            event.setCancelled(true);
            notifyOnce(player, craft.getId(), "<red>No tienes suficiente dinero para pagar el coste.</red>");
            return;
        }
        recordStat(player, craft, amount);
        playEffects(player, craft);
    }

    private CraftRecipe findGrindstoneCraft(ItemStack upper, ItemStack lower) {
        for (CraftRecipe craft : plugin.getCraftManager().getCrafts().values()) {
            if (!CraftRecipe.isGrindstone(craft.getType())) {
                continue;
            }
            if (craft.getGrindstoneUpper() == null || craft.getGrindstoneLower() == null) {
                continue;
            }
            if (upper.isSimilar(craft.getGrindstoneUpper())
                    && lower.isSimilar(craft.getGrindstoneLower())) {
                return craft;
            }
        }
        return null;
    }

    /** Coincide con la entrada cruda o con el resultado ya cocinado de la fogata. */
    private CraftRecipe findCampfireCraft(ItemStack stack) {
        CraftRecipe byInput = findCookingCraft("campfire", stack, null);
        if (byInput != null) {
            return byInput;
        }
        for (CraftRecipe craft : plugin.getCraftManager().getCrafts().values()) {
            if (!"campfire".equals(CraftRecipe.normalizeType(craft.getType()))
                    || craft.getResult() == null) {
                continue;
            }
            ItemStack expectedResult = craft.getResult().toItemStack();
            if (expectedResult != null && expectedResult.isSimilar(stack)) {
                return craft;
            }
        }
        return null;
    }

    /** Busca el craft de cocina que corresponde a la entrada y el resultado. */
    private CraftRecipe findCookingCraft(String type, ItemStack input, ItemStack result) {
        if (input == null || input.getType().isAir()) {
            return null;
        }
        for (CraftRecipe craft : plugin.getCraftManager().getCrafts().values()) {
            if (!type.equals(CraftRecipe.normalizeType(craft.getType()))) {
                continue;
            }
            ItemStack expectedInput = craft.getInput();
            if (expectedInput == null) {
                expectedInput = craft.getIngredients().get('A');
            }
            if (expectedInput == null || !expectedInput.isSimilar(input)) {
                continue;
            }
            if (result != null && !result.getType().isAir() && craft.getResult() != null) {
                ItemStack expectedResult = craft.getResult().toItemStack();
                if (expectedResult != null && !expectedResult.isSimilar(result)) {
                    continue;
                }
            }
            return craft;
        }
        return null;
    }

    // --- Utilidades ---

    public String craftId(Recipe recipe) {
        if (!(recipe instanceof Keyed keyed)) {
            return null;
        }
        NamespacedKey key = keyed.getKey();
        if (key == null || !key.getNamespace().equalsIgnoreCase(plugin.getName())) {
            return null;
        }
        return key.getKey();
    }

    /** Registra el crafteo en las estadísticas y aplica límites (ya comprobados en check). */
    private void recordStat(Player player, CraftRecipe craft, int amount) {
        CraftStats stats = plugin.getStats();
        if (stats != null) {
            stats.record(player, craft, amount);
        }
    }

    /** Reproduce el sonido y las partículas configurados para el craft. */
    private void playEffects(Player player, CraftRecipe craft) {
        playEffects(player, craft, player == null ? null : player.getLocation());
    }

    public void playEffects(Player player, CraftRecipe craft, org.bukkit.Location location) {
        if (craft == null) {
            return;
        }
        if (craft.getSound() != null && !craft.getSound().isBlank() && player != null) {
            try {
                org.bukkit.Sound sound = org.bukkit.Sound.valueOf(craft.getSound().toUpperCase(java.util.Locale.ROOT));
                player.playSound(player.getLocation(), sound, 1f, 1f);
            } catch (IllegalArgumentException ignored) {
                // Nombre de sonido inválido: se ignora
            }
        }
        if (craft.getParticle() != null && !craft.getParticle().isBlank()
                && location != null && player != null) {
            try {
                org.bukkit.Particle particle = org.bukkit.Particle.valueOf(
                        craft.getParticle().toUpperCase(java.util.Locale.ROOT));
                location.getWorld().spawnParticle(particle, location.add(0, 1, 0), 5);
            } catch (IllegalArgumentException ignored) {
                // Nombre de partícula inválido: se ignora
            }
        }
    }

    /** Añade al resultado visible en la mesa el lore de cumplimiento de requisitos. */
    private void addRequirementLore(Player player, CraftRecipe craft, ItemStack result) {
        ItemMeta meta = result.getItemMeta();
        if (meta == null) {
            return;
        }
        List<Component> lore = new ArrayList<>();
        var req = craft.getRequirements();
        boolean any = false;
        if (req.getMoney() > 0) {
            lore.add(Text.deserialize("<gray>Dinero: <green>✔</green> "
                    + EconomyHook.format(req.getMoney()) + " <dark_gray>(no se gasta)</dark_gray>"));
            any = true;
        }
        if (req.getLevel() > 0) {
            lore.add(Text.deserialize("<gray>Nivel: <green>✔</green> " + req.getLevel()
                    + " <dark_gray>(no se quita)</dark_gray>"));
            any = true;
        }
        if (req.getPermission() != null) {
            lore.add(Text.deserialize("<gray>Permiso: <green>✔</green> " + req.getPermission()));
            any = true;
        }
        if (req.getMission() != null) {
            lore.add(Text.deserialize("<gray>Misión: <green>✔</green> " + req.getMission()));
            any = true;
        }
        for (var item : req.getItems()) {
            int have = RequirementChecker.countItems(player, item);
            boolean ok = have >= item.getAmount();
            lore.add(Text.deserialize("<gray>Ítem: <" + (ok ? "green" : "red") + ">"
                    + (ok ? "✔" : "✘") + "</" + (ok ? "green" : "red") + "> " + item.getAmount()
                    + "x " + RequirementChecker.pretty(item.getMaterial())
                    + " <gray>(" + have + ")</gray>"));
            any = true;
        }
        if (!any) {
            lore.add(Text.deserialize("<gray>Sin requisitos adicionales.</gray>"));
        } else {
            lore.add(0, Text.deserialize("<green><bold>✔ Cumples los requisitos</bold></green>"));
        }
        List<Component> existing = meta.lore();
        if (existing != null) {
            lore.addAll(0, existing);
        }
        meta.lore(lore);
        result.setItemMeta(meta);
    }

    /** Aviso en la actionbar como máximo cada 1,5 s por craft. */
    private void notifyOnce(Player player, String craftId, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        Map<String, Long> notices = lastNotice.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>());
        long now = System.currentTimeMillis();
        Long last = notices.get(craftId);
        if (last == null || now - last > 1500) {
            notices.put(craftId, now);
            if (plugin.getMissionHud() != null) {
                plugin.getMissionHud().suppress(player, 1600);
            }
            player.sendActionBar(Text.deserialize(message));
        }
    }
}
