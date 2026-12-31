package com.valhala.craft.listener;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.CustomEnchantments;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareSmithingEvent;
import org.bukkit.event.inventory.SmithItemEvent;
import org.bukkit.inventory.AnvilInventory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Efectos de los encantamientos personalizados de ValhalaCraft.
 *
 * <p>Soporta 21 efectos únicos divididos en:
 * <ul>
 *   <li>ARMA (10): vampiro, fuego, rayo, veneno, escarcha, aguijón, cazador, sagrado,
 *       oscuridad, veneno_oscuro, afilado, rompe_armadura, retorno, llama_eterna</li>
 *   <li>ARMADURA (5): coraza, guardián, ancla, phoenix, profundidad</li>
 *   <li>HERRAMIENTA (3): fortuna_minera, profundidad, aguijón</li>
 *   <li>UTILIDAD (4): veloz, protector, lumínico, tranquilo</li>
 * </ul>
 *
 * <p>Los niveles se leen del PersistentDataContainer de armas, herramientas y
 * piezas de armadura; no hace falta ningún plugin extra.</p>
 */
public class CustomEnchantListener implements Listener {

    private final ValhalaCraftPlugin plugin;
    private boolean applyingSecondary;

    public CustomEnchantListener(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
    }

    // ========================================================================
    // ARMAS: vampiro, fuego, rayo, veneno, escarcha, aguijón, cazador, sagrado,
    //        oscuridad, veneno_oscuro, afilado, rompe_armadura, retorno,
    //        llama_eterna
    // ========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (applyingSecondary) {
            return;
        }
        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }
        if (!(event.getEntity() instanceof LivingEntity target) || target == attacker) {
            return;
        }
        ItemStack weapon = attacker.getInventory().getItemInMainHand();
        if (weapon == null || weapon.getType().isAir()) {
            return;
        }
        Map<String, Integer> enchants = CustomEnchantments.all(weapon);
        if (enchants.isEmpty()) {
            return;
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        double damage = event.getFinalDamage();

        // --- Vampiro: cura al atacante ---
        int vampiro = enchants.getOrDefault("vampiro", 0);
        if (vampiro > 0 && damage > 0) {
            double heal = Math.min(8.0, CustomEnchantments.get("vampiro").getHealAmount() * vampiro);
            attacker.heal(heal);
        }

        // --- Fuego: prender fuego al objetivo ---
        int fuego = enchants.getOrDefault("fuego", 0);
        if (fuego > 0 && random.nextDouble() < Math.min(0.8, 0.15 * fuego)) {
            target.setFireTicks(Math.max(target.getFireTicks(), 40 * fuego));
        }

        // --- Rayo: invocar rayo + daño extra ---
        int rayo = enchants.getOrDefault("rayo", 0);
        if (rayo > 0 && random.nextDouble() < Math.min(0.6, 0.08 * rayo)) {
            target.getWorld().strikeLightningEffect(target.getLocation());
            applyingSecondary = true;
            try {
                target.damage(Math.min(10.0, 2.0 * rayo), attacker);
            } finally {
                applyingSecondary = false;
            }
        }

        // --- Veneno: envenenar al objetivo ---
        int veneno = enchants.getOrDefault("veneno", 0);
        if (veneno > 0 && random.nextDouble() < Math.min(0.8, 0.20 * veneno)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 60 * veneno, 0));
        }

        // --- Escarcha: ralentizar al objetivo ---
        int escarcha = enchants.getOrDefault("escarcha", 0);
        if (escarcha > 0 && random.nextDouble() < Math.min(0.8, 0.25 * escarcha)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40 * escarcha, 1));
        }

        // --- Aguijón: daño extra a artrópodos ---
        int aguijon = enchants.getOrDefault("aguijon", 0);
        if (aguijon > 0) {
            EntityType et = target.getType();
            boolean isArthropod = et == EntityType.SPIDER
                    || et == EntityType.CAVE_SPIDER
                    || et == EntityType.SILVERFISH
                    || et == EntityType.BEE
                    || et == EntityType.ENDERMITE;
            if (isArthropod) {
                target.damage(Math.min(10.0, 2.5 * aguijon), attacker);
            }
        }

        // --- Cazador: daño extra a monstruos ---
        int cazador = enchants.getOrDefault("cazador", 0);
        if (cazador > 0 && target instanceof Monster) {
            target.damage(Math.min(8.0, 1.5 * cazador), attacker);
        }

        // --- Sagrado: daño extra a no-muertos ---
        int sagrado = enchants.getOrDefault("sagrado", 0);
        if (sagrado > 0) {
            boolean isUndead = target.getType() == EntityType.ZOMBIE
                    || target.getType() == EntityType.SKELETON
                    || target.getType() == EntityType.WITHER
                    || target.getType() == EntityType.ZOMBIE_VILLAGER
                    || target.getType() == EntityType.HUSK
                    || target.getType() == EntityType.DROWNED
                    || target.getType() == EntityType.PHANTOM;
            if (isUndead) {
                target.damage(Math.min(10.0, 3.0 * sagrado), attacker);
            }
        }

        // --- Oscuridad: cegueira al objetivo ---
        int oscuridad = enchants.getOrDefault("oscuridad", 0);
        if (oscuridad > 0 && random.nextDouble() < Math.min(0.7, 0.20 * oscuridad)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40 * oscuridad, 0));
        }

        // --- Veneno Oscuro: veneno más fuerte y duradero ---
        int venenoOscuro = enchants.getOrDefault("veneno_oscuro", 0);
        if (venenoOscuro > 0 && random.nextDouble() < Math.min(0.7, 0.18 * venenoOscuro)) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 100 * venenoOscuro, 1));
        }

        // --- Afilado: daño base extra ---
        int afilado = enchants.getOrDefault("afilado", 0);
        if (afilado > 0) {
            double extra = CustomEnchantments.get("afilado").getDamageBonus() * afilado;
            event.setDamage(event.getDamage() + extra);
        }

        // --- Rompe Armadura: ignorar parte de la armadura ---
        int rompeArmadura = enchants.getOrDefault("rompe_armadura", 0);
        if (rompeArmadura > 0) {
            double ignore = CustomEnchantments.get("rompe_armadura").getArmorIgnore() * rompeArmadura;
            double current = event.getDamage();
            event.setDamage(current * (1.0 - Math.min(0.8, ignore)));
        }

        // --- Retorno: devolver daño al atacante ---
        int retorno = enchants.getOrDefault("retorno", 0);
        if (retorno > 0 && damage > 0) {
            applyingSecondary = true;
            try {
                double reflect = Math.min(4.0, 1.0 * retorno);
                attacker.damage(reflect, target);
            } finally {
                applyingSecondary = false;
            }
        }

        // --- Llama Eterna: fuego que no se apaga fácilmente ---
        int llamaEterna = enchants.getOrDefault("llama_eterna", 0);
        if (llamaEterna > 0 && random.nextDouble() < Math.min(0.9, 0.30 * llamaEterna)) {
            target.setFireTicks(Math.max(target.getFireTicks(), 100 * llamaEterna));
        }
    }

    // ========================================================================
    // ARMADURA: coraza, guardián, ancla, phoenix, profundidad
    // ========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamaged(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        // --- Coraza: reducir daño recibido ---
        int totalCoraza = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && !armor.getType().isAir()) {
                totalCoraza += CustomEnchantments.levelOf(armor, "coraza");
            }
        }
        if (totalCoraza > 0) {
            double reduction = Math.min(0.60, 0.04 * totalCoraza);
            event.setDamage(event.getDamage() * (1.0 - reduction));
        }

        // --- Guardián: resistencia a explosiones ---
        int guardián = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && !armor.getType().isAir()) {
                guardián += CustomEnchantments.levelOf(armor, "guardian");
            }
        }
        if (guardián > 0 && (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)) {
            double reduction = Math.min(0.80, 0.20 * guardián);
            event.setDamage(event.getDamage() * (1.0 - reduction));
        }

        // --- Ancla: no ser derribado por explosiones ---
        int ancla = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && !armor.getType().isAir()) {
                ancla += CustomEnchantments.levelOf(armor, "ancla");
            }
        }
        if (ancla > 0 && (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                || event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION)) {
            event.setCancelled(randomChance(0.15 * ancla));
        }

        // --- Profundidad: resistencia en agua/lava ---
        int profundidad = 0;
        for (ItemStack armor : player.getInventory().getArmorContents()) {
            if (armor != null && !armor.getType().isAir()) {
                profundidad += CustomEnchantments.levelOf(armor, "profundidad");
            }
        }
        if (profundidad > 0) {
            if (player.isInWater() || player.isInLava()) {
                double reduction = Math.min(0.50, 0.10 * profundidad);
                event.setDamage(event.getDamage() * (1.0 - reduction));
            }
        }
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        ItemStack chest = player.getInventory().getChestplate();
        if (chest != null && !chest.getType().isAir()) {
            int phoenix = CustomEnchantments.levelOf(chest, "phoenix");
            if (phoenix > 0 && randomChance(0.25 * phoenix)) {
                event.setKeepInventory(true);
                event.setDroppedExp(0);
                event.getDrops().clear();
                player.setHealth(player.getMaxHealth() / 2.0);
                player.setFoodLevel(20);
                player.sendMessage(org.bukkit.ChatColor.GREEN + "✦ Phoenix te ha resucitado.");
            }
        }
    }

    // ========================================================================
    // HERRAMIENTAS: fortuna_minera, profundidad, aguijón, excavador_3x3,
    // excavador_5x5, pala_arena, hacha_talador
    // ========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (event.isCancelled()) {
            return;
        }
        Player player = event.getPlayer();
        if (player.getGameMode().name().equals("CREATIVE")) {
            return;
        }
        Block block = event.getBlock();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (tool == null || tool.getType().isAir()) {
            return;
        }

        Map<String, Integer> enchants = CustomEnchantments.all(tool);
        if (enchants.isEmpty()) {
            return;
        }

        // --- Pala arena: solo arena, tierra, grava ---
        int palaArena = enchants.getOrDefault("pala_arena", 0);
        if (palaArena > 0) {
            if (!isPalableMaterial(block.getType())) {
                event.setCancelled(true);
                return;
            }
        }

        // --- Excavador 3x3 ---
        int excava3x3 = enchants.getOrDefault("excavador_3x3", 0);
        if (excava3x3 > 0) {
            romperArea(event, player, block, tool, 1);
        }

        // --- Excavador 5x5 ---
        int excava5x5 = enchants.getOrDefault("excavador_5x5", 0);
        if (excava5x5 > 0) {
            romperArea(event, player, block, tool, 2);
        }

        // --- Hacha talador: talar árbol entero ---
        int hachaTalador = enchants.getOrDefault("hacha_talador", 0);
        if (hachaTalador > 0 && esMadera(block.getType())) {
            talarArbol(event, player, block);
            return;
        }

        // --- Fortuna minera ---
        int fortuna = enchants.getOrDefault("fortuna_minera", 0);
        if (fortuna > 0 && isOre(block.getType())) {
            if (ThreadLocalRandom.current().nextDouble() >= Math.min(0.8, 0.15 * fortuna)) {
                return;
            }
            List<ItemStack> drops = new ArrayList<>(block.getDrops(tool, player));
            if (drops.isEmpty()) {
                return;
            }
            ItemStack extra = drops.get(ThreadLocalRandom.current().nextInt(drops.size())).clone();
            if (extra.getType().isAir()) {
                return;
            }
            var leftover = player.getInventory().addItem(extra);
            leftover.values().forEach(stack ->
                    player.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), stack));
        }
    }

    /** Rompe un área cuadrada alrededor del bloque (radio r). */
    private void romperArea(BlockBreakEvent event, Player player, Block centro, ItemStack tool, int radio) {
        World mundo = player.getWorld();
        Location loc = centro.getLocation();
        for (int x = -radio; x <= radio; x++) {
            for (int z = -radio; z <= radio; z++) {
                for (int y = -radio; y <= radio; y++) {
                    Block bl = mundo.getBlockAt(loc.getBlockX() + x, loc.getBlockY() + y, loc.getBlockZ() + z);
                    if (bl == null || bl == centro) continue;
                    if (bl.getType().isAir()) continue;
                    if (!bl.getType().isSolid()) continue;
                    if (bl.getType() == Material.BEDROCK) continue;
                    bl.breakNaturally(tool);
                }
            }
        }
    }

    /** Tala todo el árbol conectado (madera y hojas). */
    private void talarArbol(BlockBreakEvent event, Player player, Block inicio) {
        World mundo = player.getWorld();
        Set<Block> visited = new HashSet<>();
        Queue<Block> cola = new LinkedList<>();
        cola.add(inicio);

        while (!cola.isEmpty()) {
            Block actual = cola.poll();
            if (actual == null || visited.contains(actual)) continue;
            visited.add(actual);

            Material mat = actual.getType();
            if (!esMadera(mat) && mat != Material.OAK_LEAVES
                    && mat != Material.ACACIA_LEAVES && mat != Material.BIRCH_LEAVES
                    && mat != Material.DARK_OAK_LEAVES && mat != Material.JUNGLE_LEAVES
                    && mat != Material.SPRUCE_LEAVES && mat != Material.MANGROVE_LEAVES
                    && mat != Material.CHERRY_LEAVES && mat != Material.ACACIA_LOG
                    && mat != Material.BIRCH_LOG && mat != Material.DARK_OAK_LOG
                    && mat != Material.JUNGLE_LOG && mat != Material.SPRUCE_LOG
                    && mat != Material.MANGROVE_LOG && mat != Material.CHERRY_LOG
                    && mat != Material.OAK_LOG) {
                continue;
            }

            actual.breakNaturally(player.getInventory().getItemInMainHand());

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block vecino = actual.getRelative(dx, dy, dz);
                        if (vecino != null && !visited.contains(vecino)) {
                            Material vMat = vecino.getType();
                            if (esMadera(vMat) || vMat == Material.OAK_LEAVES
                                    || vMat == Material.ACACIA_LEAVES
                                    || vMat == Material.BIRCH_LEAVES
                                    || vMat == Material.DARK_OAK_LEAVES
                                    || vMat == Material.JUNGLE_LEAVES
                                    || vMat == Material.SPRUCE_LEAVES
                                    || vMat == Material.MANGROVE_LEAVES
                                    || vMat == Material.CHERRY_LEAVES) {
                                cola.add(vecino);
                            }
                        }
                    }
                }
            }
        }
    }

    /** Verifica si un material es madera (log). */
    private boolean esMadera(Material material) {
        if (material == null) return false;
        String name = material.name();
        return name.endsWith("_LOG") || name.endsWith("_WOOD");
    }

    /** Verifica si un material es apto para pala_arena (arena, tierra, grava). */
    private boolean isPalableMaterial(Material material) {
        if (material == null) return false;
        return switch (material) {
            case SAND, RED_SAND, DIRT, COARSE_DIRT, GRAVEL, PODZOL, MYCELIUM -> true;
            default -> false;
        };
    }

    private boolean randomChance(double probability) {
        return ThreadLocalRandom.current().nextDouble() < Math.min(1.0, Math.max(0.0, probability));
    }

    private boolean isOre(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        return name.endsWith("_ORE") || material == Material.ANCIENT_DEBRIS;
    }

    // ========================================================================
    // YUNQUE: aplicar libro encantado personalizado sobre un ítem
    // ========================================================================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onAnvilClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getType() == InventoryType.ANVIL)) {
            return;
        }
        if (event.getRawSlot() != 2) {
            return; // Solo el slot de resultado del yunque
        }
        ItemStack target = event.getView().getTopInventory().getItem(0);
        ItemStack book = event.getView().getTopInventory().getItem(1);
        if (target == null || target.getType().isAir()) {
            return;
        }
        if (book == null || book.getType().isAir()) {
            return;
        }
        String bookEnchantId = findCustomEnchantId(book);
        if (bookEnchantId == null) {
            return;
        }
        int bookLevel = CustomEnchantments.levelOf(book, bookEnchantId);
        if (bookLevel <= 0) {
            return;
        }
        // Aplicar el encantamiento del libro al ítem objetivo
        ItemStack result = target.clone();
        CustomEnchantments.apply(result, bookEnchantId, bookLevel);
        event.setCurrentItem(result);
        event.setCancelled(true);
        event.setCursor(null);
        // Evitar que el libro se consuma (lo dejamos en el slot 1)
    }

    /** Busca si un ítem es un libro encantado personalizado (tiene algún ce_* en PDC). */
    private String findCustomEnchantId(ItemStack item) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return null;
        }
        for (String id : CustomEnchantments.getDefinitions().keySet()) {
            if (CustomEnchantments.levelOf(item, id) > 0) {
                return id;
            }
        }
        return null;
    }
}
