package com.valhala.craft.listener;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import com.valhala.craft.ValhalaCraftPlugin;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.PlayerChangeBeaconEffectEvent;
import io.papermc.paper.event.player.PlayerStonecutterRecipeSelectEvent;
import io.papermc.paper.event.player.PlayerTradeEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.inventory.BrewEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketEntityEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemMendEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerRiptideEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Alimenta el progreso de las misiones automáticas.
 *
 * <p>Más de 55 tipos de acción: mine, place, plant, harvest, till, fertilize,
 * kill, attack, hurt, die, pvp, respawn, craft, smelt, smith, anvil, enchant,
 * mend, brew, fish, breed, tame, shear, milk, leash, trade, buy, sell, eat,
 * drink, drop, pickup, open, break_tool, sleep, jump, mount, sneak, sprint,
 * chat, join, shoot, launch, travel, swim, glide, world, advancement, level,
 * book, riptide, beacon, lectern, stonecut y playtime. playtime lo actualiza
 * una tarea del plugin y buy/sell escuchan también las señales de compra/venta
 * de EssentialsX.</p>
 */
public class MissionListener implements Listener {

    private static final Set<Material> PLANTABLE = EnumSet.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS,
            Material.NETHER_WART, Material.COCOA, Material.SWEET_BERRY_BUSH,
            Material.MELON_STEM, Material.PUMPKIN_STEM, Material.TORCHFLOWER_CROP,
            Material.PITCHER_CROP, Material.BAMBOO, Material.MANGROVE_PROPAGULE);

    private static final Set<Material> CROPS = EnumSet.of(
            Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS,
            Material.NETHER_WART, Material.COCOA, Material.SWEET_BERRY_BUSH,
            Material.TORCHFLOWER_CROP, Material.PITCHER_CROP);

    private static final Set<Material> TILLABLE = EnumSet.of(
            Material.DIRT, Material.GRASS_BLOCK, Material.PODZOL, Material.MYCELIUM,
            Material.DIRT_PATH, Material.ROOTED_DIRT, Material.COARSE_DIRT);

    private static final Set<InventoryType> CONTAINERS = EnumSet.of(
            InventoryType.CHEST, InventoryType.BARREL, InventoryType.SHULKER_BOX,
            InventoryType.ENDER_CHEST, InventoryType.HOPPER, InventoryType.DISPENSER,
            InventoryType.DROPPER);

    private final ValhalaCraftPlugin plugin;
    private final Map<UUID, Double> travelBuffer = new HashMap<>();
    private final Map<UUID, Double> glideBuffer = new HashMap<>();
    private final Map<UUID, Double> swimBuffer = new HashMap<>();
    private final Map<Location, UUID> brewOwner = new HashMap<>();
    private final Map<Location, Long> brewTouch = new HashMap<>();

    public MissionListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
        registerEssentialsHook();
    }

    private boolean active(String type) {
        return plugin.getMissions() != null && plugin.getMissions().hasType(type);
    }

    // --- Bloques ---

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        String target = block.getType().name();
        if (active("mine")) {
            plugin.getMissions().track(event.getPlayer(), "mine", target, 1);
        }
        if (active("harvest") && isMatureCrop(block)) {
            plugin.getMissions().track(event.getPlayer(), "harvest", target, 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Material placed = event.getBlockPlaced().getType();
        String target = placed.name();
        if (active("place")) {
            plugin.getMissions().track(event.getPlayer(), "place", target, 1);
        }
        if (active("plant") && isPlantable(placed)) {
            plugin.getMissions().track(event.getPlayer(), "plant", target, 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHarvestBlock(PlayerHarvestBlockEvent event) {
        if (!active("harvest")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "harvest",
                event.getHarvestedBlock().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        if (!active("fertilize") || event.getPlayer() == null) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "fertilize",
                event.getBlock().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTill(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null || !EquipmentSlot.HAND.equals(event.getHand())) {
            return;
        }
        Block block = event.getClickedBlock();

        // Recordar quién usa la mesa de pociones para atribuir la BrewEvent.
        if (block.getType() == Material.BREWING_STAND && active("brew")) {
            Location key = block.getLocation();
            brewOwner.put(key, event.getPlayer().getUniqueId());
            brewTouch.put(key, System.currentTimeMillis());
        }

        if (!active("till") || !TILLABLE.contains(block.getType())) {
            return;
        }
        ItemStack hand = event.getPlayer().getInventory().getItemInMainHand();
        if (hand == null || !hand.getType().name().endsWith("_HOE")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "till", block.getType().name(), 1);
    }

    private boolean isPlantable(Material material) {
        return PLANTABLE.contains(material) || material.name().endsWith("_SAPLING")
                || material == Material.BROWN_MUSHROOM || material == Material.RED_MUSHROOM
                || material == Material.CRIMSON_FUNGUS || material == Material.WARPED_FUNGUS;
    }

    private boolean isMatureCrop(Block block) {
        if (!CROPS.contains(block.getType())) {
            return false;
        }
        return block.getBlockData() instanceof Ageable age && age.getAge() >= age.getMaximumAge();
    }

    // --- Pociones y estaciones ---

    @EventHandler(ignoreCancelled = true)
    public void onBrew(BrewEvent event) {
        if (!active("brew")) {
            return;
        }
        Location key = event.getBlock().getLocation();
        UUID uuid = brewOwner.remove(key);
        Long touched = brewTouch.remove(key);
        if (uuid == null || touched == null || System.currentTimeMillis() - touched > 60_000L) {
            return;
        }
        Player player = Bukkit.getPlayer(uuid);
        if (player == null) {
            return;
        }
        String target = "POTION";
        if (event.getResults() != null) {
            for (ItemStack result : event.getResults()) {
                if (result != null && !result.getType().isAir()) {
                    target = result.getType().name();
                    break;
                }
            }
        }
        plugin.getMissions().track(player, "brew", target, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onStonecut(PlayerStonecutterRecipeSelectEvent event) {
        if (!active("stonecut")) {
            return;
        }
        String target = "STONECUTTER";
        if (event.getStonecuttingRecipe() != null
                && event.getStonecuttingRecipe().getResult() != null) {
            target = event.getStonecuttingRecipe().getResult().getType().name();
        }
        plugin.getMissions().track(event.getPlayer(), "stonecut", target, 1);
    }

    // --- Combate ---

    @EventHandler(ignoreCancelled = true)
    public void onEntityDeath(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) {
            return;
        }
        String target = event.getEntityType().name();
        if (active("kill")) {
            plugin.getMissions().track(killer, "kill", target, 1);
        }
        if (active("pvp") && event.getEntity() instanceof Player) {
            plugin.getMissions().track(killer, "pvp", target, 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!active("attack")) {
            return;
        }
        Player attacker = null;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker == null) {
            return;
        }
        plugin.getMissions().track(attacker, "attack", event.getEntityType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHurt(EntityDamageEvent event) {
        if (!active("hurt") || !(event.getEntity() instanceof Player player)) {
            return;
        }
        plugin.getMissions().track(player, "hurt", event.getCause().name(), 1);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (active("die")) {
            plugin.getMissions().track(player, "die", "", 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!active("respawn")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "respawn", "", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!active("shoot") || !(event.getEntity() instanceof Player player)) {
            return;
        }
        String target = event.getProjectile() == null
                ? "ARROW" : event.getProjectile().getType().name();
        plugin.getMissions().track(player, "shoot", target, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(PlayerLaunchProjectileEvent event) {
        if (!active("launch")) {
            return;
        }
        Material item = event.getItemStack() == null
                ? Material.AIR : event.getItemStack().getType();
        // Arcos y ballestas ya cuentan para "shoot".
        if (item == Material.BOW || item == Material.CROSSBOW) {
            return;
        }
        String target = event.getProjectile() == null
                ? item.name() : event.getProjectile().getType().name();
        plugin.getMissions().track(event.getPlayer(), "launch", target, 1);
    }

    // --- Crafteo y estaciones ---

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!active("craft") || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack result = event.getRecipe().getResult();
        if (result != null && !result.getType().isAir()) {
            plugin.getMissions().track(player, "craft", result.getType().name(),
                    Math.max(1, result.getAmount()));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSmelt(FurnaceExtractEvent event) {
        if (!active("smelt")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "smelt",
                event.getItemType().name(), Math.max(1, event.getItemAmount()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onSmith(SmithItemEvent event) {
        if (!active("smith") || !(event.getView().getPlayer() instanceof Player player)) {
            return;
        }
        ItemStack result = event.getInventory().getResult();
        if (result != null && !result.getType().isAir()) {
            plugin.getMissions().track(player, "smith", result.getType().name(), 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAnvil(InventoryClickEvent event) {
        if (!active("anvil") || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (event.getView().getTopInventory().getType() != InventoryType.ANVIL
                || event.getRawSlot() != 2) {
            return;
        }
        ItemStack result = event.getView().getTopInventory().getItem(2);
        if (result == null || result.getType().isAir()) {
            return;
        }
        plugin.getMissions().track(player, "anvil", result.getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (!active("fish") || event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
            return;
        }
        String target = "FISH";
        if (event.getCaught() instanceof Item caughtItem) {
            target = caughtItem.getItemStack().getType().name();
        } else if (event.getCaught() != null && event.getCaught().getType() != EntityType.ITEM) {
            target = event.getCaught().getType().name();
        }
        plugin.getMissions().track(event.getPlayer(), "fish", target, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (!active("enchant")) {
            return;
        }
        plugin.getMissions().track(event.getEnchanter(), "enchant",
                event.getItem().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMend(PlayerItemMendEvent event) {
        if (!active("mend")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "mend",
                event.getItem().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemBreak(PlayerItemBreakEvent event) {
        if (!active("break_tool")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "break_tool",
                event.getBrokenItem().getType().name(), 1);
    }

    // --- Animales ---

    @EventHandler(ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (!active("breed") || !(event.getBreeder() instanceof Player player)) {
            return;
        }
        plugin.getMissions().track(player, "breed", event.getEntity().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (!active("tame") || !(event.getOwner() instanceof Player player)) {
            return;
        }
        plugin.getMissions().track(player, "tame", event.getEntity().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShear(PlayerShearEntityEvent event) {
        if (!active("shear")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "shear",
                event.getEntity().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEntity(PlayerBucketEntityEvent event) {
        if (!active("milk")) {
            return;
        }
        ItemStack result = event.getEntityBucket();
        if (result == null || result.getType() != Material.MILK_BUCKET) {
            return;
        }
        EntityType type = event.getEntity().getType();
        if (type != EntityType.COW && type != EntityType.MOOSHROOM) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "milk", type.name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent event) {
        if (!active("leash")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "leash",
                event.getEntity().getType().name(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (!active("mount") || !(event.getEntity() instanceof Player player)) {
            return;
        }
        plugin.getMissions().track(player, "mount", event.getMount().getType().name(), 1);
    }

    // --- Cubos y contenedores ---

    @EventHandler(ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!active("fill")) {
            return;
        }
        Block clicked = event.getBlockClicked();
        String target = clicked != null && clicked.getType() == Material.WATER ? "WATER_BUCKET"
                : clicked != null && clicked.getType() == Material.LAVA ? "LAVA_BUCKET"
                : clicked != null && clicked.getType() == Material.POWDER_SNOW ? "POWDER_SNOW_BUCKET"
                : event.getBucket() == null ? "BUCKET" : event.getBucket().name();
        plugin.getMissions().track(event.getPlayer(), "fill", target, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!active("empty")) {
            return;
        }
        String target = event.getBucket() == null ? "BUCKET" : event.getBucket().name();
        plugin.getMissions().track(event.getPlayer(), "empty", target, 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (!active("open") || !(event.getPlayer() instanceof Player player)) {
            return;
        }
        InventoryType type = event.getInventory().getType();
        if (!CONTAINERS.contains(type)) {
            return;
        }
        plugin.getMissions().track(player, "open", type.name(), 1);
    }

    // --- Comercio, objetos y consumo ---

    @EventHandler(ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent event) {
        ItemStack result = event.getTrade().getResult();
        if (result == null || result.getType().isAir()) {
            return;
        }
        String target = result.getType().name();
        int amount = Math.max(1, result.getAmount());
        if (active("trade")) {
            plugin.getMissions().track(event.getPlayer(), "trade", target, 1);
        }
        if (active("buy")) {
            plugin.getMissions().track(event.getPlayer(), "buy", target, amount);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!active("drop")) {
            return;
        }
        ItemStack stack = event.getItemDrop().getItemStack();
        if (stack.getType().isAir()) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "drop",
                stack.getType().name(), Math.max(1, stack.getAmount()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (!active("pickup") || !(event.getEntity() instanceof Player player)) {
            return;
        }
        ItemStack stack = event.getItem().getItemStack();
        if (stack.getType().isAir()) {
            return;
        }
        int picked = Math.max(1, stack.getAmount() - Math.max(0, event.getRemaining()));
        plugin.getMissions().track(player, "pickup", stack.getType().name(), picked);
    }

    @EventHandler(ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Material consumed = event.getItem().getType();
        if (active("eat")) {
            plugin.getMissions().track(event.getPlayer(), "eat", consumed.name(), 1);
        }
        if (active("drink") && (consumed == Material.POTION
                || consumed == Material.HONEY_BOTTLE || consumed == Material.MILK_BUCKET)) {
            plugin.getMissions().track(event.getPlayer(), "drink", consumed.name(), 1);
        }
    }

    // --- Jugador, progreso y movimiento ---

    @EventHandler(ignoreCancelled = true)
    public void onSleep(PlayerBedEnterEvent event) {
        if (!active("sleep") || event.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "sleep", "", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        if (!active("jump")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "jump", "", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!active("sneak") || !event.isSneaking()) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "sneak", "", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSprint(PlayerToggleSprintEvent event) {
        if (!active("sprint") || !event.isSprinting()) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "sprint", "", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!active("chat")) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getMissions().track(player, "chat", "", 1);
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!active("join")) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getMissions().track(player, "join", "", 1);
            }
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onAdvancement(PlayerAdvancementDoneEvent event) {
        if (!active("advancement")) {
            return;
        }
        if (event.getAdvancement() == null || event.getAdvancement().getDisplay() == null) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "advancement",
                event.getAdvancement().getKey().getKey(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLevel(PlayerLevelChangeEvent event) {
        if (!active("level") || event.getNewLevel() <= event.getOldLevel()) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "level", "",
                event.getNewLevel() - event.getOldLevel());
    }

    @EventHandler(ignoreCancelled = true)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (!active("world")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "world",
                event.getPlayer().getWorld().getName(), 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEditBook(PlayerEditBookEvent event) {
        if (!active("book") || !event.isSigning()) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "book", "WRITTEN_BOOK", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRiptide(PlayerRiptideEvent event) {
        if (!active("riptide")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "riptide", "TRIDENT", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBeacon(PlayerChangeBeaconEffectEvent event) {
        if (!active("beacon")) {
            return;
        }
        plugin.getMissions().track(event.getPlayer(), "beacon", "BEACON", 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        boolean travel = active("travel");
        boolean glide = active("glide");
        boolean swim = active("swim");
        if (!travel && !glide && !swim) {
            return;
        }
        if (event.getFrom().getWorld() != event.getTo().getWorld()) {
            UUID uuid = event.getPlayer().getUniqueId();
            travelBuffer.remove(uuid);
            glideBuffer.remove(uuid);
            swimBuffer.remove(uuid);
            return;
        }
        double distance = event.getFrom().distance(event.getTo());
        // Ignora teletransportes y saltos de lag.
        if (distance <= 0 || distance > 20) {
            return;
        }
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (travel) {
            accumulate(travelBuffer, uuid, distance, blocks -> {
                if (player.isOnline()) {
                    plugin.getMissions().track(player, "travel", "", blocks);
                }
            });
        }
        if (glide && player.isGliding()) {
            accumulate(glideBuffer, uuid, distance, blocks -> {
                if (player.isOnline()) {
                    plugin.getMissions().track(player, "glide", "", blocks);
                }
            });
        }
        if (swim && player.isInWater() && !player.isInsideVehicle()) {
            accumulate(swimBuffer, uuid, distance, blocks -> {
                if (player.isOnline()) {
                    plugin.getMissions().track(player, "swim", "", blocks);
                }
            });
        }
    }

    private void accumulate(Map<UUID, Double> buffer, UUID uuid, double distance,
                            java.util.function.IntConsumer consumer) {
        double total = buffer.getOrDefault(uuid, 0.0) + distance;
        int blocks = (int) total;
        if (blocks <= 0) {
            buffer.put(uuid, total);
            return;
        }
        buffer.put(uuid, total - blocks);
        consumer.accept(blocks);
    }

    /** Limpia los acumuladores, la mesa de pociones y el HUD al salir. */
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        travelBuffer.remove(uuid);
        glideBuffer.remove(uuid);
        swimBuffer.remove(uuid);
        brewOwner.entrySet().removeIf(entry -> uuid.equals(entry.getValue()));
        if (plugin.getMissionHud() != null) {
            plugin.getMissionHud().forget(uuid);
        }
    }

    // --- Hook con EssentialsX (comprar/vender en carteles) ---

    @SuppressWarnings("unchecked")
    private void registerEssentialsHook() {
        if (plugin.getServer().getPluginManager().getPlugin("Essentials") == null) {
            return;
        }
        try {
            Class<?> raw = Class.forName("net.ess3.api.events.SignTransactionEvent");
            if (!Event.class.isAssignableFrom(raw)) {
                return;
            }
            Class<? extends Event> eventClass = (Class<? extends Event>) raw;
            plugin.getServer().getPluginManager().registerEvent(eventClass, this,
                    EventPriority.MONITOR, (listener, event) -> handleEssentialsTransaction(event),
                    plugin, true);
        } catch (Throwable ignored) {
            // Essentials no disponible o versión distinta: buy/sell siguen funcionando
            // con aldeanos y /vc mision dar.
        }
    }

    private void handleEssentialsTransaction(Event event) {
        try {
            if (!active("buy") && !active("sell")) {
                return;
            }
            Object user = event.getClass().getMethod("getUser").invoke(event);
            if (user == null) {
                return;
            }
            var baseMethod = user.getClass().getMethod("getBase");
            baseMethod.setAccessible(true);
            Object base = baseMethod.invoke(user);
            if (!(base instanceof Player player)) {
                return;
            }
            ItemStack item = (ItemStack) event.getClass().getMethod("getItemStack").invoke(event);
            if (item == null || item.getType().isAir()) {
                return;
            }
            Object type = event.getClass().getMethod("getTransactionType").invoke(event);
            if (type == null) {
                return;
            }
            int amount = Math.max(1, item.getAmount());
            switch (type.toString()) {
                case "BUY" -> plugin.getMissions().track(player, "buy",
                        item.getType().name(), amount);
                case "SELL" -> plugin.getMissions().track(player, "sell",
                        item.getType().name(), amount);
                default -> {
                }
            }
        } catch (Throwable ignored) {
            // No romper la transacción si el hook falla.
        }
    }
}
