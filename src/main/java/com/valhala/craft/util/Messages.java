package com.valhala.craft.util;

import com.valhala.craft.ValhalaCraftPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sistema de mensajes multilingüe para ValhalaCraft.
 *
 * <p>Carga los mensajes desde {@code plugins/ValhalaCraft/messages/messages_<lang>.yml}
 * donde {@code <lang>} es el valor de {@code lang} en {@code config.yml}
 * (por defecto {@code es}). Si el archivo no existe, se copia el recurso
 * embalado en el jar y se usa el idioma por defecto.</p>
 *
 * <p>Uso:</p>
 * <ul>
 *   <li>{@code Messages.get("prefix")} → devuelve el prefijo traducido</li>
 *   <li>{@code Messages.get("created", "MiCraft")} → sustituye {@code {0}}</li>
 * </ul>
 */
public final class Messages {

    private static ValhalaCraftPlugin plugin;
    private static YamlConfiguration messages;
    private static String currentLang = "es";
    private static final Map<String, String> cache = new ConcurrentHashMap<>();

    private Messages() {
    }

    /** Inicializa el sistema de mensajes. Se llama desde {@link ValhalaCraftPlugin#onEnable()}. */
    public static void init(ValhalaCraftPlugin pl) {
        plugin = pl;
        currentLang = plugin.getConfig().getString("lang", "es").toLowerCase(Locale.ROOT);
        if (!currentLang.equals("en") && !currentLang.equals("es")) {
            currentLang = "es";
            plugin.getConfig().set("lang", "es");
            plugin.saveConfig();
        }
        loadMessages(currentLang);
    }

    /** Devuelve el idioma activo. */
    public static String getLang() {
        return currentLang;
    }

    /** Cambia el idioma y recarga los mensajes. */
    public static void setLang(String lang) {
        currentLang = lang.toLowerCase(Locale.ROOT);
        if (!currentLang.equals("en") && !currentLang.equals("es")) {
            currentLang = "es";
        }
        plugin.getConfig().set("lang", currentLang);
        plugin.saveConfig();
        cache.clear();
        loadMessages(currentLang);
    }

    private static void loadMessages(String lang) {
        File dataFolder = plugin.getDataFolder();
        File langDir = new File(dataFolder, "messages");
        if (!langDir.exists()) {
            langDir.mkdirs();
        }

        File target = new File(langDir, "messages_" + lang + ".yml");

        // Si no existe el archivo de este idioma, copiar el recurso embalado
        if (!target.exists()) {
            String resource = "messages/messages_" + lang + ".yml";
            try (InputStream in = plugin.getResource(resource)) {
                if (in != null) {
                    Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (Exception ignored) {
                // No hay recurso embalado: se usará el archivo en inglés como fallback
                copyResourceFallback(langDir, lang);
            }
        }

        messages = YamlConfiguration.loadConfiguration(target);
        cache.clear();
    }

    private static void copyResourceFallback(File langDir, String lang) {
        // Si falta el recurso, crear un archivo mínimo para evitar fallos
        File fallback = new File(langDir, "messages_" + lang + ".yml");
        try {
            java.nio.file.Files.writeString(fallback.toPath(),
                    "# ValhalaCraft messages (" + lang + ")\nprefix: '<green>ValhalaCraft</green> <dark_gray>»</dark_gray> '\n");
        } catch (Exception ignored) {
        }
        messages = YamlConfiguration.loadConfiguration(fallback);
    }

    /**
     * Obtiene un mensaje traducido por su clave.
     *
     * @param key  clave del mensaje en el archivo YAML
     * @param args valores para sustituir {@code {0}}, {@code {1}}, etc.
     * @return el mensaje con formato MiniMessage listo para usar
     */
    public static String get(String key, Object... args) {
        if (messages == null) {
            return key;
        }
        String cachedKey = key + ":" + String.join("|", java.util.Arrays.deepToString(args));
        String cached = cache.get(cachedKey);
        if (cached != null) {
            return cached;
        }

        String value = messages.getString(key);
        if (value == null) {
            value = key; // fallback: devolver la clave si no existe
        }

        // Sustituir placeholders {0}, {1}, ...
        for (int i = 0; i < args.length; i++) {
            value = value.replace("{" + i + "}", String.valueOf(args[i]));
        }

        cache.put(cachedKey, value);
        return value;
    }

    /** Obtiene un mensaje sin sustitución de placeholders. */
    public static String get(String key) {
        return get(key, new Object[0]);
    }

    /** Recarga los mensajes desde el archivo (útil tras editar el YAML). */
    public static void reload() {
        cache.clear();
        loadMessages(currentLang);
    }
}
