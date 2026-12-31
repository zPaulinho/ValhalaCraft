package com.valhala.craft.integration;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Puente con plugins de ítems personalizados: CraftEngine, ItemsAdder,
 * Oraxen y Nexo.
 *
 * <p>Se usa reflexión para que ValhalaCraft funcione igual si ninguno de esos
 * plugins está instalado. En los YAML se escribe el proveedor como prefijo:</p>
 * <ul>
 *   <li>{@code craftengine:ruby} (alias {@code ce:ruby})</li>
 *   <li>{@code itemsadder:miPack:espada} (alias {@code ia:miPack:espada})</li>
 *   <li>{@code oraxen:ruby_sword} (alias {@code orax:ruby_sword})</li>
 *   <li>{@code nexo:ruby} (alias {@code nexus:ruby} o {@code nx:ruby})</li>
 * </ul>
 * <p>Si se escribe solo el ID, se prueba en todos los proveedores
 * disponibles en el orden anterior.</p>
 */
public final class CustomItems {

    @FunctionalInterface
    private interface Resolver {
        ItemStack resolve(String id) throws Exception;
    }

    @FunctionalInterface
    private interface IdReader {
        String idOf(ItemStack item) throws Exception;
    }

    @FunctionalInterface
    private interface IdLister {
        List<String> ids() throws Exception;
    }

    private static final class Provider {
        final String prefix;
        final String pluginName;
        Resolver resolver;
        IdReader idReader;
        IdLister idLister;

        Provider(String prefix, String pluginName) {
            this.prefix = prefix;
            this.pluginName = pluginName;
        }

        boolean available() {
            return resolver != null;
        }

        ItemStack resolve(String id) {
            if (resolver == null || id == null || id.isBlank()) {
                return null;
            }
            try {
                ItemStack stack = resolver.resolve(id.trim());
                return stack == null ? null : stack.clone();
            } catch (Throwable ignored) {
                return null;
            }
        }

        String idOf(ItemStack item) {
            if (idReader == null || item == null) {
                return null;
            }
            try {
                String id = idReader.idOf(item);
                return id == null || id.isBlank() ? null : id;
            } catch (Throwable ignored) {
                return null;
            }
        }

        List<String> ids() {
            if (idLister == null) {
                return List.of();
            }
            try {
                List<String> list = idLister.ids();
                return list == null ? List.of() : list;
            } catch (Throwable ignored) {
                return List.of();
            }
        }
    }

    private static final List<Provider> PROVIDERS = new ArrayList<>();
    private static boolean initialized;

    private CustomItems() {
    }

    private static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        initCraftEngine();
        initItemsAdder();
        initOraxen();
        initNexo();
    }

    private static Provider addProvider(String prefix, String pluginName) {
        Provider provider = new Provider(prefix, pluginName);
        PROVIDERS.add(provider);
        return provider;
    }

    private static boolean installed(String pluginName) {
        try {
            return Bukkit.getPluginManager().getPlugin(pluginName) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // --- CraftEngine ---

    private static void initCraftEngine() {
        Provider p = addProvider("craftengine", "CraftEngine");
        if (!installed("CraftEngine")) {
            return;
        }
        try {
            Class<?> api = Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineItems");
            Class<?> keyClass = null;
            try {
                keyClass = Class.forName("net.momirealms.craftengine.core.util.Key");
            } catch (Throwable ignored) {
                // versiones nuevas pueden no exponer Key
            }
            Method byIdString = findMethod(api, "byId", String.class);
            Method byIdKey = keyClass == null ? null : findMethod(api, "byId", keyClass);
            Method keyOf = keyClass == null ? null : findMethod(keyClass, "of", String.class);
            Class<?> keyType = keyClass;

            p.resolver = id -> {
                Object definition = null;
                if (byIdString != null) {
                    definition = byIdString.invoke(null, id);
                }
                if (definition == null && byIdKey != null && keyOf != null) {
                    definition = byIdKey.invoke(null, keyOf.invoke(null, id));
                }
                if (definition == null && byIdKey != null && keyType != null) {
                    // Probar con namespace craftengine y clave minecraft si es corto
                    String full = id.contains(":") ? id : "craftengine:" + id;
                    definition = byIdKey.invoke(null, keyOf.invoke(null, full));
                }
                if (definition == null) {
                    return null;
                }
                return buildCraftEngineItem(definition);
            };

            Method getId = findMethod(api, "getCustomItemId", ItemStack.class);
            Method asString = keyType == null ? null : findMethod(keyType, "asString");
            p.idReader = item -> {
                if (getId == null) {
                    return null;
                }
                Object value = getId.invoke(null, item);
                if (value == null) {
                    return null;
                }
                if (asString != null) {
                    try {
                        Object s = asString.invoke(value);
                        if (s != null) {
                            return s.toString();
                        }
                    } catch (Throwable ignored) {
                        // usa toString
                    }
                }
                return value.toString();
            };

            p.idLister = () -> {
                List<String> result = new ArrayList<>();
                for (String name : List.of("loadedItems", "loadedItemsMap", "items")) {
                    Method m = findMethod(api, name);
                    if (m == null) {
                        continue;
                    }
                    Object value = m.invoke(null);
                    if (value instanceof Map<?, ?> map) {
                        for (Object key : map.keySet()) {
                            String text = keyToString(key, asString);
                            if (text != null) {
                                result.add(text);
                            }
                        }
                        break;
                    }
                }
                return result;
            };
        } catch (Throwable ignored) {
            p.resolver = null;
            p.idReader = null;
            p.idLister = null;
        }
    }

    private static ItemStack buildCraftEngineItem(Object definition) throws Exception {
        for (Method method : definition.getClass().getMethods()) {
            if (!method.getName().equals("buildBukkitItem")) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length == 0) {
                Object item = method.invoke(definition);
                if (item instanceof ItemStack stack) {
                    return stack;
                }
            } else if (params.length == 1 && params[0].isInstance(null)) {
                // requiere jugador: no disponible desde consola/crafteo
            }
        }
        throw new NoSuchMethodException("buildBukkitItem");
    }

    // --- ItemsAdder ---

    private static void initItemsAdder() {
        Provider p = addProvider("itemsadder", "ItemsAdder");
        if (!installed("ItemsAdder")) {
            return;
        }
        try {
            Class<?> customStack = Class.forName("dev.lone.itemsadder.api.CustomStack");
            Method getInstance = findMethod(customStack, "getInstance", String.class);
            Method getItemStack = findMethod(customStack, "getItemStack");
            Method byItemStack = findMethod(customStack, "byItemStack", ItemStack.class);
            Method getNamespacedId = findMethod(customStack, "getNamespacedID");
            if (getInstance == null || getItemStack == null) {
                return;
            }
            p.resolver = id -> {
                Object custom = getInstance.invoke(null, id);
                if (custom == null) {
                    return null;
                }
                Object item = getItemStack.invoke(custom);
                return item instanceof ItemStack stack ? stack : null;
            };
            if (byItemStack != null && getNamespacedId != null) {
                p.idReader = item -> {
                    Object custom = byItemStack.invoke(null, item);
                    if (custom == null) {
                        return null;
                    }
                    Object id = getNamespacedId.invoke(custom);
                    return id == null ? null : id.toString();
                };
            }
        } catch (Throwable ignored) {
            p.resolver = null;
            p.idReader = null;
        }
    }

    // --- Oraxen ---

    private static void initOraxen() {
        Provider p = addProvider("oraxen", "Oraxen");
        if (!installed("Oraxen")) {
            return;
        }
        try {
            Class<?> api = Class.forName("io.th0rgal.oraxen.api.OraxenItems");
            Method getItemById = findMethod(api, "getItemById", String.class);
            Method getIdByItem = findMethod(api, "getIdByItem", ItemStack.class);
            if (getItemById == null) {
                return;
            }
            p.resolver = id -> {
                Object builder = getItemById.invoke(null, id);
                if (builder == null) {
                    return null;
                }
                Object item = builder.getClass().getMethod("build").invoke(builder);
                return item instanceof ItemStack stack ? stack : null;
            };
            if (getIdByItem != null) {
                p.idReader = item -> {
                    Object id = getIdByItem.invoke(null, item);
                    return id == null ? null : id.toString();
                };
            }
            Method getItemNames = findMethod(api, "getItemNames");
            if (getItemNames != null) {
                p.idLister = () -> {
                    Object value = getItemNames.invoke(null);
                    List<String> names = new ArrayList<>();
                    if (value instanceof Collection<?> collection) {
                        for (Object entry : collection) {
                            if (entry != null) {
                                names.add(entry.toString());
                            }
                        }
                    } else if (value instanceof Map<?, ?> map) {
                        for (Object entry : map.keySet()) {
                            if (entry != null) {
                                names.add(entry.toString());
                            }
                        }
                    }
                    return names;
                };
            }
        } catch (Throwable ignored) {
            p.resolver = null;
            p.idReader = null;
            p.idLister = null;
        }
    }

    // --- Nexo ---

    private static void initNexo() {
        Provider p = addProvider("nexo", "Nexo");
        if (!installed("Nexo")) {
            return;
        }
        try {
            Class<?> api = Class.forName("com.nexomc.nexo.api.NexoItems");
            Method itemFromId = findMethod(api, "itemFromId", String.class);
            Method idFromItem = findMethod(api, "idFromItem", ItemStack.class);
            if (itemFromId == null) {
                return;
            }
            p.resolver = id -> {
                Object builder = itemFromId.invoke(null, id);
                if (builder == null) {
                    return null;
                }
                Object item = builder.getClass().getMethod("build").invoke(builder);
                return item instanceof ItemStack stack ? stack : null;
            };
            if (idFromItem != null) {
                p.idReader = item -> {
                    Object id = idFromItem.invoke(null, item);
                    return id == null ? null : id.toString();
                };
            }
            for (String name : List.of("items", "getItems", "itemNames")) {
                Method lister = findMethod(api, name);
                if (lister == null) {
                    continue;
                }
                p.idLister = () -> {
                    Object value = lister.invoke(null);
                    List<String> names = new ArrayList<>();
                    if (value instanceof Map<?, ?> map) {
                        for (Object key : map.keySet()) {
                            if (key != null) {
                                names.add(key.toString());
                            }
                        }
                    } else if (value instanceof Collection<?> collection) {
                        for (Object entry : collection) {
                            if (entry != null) {
                                names.add(entry.toString());
                            }
                        }
                    }
                    return names;
                };
                break;
            }
        } catch (Throwable ignored) {
            p.resolver = null;
            p.idReader = null;
            p.idLister = null;
        }
    }

    // --- Utilidades de reflexión ---

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        try {
            Method method = type.getMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String keyToString(Object key, Method asString) {
        if (key == null) {
            return null;
        }
        if (asString != null) {
            try {
                Object text = asString.invoke(key);
                if (text != null) {
                    return text.toString();
                }
            } catch (Throwable ignored) {
                // cae a toString
            }
        }
        return key.toString();
    }

    // --- API pública ---

    /** ¿Hay algún plugin de ítems personalizados disponible? */
    public static boolean isAvailable() {
        init();
        for (Provider p : PROVIDERS) {
            if (p.available()) {
                return true;
            }
        }
        return false;
    }

    /** Lista de proveedores disponibles: CraftEngine, ItemsAdder, Oraxen, Nexo. */
    public static List<String> availableProviders() {
        init();
        List<String> names = new ArrayList<>();
        for (Provider p : PROVIDERS) {
            if (p.available()) {
                names.add(p.pluginName);
            }
        }
        return names;
    }

    /**
     * Crea el ítem personalizado a partir de un ID con prefijo de proveedor.
     *
     * @param raw {@code craftengine:ruby}, {@code itemsadder:pack:espada},
     *            {@code oraxen:ruby_sword}, {@code nexo:ruby}, o un ID sin
     *            prefijo que se prueba en todos los proveedores.
     * @return el ítem, o {@code null} si no existe / no está disponible.
     */
    public static ItemStack resolve(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        init();
        String value = raw.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        if (colon > 0) {
            String head = lower.substring(0, colon);
            String rest = value.substring(colon + 1).trim();
            String prefix = switch (head) {
                case "ce", "craftengine" -> "craftengine";
                case "ia", "itemsadder" -> "itemsadder";
                case "orax", "oraxen" -> "oraxen";
                case "nx", "nexo", "nexus" -> "nexo";
                default -> null;
            };
            if (prefix != null) {
                return resolveFrom(prefix, rest);
            }
            if ("minecraft".equals(head)) {
                return null;
            }
        }
        // Sin prefijo reconocido: probar cada proveedor con el ID tal cual.
        for (Provider p : PROVIDERS) {
            if (!p.available()) {
                continue;
            }
            ItemStack item = p.resolve(value);
            if (item == null && "craftengine".equals(p.prefix) && !value.contains(":")) {
                item = p.resolve("craftengine:" + value);
            }
            if (item != null) {
                return item;
            }
        }
        return null;
    }

    private static ItemStack resolveFrom(String prefix, String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (Provider p : PROVIDERS) {
            if (!p.prefix.equals(prefix)) {
                continue;
            }
            if (!p.available()) {
                return null;
            }
            ItemStack stack = p.resolve(id);
            if (stack == null && "craftengine".equals(prefix) && !id.contains(":")) {
                stack = p.resolve("craftengine:" + id);
            }
            return stack;
        }
        return null;
    }

    /**
     * ID del ítem personalizado con prefijo de proveedor
     * ({@code craftengine:ruby}, {@code itemsadder:pack:espada}, ...),
     * o {@code null} si es un ítem normal.
     */
    public static String idOf(ItemStack item) {
        if (item == null) {
            return null;
        }
        init();
        for (Provider p : PROVIDERS) {
            if (!p.available()) {
                continue;
            }
            String id = p.idOf(item);
            if (id != null && !id.isBlank()) {
                return p.prefix + ":" + id;
            }
        }
        return null;
    }

    public static boolean isCustom(ItemStack item) {
        return idOf(item) != null;
    }

    /** Lista todos los IDs cargados de todos los proveedores disponibles. */
    public static List<String> ids() {
        init();
        List<String> ids = new ArrayList<>();
        for (Provider p : PROVIDERS) {
            if (!p.available()) {
                continue;
            }
            for (String id : p.ids()) {
                String full = p.prefix + ":" + id;
                if (!ids.contains(full)) {
                    ids.add(full);
                }
            }
        }
        ids.sort(String.CASE_INSENSITIVE_ORDER);
        return ids;
    }

    /** Lista de proveedores instalados y disponibles. */
    public static String providerList() {
        List<String> names = availableProviders();
        return names.isEmpty() ? "ninguno" : String.join(", ", names);
    }
}
