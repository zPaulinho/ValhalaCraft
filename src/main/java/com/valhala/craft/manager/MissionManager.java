package com.valhala.craft.manager;

import com.valhala.craft.ValhalaCraftPlugin;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Misiones que desbloquean crafts.
 *
 * <p>Las misiones se definen en {@code missions.yml} y el progreso se guarda en
 * {@code missions-data.yml}. Se actualizan solas con más de 55 tipos de
 * acciones: minar, colocar, plantar, cosechar, arar, abonar, matar, atacar,
 * recibir daño, morir, PvP, renacer, craftear, fundir, forjar, yunque,
 * encantar, reparar con XP, usar cortapiedras, preparar pociones, pescar,
 * criar, domar, esquilar, ordeñar, atar con correa, comerciar, comprar, vender,
 * comer, beber, soltar, recoger, abrir cofres, romper herramientas, dormir,
 * saltar, montar, agacharse, correr, hablar, conectarse, disparar, lanzar,
 * viajar, nadar, planear con elytra, cambiar de mundo, conseguir logros, subir
 * de nivel, firmar libros, usar atril, faro o tridente, y jugar. También se
 * pueden dar a mano con {@code /vc mision dar}.</p>
 */
public class MissionManager {

    private final ValhalaCraftPlugin plugin;
    private final File file;
    private final File definitionsFile;
    private final Map<UUID, Set<String>> completed = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> progress = new HashMap<>();
    private final Map<UUID, Set<String>> started = new HashMap<>();
    private final Map<String, MissionDefinition> definitions = new LinkedHashMap<>();
    private final Set<UUID> hudHidden = new HashSet<>();
    private boolean dirty;

    public MissionManager(ValhalaCraftPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "missions-data.yml");
        this.definitionsFile = new File(plugin.getDataFolder(), "missions.yml");
        loadDefinitions();
        load();
    }

    // --- Definiciones ---

    private void loadDefinitions() {
        definitions.clear();
        if (!definitionsFile.exists()) {
            plugin.saveResource("missions.yml", false);
        }
        if (!definitionsFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(definitionsFile);
        ConfigurationSection root = yaml.getConfigurationSection("missions");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) {
                continue;
            }
            MissionDefinition definition = new MissionDefinition(id.toLowerCase(Locale.ROOT));
            definition.name = section.getString("name", id);
            definition.description = section.getString("description", "");
            definition.category = section.getString("category", "General");
            definition.icon = section.getString("icon", "BOOK");
            definition.type = canonicalType(section.getString("type", "manual"));
            definition.target = section.getString("target", "");
            definition.amount = Math.max(1, section.getInt("amount", 1));
            definition.hidden = section.getBoolean("hidden", false);
            definition.announce = section.getBoolean("announce", false);
            definition.rewardMoney = section.getDouble("reward-money", 0);
            definition.rewardXp = section.getInt("reward-xp", 0);
            definition.rewardItems = new ArrayList<>(section.getStringList("reward-items"));
            definition.rewardCommands = new ArrayList<>(section.getStringList("reward-commands"));
            List<String> requiredList = section.getStringList("requires");
            if (requiredList.isEmpty()) {
                requiredList = section.getStringList("req");
            }
            for (String required : requiredList) {
                if (required != null && !required.isBlank()) {
                    definition.requires.add(required.trim().toLowerCase(Locale.ROOT));
                }
            }
            // Recompensas aleatorias: al completar, se elige una al azar de la lista
            List<String> randomRewards = section.getStringList("random-rewards");
            for (String reward : randomRewards) {
                if (reward != null && !reward.isBlank()) {
                    definition.randomRewards.add(reward.trim());
                }
            }
            definitions.put(definition.id, definition);
        }
    }

    public Map<String, MissionDefinition> getDefinitions() {
        return Collections.unmodifiableMap(definitions);
    }

    public MissionDefinition getDefinition(String id) {
        if (id == null) {
            return null;
        }
        return definitions.get(id.toLowerCase(Locale.ROOT));
    }

    /**
     * Normaliza el tipo de misión y acepta alias en español e inglés
     * (por ejemplo {@code romper}, {@code break} o {@code picar} son {@code mine}).
     */
    public static String canonicalType(String raw) {
        if (raw == null) {
            return "manual";
        }
        String value = raw.trim().toLowerCase(Locale.ROOT);
        return switch (value) {
            case "mine", "break", "picar", "romper", "minar", "dig", "excavar" -> "mine";
            case "place", "colocar", "poner", "construir" -> "place";
            case "plant", "plantar", "sembrar", "siembra" -> "plant";
            case "harvest", "cosechar", "crop", "cosecha" -> "harvest";
            case "till", "arar", "labrar" -> "till";
            case "kill", "matar", "mob", "eliminar" -> "kill";
            case "attack", "golpear", "hit", "pegar", "atacar" -> "attack";
            case "hurt", "takedamage", "recibirdano", "recibirdaño", "damage", "damage_taken" -> "hurt";
            case "die", "morir", "death", "muerte" -> "die";
            case "pvp", "matarjugadores", "killplayer" -> "pvp";
            case "craft", "craftear", "fabricar" -> "craft";
            case "smelt", "fundir", "cocinar", "cook" -> "smelt";
            case "smith", "forjar", "forge", "smithing", "forja" -> "smith";
            case "anvil", "yunque", "repair", "reparar" -> "anvil";
            case "fish", "pescar", "pesca" -> "fish";
            case "enchant", "encantar", "encantamiento" -> "enchant";
            case "breed", "criar", "cria" -> "breed";
            case "tame", "domar", "doma" -> "tame";
            case "shear", "esquilar", "esquila" -> "shear";
            case "milk", "ordenar", "ordeñar", "leche" -> "milk";
            case "trade", "comerciar", "intercambiar" -> "trade";
            case "buy", "comprar", "compra", "purchase" -> "buy";
            case "sell", "vender", "venta", "sale" -> "sell";
            case "eat", "comer", "consume", "consumir" -> "eat";
            case "drop", "soltar", "tirar", "soltaritems", "tiraritems" -> "drop";
            case "pickup", "recoger", "pick", "recogeritems" -> "pickup";
            case "sleep", "dormir", "descansar", "descanso" -> "sleep";
            case "jump", "saltar", "salto" -> "jump";
            case "mount", "montar", "jinete" -> "mount";
            case "sneak", "agacharse", "agachar", "sigilo" -> "sneak";
            case "chat", "hablar", "escribir", "message", "mensaje" -> "chat";
            case "join", "conectar", "entrar", "login" -> "join";
            case "travel", "move", "walk", "moverse", "caminar", "viajar", "correr" -> "travel";
            case "playtime", "jugar", "tiempo", "online", "tiempojugado" -> "playtime";
            case "brew", "brewing", "pocion", "pociones", "alquimia", "alquimista", "preparar", "prepararpocion" -> "brew";
            case "fill", "bucketfill", "llenar", "llenarcubo", "llenarbalde" -> "fill";
            case "empty", "bucketempty", "vaciar", "vaciarcubo", "vaciarbalde", "verter" -> "empty";
            case "leash", "atar", "correa", "lazar", "amarrar" -> "leash";
            case "advancement", "advancements", "logro", "logros", "avance", "avances", "achievement" -> "advancement";
            case "level", "nivel", "niveles", "subirnivel" -> "level";
            case "shoot", "disparar", "disparo", "tiro", "arco", "ballesta" -> "shoot";
            case "launch", "lanzar", "lanzamiento", "arrojar", "proyectil", "projectile" -> "launch";
            case "sprint", "sprintar", "esprintar", "esprint" -> "sprint";
            case "respawn", "renacer", "revivir", "reaparecer" -> "respawn";
            case "world", "mundo", "dimension", "dimensión", "cambiarmundo", "viajarmundo" -> "world";
            case "book", "libro", "libros", "firmar", "escribirlibro", "firmarlibro" -> "book";
            case "mend", "mending", "repararconxp", "repararxp" -> "mend";
            case "riptide", "tridente", "impulso", "propulsion" -> "riptide";
            case "beacon", "faro", "faros" -> "beacon";
            case "lectern", "atril", "libroatril" -> "lectern";
            case "stonecut", "stonecutter", "cortapiedras", "cortarpiedra", "sierra" -> "stonecut";
            case "break_tool", "brokentool", "romperherramienta", "herramientarota", "breakitem", "desgastar" -> "break_tool";
            case "open", "abrir", "abrircofre", "cofre", "cofres", "container", "contenedor" -> "open";
            case "drink", "beber", "bebida", "tomar", "beberpocion" -> "drink";
            case "fertilize", "fertilizar", "abonar", "abono", "harinahuesos", "bonemeal" -> "fertilize";
            case "glide", "elytra", "planear", "planeo", "volar", "vuelo" -> "glide";
            case "swim", "nadar", "nado", "natacion" -> "swim";
            case "manual" -> "manual";
            default -> value;
        };
    }

    /** ¿Hay alguna misión que se pueda mostrar en la barra del HUD? */
    public boolean hasAnyTrackable() {
        for (MissionDefinition definition : definitions.values()) {
            if (!"manual".equalsIgnoreCase(definition.type)) {
                return true;
            }
        }
        return false;
    }

    /** ¿Hay alguna misión de este tipo? Sirve para no escuchar eventos inútiles. */
    public boolean hasType(String type) {
        if (type == null) {
            return false;
        }
        for (MissionDefinition definition : definitions.values()) {
            if (definition.type.equalsIgnoreCase(type)) {
                return true;
            }
        }
        return false;
    }

    /** Objetivo de una misión (o 1 si no está definida). */
    public int goalOf(String id) {
        MissionDefinition definition = getDefinition(id);
        return definition == null ? 1 : definition.amount;
    }

    /** ¿El jugador ha completado las misiones previas? */
    public boolean canStart(Player player, String missionId) {
        MissionDefinition definition = getDefinition(missionId);
        if (definition == null) {
            return true;
        }
        for (String required : definition.requires) {
            if (!isCompleted(player, required)) {
                return false;
            }
        }
        return true;
    }

    public boolean isLocked(Player player, String missionId) {
        return !isCompleted(player, missionId) && !canStart(player, missionId);
    }

    /** Crafts que exigen esta misión (para el mensaje de desbloqueo). */
    public List<String> craftsRequiring(String missionId) {
        List<String> crafts = new ArrayList<>();
        if (missionId == null || plugin.getCraftManager() == null) {
            return crafts;
        }
        for (CraftRecipe recipe : plugin.getCraftManager().getCrafts().values()) {
            if (missionId.equalsIgnoreCase(recipe.getRequirements().getMission())) {
                crafts.add(recipe.getId());
            }
        }
        return crafts;
    }

    // --- Datos de jugadores ---

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        ConfigurationSection completedSection = yaml.getConfigurationSection("completed");
        if (completedSection != null) {
            for (String rawUuid : completedSection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(rawUuid);
                    completed.put(uuid, new HashSet<>(completedSection.getStringList(rawUuid)));
                } catch (IllegalArgumentException ignored) {
                    // UUID inválido
                }
            }
        }

        hudHidden.clear();
        for (String rawUuid : yaml.getStringList("hud-hidden")) {
            try {
                hudHidden.add(UUID.fromString(rawUuid));
            } catch (IllegalArgumentException ignored) {
                // UUID inválido
            }
        }

        started.clear();
        ConfigurationSection startedSection = yaml.getConfigurationSection("started");
        if (startedSection != null) {
            for (String rawUuid : startedSection.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(rawUuid);
                    started.put(uuid, new HashSet<>(startedSection.getStringList(rawUuid)));
                } catch (IllegalArgumentException ignored) {
                    // UUID inválido
                }
            }
        }

        ConfigurationSection progressSection = yaml.getConfigurationSection("progress");
        if (progressSection != null) {
            for (String rawUuid : progressSection.getKeys(false)) {
                ConfigurationSection playerSection = progressSection.getConfigurationSection(rawUuid);
                if (playerSection == null) {
                    continue;
                }
                try {
                    UUID uuid = UUID.fromString(rawUuid);
                    Map<String, Integer> values = new HashMap<>();
                    for (String missionId : playerSection.getKeys(false)) {
                        values.put(missionId, playerSection.getInt(missionId, 0));
                    }
                    progress.put(uuid, values);
                } catch (IllegalArgumentException ignored) {
                    // UUID inválido
                }
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Set<String>> entry : completed.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                yaml.set("completed." + entry.getKey(), new ArrayList<>(entry.getValue()));
            }
        }
        for (Map.Entry<UUID, Map<String, Integer>> entry : progress.entrySet()) {
            for (Map.Entry<String, Integer> mission : entry.getValue().entrySet()) {
                if (mission.getValue() > 0) {
                    yaml.set("progress." + entry.getKey() + "." + mission.getKey(), mission.getValue());
                }
            }
        }
        if (!started.isEmpty()) {
            for (Map.Entry<UUID, Set<String>> entry : started.entrySet()) {
                if (!entry.getValue().isEmpty()) {
                    yaml.set("started." + entry.getKey(), new ArrayList<>(entry.getValue()));
                }
            }
        }
        if (!hudHidden.isEmpty()) {
            List<String> hidden = new ArrayList<>();
            for (UUID uuid : hudHidden) {
                hidden.add(uuid.toString());
            }
            yaml.set("hud-hidden", hidden);
        }
        dirty = false;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            yaml.save(file);
        } catch (Exception e) {
            plugin.logSevere("No se pudieron guardar las misiones: " + e.getMessage());
        }
    }

    public boolean isCompleted(Player player, String missionId) {
        if (missionId == null || missionId.isBlank()) {
            return true;
        }
        return completed.getOrDefault(player.getUniqueId(), Set.of())
                .contains(missionId.toLowerCase(Locale.ROOT));
    }

    public int getProgress(Player player, String missionId) {
        return progress.getOrDefault(player.getUniqueId(), Map.of())
                .getOrDefault(missionId.toLowerCase(Locale.ROOT), 0);
    }

    /** Progreso con formato {@code actual/objetivo}. */
    public String progressLabel(Player player, String missionId) {
        int goal = goalOf(missionId);
        return Math.min(getProgress(player, missionId), goal) + "/" + goal;
    }

    /** Barra visual de progreso en MiniMessage. */
    public String progressBar(Player player, String missionId) {
        int goal = goalOf(missionId);
        int current = Math.min(getProgress(player, missionId), goal);
        int filled = goal <= 0 ? 0 : (int) Math.round(10.0 * current / goal);
        filled = Math.max(0, Math.min(10, filled));
        return "<green>" + "▇".repeat(filled) + "</green>"
                + "<dark_gray>" + "▁".repeat(10 - filled) + "</dark_gray>"
                + " <white>" + current + "/" + goal + "</white>";
    }

    /**
     * Registra progreso automático para todas las misiones que coincidan con
     * el tipo y el objetivo.
     *
     * @param type   mine, place, kill, craft, smelt, fish, enchant, breed,
     *               tame, trade, eat, travel, playtime o manual
     * @param target material, entidad, ítem o id del craft
     */
    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("missions.enabled", true);
    }

    public void track(Player player, String type, String target, int amount) {
        if (player == null || amount <= 0 || !isEnabled() || !hasType(type)) {
            return;
        }
        for (MissionDefinition definition : definitions.values()) {
            if (!definition.type.equalsIgnoreCase(type)) {
                continue;
            }
            if (!definition.target.isBlank()
                    && !definition.target.equalsIgnoreCase(target)) {
                continue;
            }
            if (isCompleted(player, definition.id) || !canStart(player, definition.id)) {
                continue;
            }
            if (!isStarted(player, definition.id)) {
                continue;
            }
            addProgress(player, definition.id, amount, definition.amount);
        }
    }

    /** Suma progreso y completa la misión si llega al objetivo. */
    public void addProgress(Player player, String missionId, int amount, int goal) {
        if (missionId == null || missionId.isBlank() || amount <= 0) {
            return;
        }
        String id = missionId.toLowerCase(Locale.ROOT);
        if (isCompleted(player, id)) {
            return;
        }
        Map<String, Integer> values = progress.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>());
        int current = values.getOrDefault(id, 0) + amount;
        values.put(id, current);
        if (current >= goal) {
            complete(player, id);
            save();
        } else {
            dirty = true;
            if (plugin.getMissionHud() != null) {
                plugin.getMissionHud().onProgress(player, id);
            }
        }
    }

    private void complete(Player player, String missionId) {
        if (isCompleted(player, missionId)) {
            return;
        }
        completed.computeIfAbsent(player.getUniqueId(), key -> new HashSet<>()).add(missionId);
        MissionDefinition definition = getDefinition(missionId);
        List<String> unlocked = craftsRequiring(missionId);

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            String label = definition == null ? missionId : definition.name;
            player.sendMessage(plugin.prefix().append(Text.deserialize(
                    "<green>¡Misión completada!</green> <white>" + label + "</white>")));
            player.showTitle(net.kyori.adventure.title.Title.title(
                    Text.deserialize("<green><bold>¡MISIÓN COMPLETADA!</bold></green>"),
                    Text.deserialize("<white>" + label + "</white>")));
            player.playSound(player.getLocation(), "ui.toast.challenge_complete", 1f, 1.2f);
            if (plugin.getMissionHud() != null) {
                plugin.getMissionHud().announceComplete(player, label);
            }

            if (!unlocked.isEmpty()) {
                player.sendMessage(Text.deserialize(
                        "  <green>Desbloqueado:</green> <white>" + String.join(", ", unlocked) + "</white>"));
            }

            if (definition != null) {
                applyRewards(player, definition);
                if (definition.announce
                        || plugin.getConfig().getBoolean("missions.announce", false)) {
                    Bukkit.broadcast(plugin.prefix().append(Text.deserialize(
                            "<gold>" + player.getName() + "</gold> <gray>completó la misión</gray> "
                                    + "<white>" + label + "</white>")));
                }
            }
        });
    }

    private void applyRewards(Player player, MissionDefinition definition) {
        if (definition.rewardMoney > 0 && EconomyHook.isAvailable()) {
            EconomyHook.deposit(player, definition.rewardMoney);
            player.sendMessage(Text.deserialize(
                    "  <green>+</green><gold>" + EconomyHook.format(definition.rewardMoney) + "</gold>"
                            + " <gray>de recompensa.</gray>"));
        }
        if (definition.rewardXp > 0) {
            player.giveExpLevels(definition.rewardXp);
            player.sendMessage(Text.deserialize(
                    "  <green>+</green><white>" + definition.rewardXp + "</white>"
                            + " <gray>niveles de recompensa.</gray>"));
        }
        // Recompensa aleatoria: si hay random-rewards, se elige una al azar
        String randomReward = definition.getRandomReward();
        if (randomReward != null) {
            ItemStack item = parseRewardItem(randomReward);
            if (item != null) {
                var leftover = player.getInventory().addItem(item);
                leftover.values().forEach(stack ->
                        player.getWorld().dropItemNaturally(player.getLocation(), stack));
                player.sendMessage(Text.deserialize(
                        "  <green>+</green><white>" + item.getType().name() + " x" + item.getAmount()
                                + "</white> <gray>(recompensa aleatoria)</gray>"));
            }
        } else {
            for (String raw : definition.rewardItems) {
                ItemStack item = parseRewardItem(raw);
                if (item == null) {
                    continue;
                }
                var leftover = player.getInventory().addItem(item);
                leftover.values().forEach(stack ->
                        player.getWorld().dropItemNaturally(player.getLocation(), stack));
                player.sendMessage(Text.deserialize(
                        "  <green>+</green><white>" + item.getType().name() + " x" + item.getAmount() + "</white>"));
            }
        }
        for (String command : definition.rewardCommands) {
            String parsed = command.replace("%player%", player.getName());
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
        }
    }

    private ItemStack parseRewardItem(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        int colon = value.lastIndexOf(':');
        String material = value;
        int amount = 1;
        if (colon > 0) {
            material = value.substring(0, colon).trim();
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(value.substring(colon + 1).trim())));
            } catch (NumberFormatException ignored) {
                amount = 1;
            }
        }
        return CraftRecipe.buildItem(material, amount);
    }

    /** Da la misión directamente (administración o recompensa). */
    public void grant(Player player, String missionId) {
        String id = missionId.toLowerCase(Locale.ROOT);
        if (isCompleted(player, id)) {
            return;
        }
        progress.computeIfAbsent(player.getUniqueId(), key -> new HashMap<>())
                .put(id, goalOf(id));
        complete(player, id);
        save();
    }

    public void revoke(Player player, String missionId) {
        String id = missionId.toLowerCase(Locale.ROOT);
        Set<String> set = completed.get(player.getUniqueId());
        if (set != null) {
            set.remove(id);
        }
        Map<String, Integer> values = progress.get(player.getUniqueId());
        if (values != null) {
            values.remove(id);
        }
        started.get(player.getUniqueId()).remove(id);
        save();
    }

    /** Crea una misión nueva definéndola desde comandos (tipo, target, amount, categoría). */
    public void createMission(String missionId, String name, String type, String target, int amount,
                              String category, String icon) {
        String id = missionId.toLowerCase(Locale.ROOT);
        if (definitions.containsKey(id)) {
            return; // Ya existe
        }
        String normalized = canonicalType(type);
        MissionDefinition definition = new MissionDefinition(id);
        definition.name = name;
        definition.description = "Misión creada con /vc mision create";
        definition.category = category == null || category.isBlank() ? "General" : category;
        definition.icon = icon == null || icon.isBlank() ? "BOOK" : icon;
        definition.type = normalized;
        definition.target = target == null || target.isBlank() ? "" : target;
        definition.amount = Math.max(1, amount);
        definition.hidden = false;
        definition.announce = false;
        definition.rewardMoney = 0;
        definition.rewardXp = 0;
        definitions.put(id, definition);
        dirty = true;
        save();
    }

    /** Inicia una misión para que su progreso empiece a contar. */
    public void startMission(Player player, String missionId) {
        if (player == null || missionId == null) {
            return;
        }
        String id = missionId.toLowerCase(Locale.ROOT);
        if (!definitions.containsKey(id)) {
            return;
        }
        if (isCompleted(player, id)) {
            return;
        }
        started.computeIfAbsent(player.getUniqueId(), key -> new HashSet<>()).add(id);
        dirty = true;
        save();
        if (plugin.getMissionHud() != null) {
            plugin.getMissionHud().update(player, true);
        }
    }

    /** Detiene una misión (pausa su progreso) sin borrar lo avanzado. */
    public void stopMission(Player player, String missionId) {
        if (player == null || missionId == null) {
            return;
        }
        String id = missionId.toLowerCase(Locale.ROOT);
        Set<String> set = started.get(player.getUniqueId());
        if (set != null) {
            set.remove(id);
        }
        dirty = true;
        save();
    }

    /** ¿Ha iniciado el jugador esta misión? */
    public boolean isStarted(Player player, String missionId) {
        if (player == null || missionId == null) {
            return false;
        }
        return started.getOrDefault(player.getUniqueId(), Set.of())
                .contains(missionId.toLowerCase(Locale.ROOT));
    }

    /** IDs de misiones iniciadas por el jugador. */
    public Set<String> startedMissions(UUID uuid) {
        return Collections.unmodifiableSet(started.getOrDefault(uuid, Set.of()));
    }

    /** Número de misiones iniciadas por el jugador. */
    public int startedCount(Player player) {
        if (player == null) {
            return 0;
        }
        return started.getOrDefault(player.getUniqueId(), Set.of()).size();
    }

    /** ¿El jugador ha ocultado la barra de misiones? */
    public boolean isHudHidden(Player player) {
        return player != null && hudHidden.contains(player.getUniqueId());
    }

    /** Oculta o muestra la barra de misiones a un jugador. */
    public void setHudHidden(Player player, boolean hidden) {
        if (player == null) {
            return;
        }
        boolean changed = hidden
                ? hudHidden.add(player.getUniqueId())
                : hudHidden.remove(player.getUniqueId());
        if (changed) {
            dirty = true;
            save();
        }
    }

    /** Cuántas misiones definidas ha completado el jugador. */
    public int completedCount(Player player) {
        if (player == null) {
            return 0;
        }
        int count = 0;
        for (String id : definitions.keySet()) {
            if (isCompleted(player, id)) {
                count++;
            }
        }
        return count;
    }

    /** Cuántas misiones no manuales hay definidas (las que dan progreso automático). */
    public int trackableCount() {
        int count = 0;
        for (MissionDefinition definition : definitions.values()) {
            if (!"manual".equalsIgnoreCase(definition.type)) {
                count++;
            }
        }
        return count;
    }

    public Set<String> completedMissions(UUID uuid) {
        return Collections.unmodifiableSet(completed.getOrDefault(uuid, Set.of()));
    }

    public Map<UUID, Map<String, Integer>> allProgress() {
        return Collections.unmodifiableMap(progress);
    }

    public boolean isDirty() {
        return dirty;
    }

    /** Recarga las definiciones desde {@code missions.yml}. */
    public void reloadDefinitions() {
        loadDefinitions();
    }

    /** Definición de una misión cargada de {@code missions.yml}. */
    public static class MissionDefinition {
        private final String id;
        private String name;
        private String description;
        private String category;
        private String icon;
        private String type;
        private String target;
        private int amount;
        private boolean hidden;
        private boolean announce;
        private double rewardMoney;
        private int rewardXp;
        private List<String> rewardItems = new ArrayList<>();
        private List<String> rewardCommands = new ArrayList<>();
        /** Recompensas aleatorias: al completar, se elige una al azar de la lista. */
        private final List<String> randomRewards = new ArrayList<>();
        private final List<String> requires = new ArrayList<>();

        MissionDefinition(String id) {
            this.id = id;
        }

        public String getId() {
            return id;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public String getCategory() {
            return category;
        }

        public String getIcon() {
            return icon;
        }

        public String getType() {
            return type;
        }

        public String getTarget() {
            return target;
        }

        public int getAmount() {
            return amount;
        }

        public boolean isHidden() {
            return hidden;
        }

        public boolean isAnnounce() {
            return announce;
        }

        public double getRewardMoney() {
            return rewardMoney;
        }

        public int getRewardXp() {
            return rewardXp;
        }

        public List<String> getRewardItems() {
            return Collections.unmodifiableList(rewardItems);
        }

        public List<String> getRewardCommands() {
            return Collections.unmodifiableList(rewardCommands);
        }

        /** Recompensas aleatorias: al completar la misión, se elige una al azar. */
        public List<String> getRandomRewards() {
            return Collections.unmodifiableList(randomRewards);
        }

        /** Devuelve una recompensa aleatoria de la lista, o null si está vacía. */
        public String getRandomReward() {
            if (randomRewards.isEmpty()) {
                return null;
            }
            return randomRewards.get(new Random().nextInt(randomRewards.size()));
        }

        public List<String> getRequires() {
            return Collections.unmodifiableList(requires);
        }

        /** Texto corto: {@code minar STONE x64}. */
        public String goalLabel() {
            if ("manual".equalsIgnoreCase(type)) {
                return "manual";
            }
            String action = switch (type.toLowerCase(Locale.ROOT)) {
                case "mine" -> "minar/romper";
                case "place" -> "colocar";
                case "plant" -> "plantar";
                case "harvest" -> "cosechar";
                case "till" -> "arar";
                case "kill" -> "matar";
                case "attack" -> "golpear";
                case "hurt" -> "recibir daño";
                case "die" -> "morir";
                case "pvp" -> "matar jugadores";
                case "craft" -> "craftear";
                case "smelt" -> "fundir";
                case "smith" -> "forjar";
                case "anvil" -> "usar yunque";
                case "fish" -> "pescar";
                case "enchant" -> "encantar";
                case "breed" -> "criar";
                case "tame" -> "domar";
                case "shear" -> "esquilar";
                case "milk" -> "ordeñar";
                case "trade" -> "comerciar";
                case "buy" -> "comprar";
                case "sell" -> "vender";
                case "eat" -> "comer";
                case "drop" -> "soltar";
                case "pickup" -> "recoger";
                case "sleep" -> "dormir";
                case "jump" -> "saltar";
                case "mount" -> "montar";
                case "sneak" -> "agacharse";
                case "chat" -> "hablar";
                case "join" -> "conectarse";
                case "travel" -> "moverse";
                case "playtime" -> "jugar";
                case "brew" -> "preparar pociones";
                case "fill" -> "llenar cubos";
                case "empty" -> "vaciar cubos";
                case "leash" -> "atar con correa";
                case "advancement" -> "conseguir logros";
                case "level" -> "subir de nivel";
                case "shoot" -> "disparar";
                case "launch" -> "lanzar proyectiles";
                case "sprint" -> "esprintar";
                case "respawn" -> "renacer";
                case "world" -> "cambiar de mundo";
                case "book" -> "firmar libros";
                case "mend" -> "reparar con XP";
                case "riptide" -> "usar tridente";
                case "beacon" -> "usar faro";
                case "lectern" -> "usar atril";
                case "stonecut" -> "usar cortapiedras";
                case "break_tool" -> "romper herramientas";
                case "open" -> "abrir contenedores";
                case "drink" -> "beber";
                case "fertilize" -> "abonar";
                case "glide" -> "planear con elytra";
                case "swim" -> "nadar";
                default -> type;
            };
            String targetLabel = target == null || target.isBlank()
                    ? ""
                    : " " + target.toLowerCase(Locale.ROOT).replace('_', ' ');
            return action + targetLabel + " x" + amount;
        }
    }
}
