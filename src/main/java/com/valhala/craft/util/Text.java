package com.valhala.craft.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Convierte texto con cualquier formato de color a un {@link Component}.
 *
 * <p>Admite a la vez:</p>
 * <ul>
 *   <li>MiniMessage: {@code <b><color:#00FF30>Texto</color></b>}</li>
 *   <li>Hex corto legacy: {@code &#00FF30&lTexto}</li>
 *   <li>Hex largo legacy: {@code &x&0&0&F&F&3&0&lTexto}</li>
 *   <li>Códigos clásicos: {@code &a&lTexto}</li>
 * </ul>
 *
 * <p>Nunca lanza excepciones: si el texto contiene algo que MiniMessage no
 * entiende (por ejemplo {@code <nombre>}), se muestra tal cual en lugar de
 * romper el mensaje.</p>
 */
public final class Text {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private static final Pattern HEX_X = Pattern.compile("(?i)&x(&[0-9a-f]){6}");
    private static final Pattern HEX_SHORT = Pattern.compile("(?i)&#([0-9a-f]{6})");
    private static final Pattern TAG = Pattern.compile("<(/?)([^<>]+)>");

    /** Etiquetas MiniMessage que sí existen y no deben escaparse. */
    private static final Set<String> TAGS = Set.of(
            "bold", "b", "italic", "i", "underlined", "u", "strikethrough", "st",
            "obfuscated", "obf", "reset", "newline", "br", "gradient", "rainbow",
            "transition", "color", "colour", "click", "hover", "key", "lang",
            "translate", "selector", "score", "nbt", "font", "shadow", "pride"
    );

    /** Nombres de color admitidos por MiniMessage. */
    private static final Set<String> COLORS = Set.of(
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "grey", "dark_gray", "dark_grey", "blue", "green", "aqua",
            "red", "light_purple", "yellow", "white"
    );

    private Text() {
    }

    /**
     * Convierte cualquier combinación de formatos a un componente.
     * Si algo falla, devuelve el texto sin formato en lugar de un error.
     */
    public static Component deserialize(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }

        String value = convertHexX(input);
        value = convertHexShort(value);
        value = legacyToMini(value);
        value = escapeUnknownTags(value);

        try {
            return MINI.deserialize(value);
        } catch (Exception ignored) {
            // Último recurso: quitar cualquier resto de formato y mostrar el texto.
            return Component.text(value.replaceAll("<[^<>]*>", ""));
        }
    }

    /** {@code &x&0&0&F&F&3&0} → {@code <#00FF30>}. */
    private static String convertHexX(String input) {
        Matcher matcher = HEX_X.matcher(input);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String match = matcher.group();
            StringBuilder hex = new StringBuilder("#");
            for (int i = 0; i < match.length(); i++) {
                char c = match.charAt(i);
                if (c != '&' && c != 'x' && c != 'X') {
                    hex.append(c);
                }
            }
            matcher.appendReplacement(out, Matcher.quoteReplacement("<" + hex + ">"));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /** {@code &#00FF30} → {@code <#00FF30>}. */
    private static String convertHexShort(String input) {
        Matcher matcher = HEX_SHORT.matcher(input);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(out,
                    Matcher.quoteReplacement("<#" + matcher.group(1).toUpperCase() + ">"));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    /** Convierte los códigos {@code &a}, {@code &l}, etc. a etiquetas MiniMessage. */
    private static String legacyToMini(String input) {
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '&' && i + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(i + 1));
                String tag = switch (code) {
                    case '0' -> "black";
                    case '1' -> "dark_blue";
                    case '2' -> "dark_green";
                    case '3' -> "dark_aqua";
                    case '4' -> "dark_red";
                    case '5' -> "dark_purple";
                    case '6' -> "gold";
                    case '7' -> "gray";
                    case '8' -> "dark_gray";
                    case '9' -> "blue";
                    case 'a' -> "green";
                    case 'b' -> "aqua";
                    case 'c' -> "red";
                    case 'd' -> "light_purple";
                    case 'e' -> "yellow";
                    case 'f' -> "white";
                    case 'k' -> "obfuscated";
                    case 'l' -> "bold";
                    case 'm' -> "strikethrough";
                    case 'n' -> "underlined";
                    case 'o' -> "italic";
                    case 'r' -> "reset";
                    default -> null;
                };
                if (tag != null) {
                    out.append('<').append(tag).append('>');
                    i++;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    /**
     * Escapa las etiquetas que MiniMessage no reconoce para que se muestren
     * como texto ({@code <nombre>}, {@code <craft>}, ...) en vez de provocar
     * un error de parseo.
     */
    private static String escapeUnknownTags(String input) {
        Matcher matcher = TAG.matcher(input);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String body = matcher.group(2);
            if (isKnownTag(body)) {
                matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group()));
            } else {
                matcher.appendReplacement(out,
                        Matcher.quoteReplacement("\\<" + matcher.group(1) + body + ">"));
            }
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static boolean isKnownTag(String body) {
        String name = body;
        int colon = name.indexOf(':');
        if (colon >= 0) {
            name = name.substring(0, colon);
        }
        name = name.trim().toLowerCase();
        if (name.startsWith("#")) {
            return true;
        }
        return TAGS.contains(name) || COLORS.contains(name);
    }

    /** Quita el formato y devuelve texto plano (útil para logs o nombres). */
    public static String plain(String input) {
        return PlainTextComponentSerializer.plainText().serialize(deserialize(input));
    }
}
