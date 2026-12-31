package com.valhala.craft;

import com.valhala.craft.compat.VersionCompat;
import com.valhala.craft.command.CraftCommand;
import com.valhala.craft.integration.CurrencyManager;
import com.valhala.craft.integration.EconomyHook;
import com.valhala.craft.integration.ValhalaCraftExpansion;
import com.valhala.craft.integration.login.ValhalaLoginIntegration;
import com.valhala.craft.integration.hub.ValhalaHubIntegration;
import com.valhala.craft.integration.network.ValhalaNetworkIntegration;
import com.valhala.craft.integration.pack.ValhalaPackIntegration;
import com.valhala.craft.listener.CraftListener;
import com.valhala.craft.listener.CraftUseListener;
import com.valhala.craft.listener.MissionListener;
import com.valhala.craft.integration.CustomEnchantments;
import com.valhala.craft.listener.CustomEnchantListener;
import com.valhala.craft.manager.CooldownManager;
import com.valhala.craft.manager.CraftStats;
import com.valhala.craft.manager.MissionHud;
import com.valhala.craft.manager.MissionManager;
import com.valhala.craft.manager.CraftManager;
import com.valhala.craft.manager.StatsLeaderboard;
import com.valhala.craft.model.CraftRecipe;
import com.valhala.craft.util.GuiTheme;
import com.valhala.craft.util.Messages;
import com.valhala.craft.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Clase principal del plugin ValhalaCraft.
 *
 * <p>Sistema de crafteos personalizados para Paper 26.3.
 * Los crafts se crean desde una GUI en el juego o editando archivos {@code .yml}
 * dentro de la carpeta {@code crafts/}. Cada servidor tiene sus propios crafts
 * (no se comparten entre servidores de la red).</p>
 */
public final class ValhalaCraftPlugin extends JavaPlugin {

    /** Nombre del plugin con gradiente (estilo ValhalaHub). */
    public static final String PLUGIN_PREFIX =
            "<gradient:#202FFA:#2049FA>ValhalaCraft</gradient>";

    /** Variante en negrita, solo para textos importantes (banner de inicio). */
    public static final String PLUGIN_PREFIX_BOLD =
            "<gradient:#202FFA:#2049FA><bold>ValhalaCraft</bold></gradient>";

    private static ValhalaCraftPlugin instance;
    private final MiniMessage mini = MiniMessage.miniMessage();

    private CraftManager craftManager;
    private CraftStats stats;
    private CraftListener craftListener;
    private CooldownManager cooldowns;
    private MissionManager missions;
    private MissionHud missionHud;
    private BukkitTask playtimeTask;
    private BukkitTask hudTask;
    private BukkitTask autosaveTask;
    private BukkitTask asyncSaveTask;
    private ValhalaCraftExpansion placeholderExpansion;
    private GuiTheme guiTheme;
    private CurrencyManager currencyManager;
    private StatsLeaderboard statsLeaderboard;

    /** Integraciones con otros plugins Valhala. */
    private ValhalaLoginIntegration loginIntegration;
    private ValhalaHubIntegration hubIntegration;
    private ValhalaNetworkIntegration networkIntegration;
    private ValhalaPackIntegration packIntegration;

    /** Caché de recetas para rendimiento: clave = NamespacedKey, valor = CraftRecipe. */
    private final Map<String, CraftRecipe> recipeCache = new HashMap<>();

    /** Jugadores que no han hecho login (si ValhalaLogin está activo). */
    private final Map<UUID, Boolean> loggedInPlayers = new HashMap<>();

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        Messages.init(this);
        saveResource("crafts/ejemplo.yml", false);
        saveResource("messages/messages_es.yml", false);
        saveResource("messages/messages_en.yml", false);
        saveResource("gui.yml", false);
        guiTheme = GuiTheme.load(this);
        currencyManager = CurrencyManager.load(this);
        statsLeaderboard = new StatsLeaderboard(this);

        // --- Integraciones con otros plugins Valhala ---
        loginIntegration = new ValhalaLoginIntegration(this);
        hubIntegration = new ValhalaHubIntegration(this);
        networkIntegration = new ValhalaNetworkIntegration(this);
        packIntegration = new ValhalaPackIntegration(this);

        loginIntegration.enable();
        hubIntegration.enable();
        networkIntegration.enable();
        packIntegration.enable();

        craftManager = new CraftManager(this);
        stats = new CraftStats(this);
        craftManager.loadCrafts();
        cooldowns = new CooldownManager(this);
        missions = new MissionManager(this);
        missionHud = new MissionHud(this);

        CustomEnchantments.load(this);

        craftListener = new CraftListener(this);
        getServer().getPluginManager().registerEvents(craftListener, this);
        getServer().getPluginManager().registerEvents(new CraftUseListener(this), this);
        getServer().getPluginManager().registerEvents(new CustomEnchantListener(this), this);
        getServer().getPluginManager().registerEvents(new MissionListener(this), this);

        // Listeners específicos de versión (lectern, crafter) vía reflexión
        VersionCompat.register(this);

        CraftCommand command = new CraftCommand(this);
        var craftCmd = getCommand("valhallacraft");
        if (craftCmd != null) {
            craftCmd.setExecutor(command);
            craftCmd.setTabCompleter(command);
        }

        startMissionTasks();
        startAsyncSaveTask();
        registerPlaceholders();
        printStartupBanner();
    }

    /** Tarea de guardado asíncrono para no bloquear el hilo principal del servidor. */
    private void startAsyncSaveTask() {
        asyncSaveTask = getServer().getScheduler().runTaskTimerAsynchronously(this, () -> {
            if (stats != null && stats.isDirty()) {
                stats.save();
            }
            if (missions != null && missions.isDirty()) {
                missions.save();
            }
            if (cooldowns != null) {
                cooldowns.save();
            }
        }, 600L, 600L); // cada 30 segundos
    }

    /** Tareas de misiones: minutos jugados y refresco de la barra del HUD. */
    private void startMissionTasks() {
        if (!getConfig().getBoolean("missions.enabled", true)) {
            return;
        }
        long seconds = Math.max(15, getConfig().getLong("missions.playtime-seconds", 60));
        playtimeTask = getServer().getScheduler().runTaskTimer(this, () -> {
            if (missions == null || !missions.hasType("playtime")) {
                return;
            }
            for (var player : getServer().getOnlinePlayers()) {
                if (isPlayerLoggedIn(player)) {
                    missions.track(player, "playtime", "", 1);
                }
            }
        }, seconds * 20L, seconds * 20L);

        if (getConfig().getBoolean("missions.hud.enabled", true)) {
            long ticks = Math.max(5, Math.min(200,
                    getConfig().getLong("missions.hud.update-ticks", 20)));
            hudTask = getServer().getScheduler().runTaskTimer(this, () -> {
                if (missions == null || missionHud == null) {
                    return;
                }
                for (var player : getServer().getOnlinePlayers()) {
                    if (isPlayerLoggedIn(player)) {
                        missionHud.update(player, true);
                    }
                }
            }, 20L, ticks);
        }

        long autosave = Math.max(30, Math.min(3600,
                getConfig().getLong("missions.autosave-seconds", 120)));
        autosaveTask = getServer().getScheduler().runTaskTimer(this, () -> {
            if (missions != null && missions.isDirty()) {
                missions.save();
            }
        }, autosave * 20L, autosave * 20L);
    }

    @Override
    public void onDisable() {
        if (playtimeTask != null) {
            playtimeTask.cancel();
            playtimeTask = null;
        }
        if (hudTask != null) {
            hudTask.cancel();
            hudTask = null;
        }
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        if (asyncSaveTask != null) {
            asyncSaveTask.cancel();
            asyncSaveTask = null;
        }
        if (cooldowns != null) {
            cooldowns.save();
        }
        if (missions != null) {
            missions.save();
        }
        if (stats != null && stats.isDirty()) {
            stats.save();
        }
        if (craftManager != null) {
            craftManager.unregisterAll();
        }
        if (placeholderExpansion != null) {
            try {
                if (placeholderExpansion.isRegistered()) {
                    placeholderExpansion.unregister();
                }
            } catch (Throwable ignored) {
                // PlaceholderAPI no disponible
            }
            placeholderExpansion = null;
        }
        // Deshabilitar integraciones
        if (loginIntegration != null) loginIntegration.disable();
        if (hubIntegration != null) hubIntegration.disable();
        if (networkIntegration != null) networkIntegration.disable();
        if (packIntegration != null) packIntegration.disable();
        getComponentLogger().info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>deshabilitado.</gray>")));
    }

    /** Verifica si un jugador ha hecho login (requerido si ValhalaLogin está activo). */
    public boolean isPlayerLoggedIn(org.bukkit.entity.Player player) {
        if (loginIntegration != null && loginIntegration.isLoginRequired()) {
            return loggedInPlayers.getOrDefault(player.getUniqueId(), false);
        }
        return true;
    }

    /** Establece el estado de login de un jugador. */
    public void setPlayerLoggedIn(org.bukkit.entity.Player player, boolean loggedIn) {
        loggedInPlayers.put(player.getUniqueId(), loggedIn);
    }

    /** Elimina el estado de login de un jugador (desconexión). */
    public void removePlayerLogin(org.bukkit.entity.Player player) {
        loggedInPlayers.remove(player.getUniqueId());
    }

    /** Añade una receta al caché para acceso rápido. */
    public void cacheRecipe(String id, CraftRecipe recipe) {
        recipeCache.put(id, recipe);
    }

    /** Obtiene una receta del caché. */
    public CraftRecipe getCachedRecipe(String id) {
        return recipeCache.get(id);
    }

    /** Elimina una receta del caché. */
    public void removeCachedRecipe(String id) {
        recipeCache.remove(id);
    }

    /** Limpia todo el caché de recetas. */
    public void clearRecipeCache() {
        recipeCache.clear();
    }

    /** Banner de inicio con el mismo estilo que ValhalaHub y ValhalaLogin. */
    private void printStartupBanner() {
        ComponentLogger console = getComponentLogger();
        int count = craftManager != null ? craftManager.getCraftCount() : 0;
        int registered = craftManager != null ? craftManager.getRegisteredCount() : 0;
        console.info(Component.empty());
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>Crafts personalizados para Paper</gray>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>v</gray><white>"
                        + getPluginMeta().getVersion()
                        + "</white> <dark_gray>|</dark_gray> <gray>by</gray> <white>zPaulinho</white>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <green>Habilitado.</green> "
                        + "<gray>Crafts:</gray> <white>" + count + "</white> "
                        + "<dark_gray>|</dark_gray> <gray>Registrados:</gray> <white>" + registered + "</white>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>Economía:</gray> <white>"
                        + (EconomyHook.isAvailable() ? "Vault" : "no disponible")
                        + "</white> <dark_gray>|</dark_gray> <gray>CraftEngine:</gray> <white>"
                        + (com.valhala.craft.integration.CustomItems.isAvailable() ? "sí" : "no")
                        + "</white>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>Requisitos:</gray> <white>dinero, nivel, permiso, misión e ítems</white>"
                        + " <dark_gray>|</dark_gray> <gray>Misiones:</gray> <white>"
                        + (missions == null ? 0 : missions.getDefinitions().size()) + "</white>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>Comandos:</gray> "
                        + "<white>/vc gui <nombre></white> <dark_gray>·</dark_gray> "
                        + "<white>/vc ver</white> <dark_gray>·</dark_gray> "
                        + "<white>/vc menu</white> <dark_gray>·</dark_gray> "
                        + "<white>/vc recargar</white>")));
        console.info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>Integraciones:</gray> "
                        + "<white>Login:</gray><"
                        + (loginIntegration != null && loginIntegration.isEnabled()
                                ? "green>sí</green>" : "red>no</red>") + "> "
                        + "<gray>Hub:</gray><"
                        + (hubIntegration != null && hubIntegration.isEnabled()
                                ? "green>sí</green>" : "red>no</red>") + "> "
                        + "<gray>Network:</gray><"
                        + (networkIntegration != null && networkIntegration.isEnabled()
                                ? "green>sí</green>" : "red>no</red>") + "> "
                        + "<gray>Pack:</gray><"
                        + (packIntegration != null && packIntegration.isEnabled()
                                ? "green>sí</green>" : "red>no</red>") + ">")));
        console.info(Component.empty());
    }

    /** Registra la expansión de PlaceholderAPI si está instalado. */
    private void registerPlaceholders() {
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        try {
            placeholderExpansion = new ValhalaCraftExpansion(this);
            if (placeholderExpansion.register()) {
                getComponentLogger().info(brand().append(Text.deserialize(
                        " <dark_gray>»</dark_gray> <green>Placeholders registrados:</green> "
                                + "<white>%valhalacraft_...%</white>")));
            }
        } catch (Throwable t) {
            getComponentLogger().warn(brand().append(Text.deserialize(
                    " <dark_gray>»</dark_gray> <red>No se pudieron registrar los placeholders: "
                            + t.getMessage() + "</red>")));
        }
    }

    public static ValhalaCraftPlugin getInstance() {
        return instance;
    }

    public CraftManager getCraftManager() {
        return craftManager;
    }

    public CraftListener getCraftListener() {
        return craftListener;
    }

    public CooldownManager getCooldowns() {
        return cooldowns;
    }

    public MissionManager getMissions() {
        return missions;
    }

    public CraftStats getStats() {
        return stats;
    }

    public MissionHud getMissionHud() {
        return missionHud;
    }

    public MiniMessage miniMessage() {
        return mini;
    }

    /** Tema de colores de la GUI cargado desde gui.yml. */
    public GuiTheme guiTheme() {
        return guiTheme;
    }

    /** Gestor de múltiples monedas cargado desde config.yml. */
    public CurrencyManager getCurrencyManager() {
        return currencyManager;
    }

    /** Tablas de clasificación globales de crafteo. */
    public StatsLeaderboard getStatsLeaderboard() {
        return statsLeaderboard;
    }

    /** Integración con ValhalaLogin. */
    public ValhalaLoginIntegration getLoginIntegration() {
        return loginIntegration;
    }

    /** Integración con ValhalaHub. */
    public ValhalaHubIntegration getHubIntegration() {
        return hubIntegration;
    }

    /** Integración con ValhalaNetwork. */
    public ValhalaNetworkIntegration getNetworkIntegration() {
        return networkIntegration;
    }

    /** Integración con ValhalaPack. */
    public ValhalaPackIntegration getPackIntegration() {
        return packIntegration;
    }

    /** Componente con el nombre del plugin en el color del plugin. */
    public Component brand() {
        return Text.deserialize(PLUGIN_PREFIX);
    }

    /** Igual que {@link #brand()}; se mantiene por compatibilidad. */
    public Component brandBold() {
        return Text.deserialize(PLUGIN_PREFIX_BOLD);
    }

    /** Componente del prefijo configurado. */
    public Component prefix() {
        String raw = getConfig().getString("prefix",
                "<gradient:#202FFA:#2049FA>ValhalaCraft</gradient> <dark_gray>»</dark_gray> ");
        return Text.deserialize(raw);
    }

    public ComponentLogger console() {
        return getComponentLogger();
    }

    public void logInfo(String message) {
        getComponentLogger().info(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <gray>" + message + "</gray>")));
    }

    public void logSevere(String message) {
        getComponentLogger().error(brand().append(Text.deserialize(
                " <dark_gray>»</dark_gray> <red>" + message + "</red>")));
    }
}
