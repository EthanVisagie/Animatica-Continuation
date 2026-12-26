package io.github.foundationgames.animatica.util;

import com.google.common.collect.ImmutableMap;
import io.github.foundationgames.animatica.Animatica;
import io.github.foundationgames.animatica.util.exception.InvalidPropertyException;
import io.github.foundationgames.animatica.util.exception.MissingPropertyException;
import io.github.foundationgames.animatica.util.exception.PropertyParseException;
import net.minecraft.resources.Identifier;

import java.util.Map;
import java.util.Properties;

public enum PropertyUtil {;
    public static String get(Identifier file, Properties properties, String key) throws PropertyParseException {
        var p = properties.getProperty(key);
        if (p == null) {
            throw new MissingPropertyException(file, key);
        }
        // Properties keeps trailing spaces, which OptiFine ignores.
        return p.trim();
    }

    public static Properties getSubProperties(Properties properties, String key) {
        var p = new Properties();
        final var prefix = key + ".";
        for (String k : properties.stringPropertyNames()) {
            if (k.startsWith(prefix)) {
                var newKey = k.replaceFirst(prefix, "");
                p.setProperty(newKey, properties.getProperty(k));
            }
        }
        return p;
    }

    public static int getInt(Identifier file, Properties properties, String key) throws PropertyParseException {
        int r;
        try {
            r = Integer.parseInt(get(file, properties, key));
        } catch (NumberFormatException ignored) {
            throw new InvalidPropertyException(file, key, "integer (whole number)");
        }
        return r;
    }

    public static int getIntOr(Identifier file, Properties properties, String key, int defaultVal) {
        var p = properties.getProperty(key);
        if (p == null) {
            return defaultVal;
        }
        int r;
        try {
            r = Integer.parseInt(p.trim());
        } catch (NumberFormatException ignored) {
            // OptiFine keeps the animation and uses the default, e.g. for "duration=1.8"
            Animatica.LOG.warn("Property '{}' in file '{}' is not a whole number ('{}'), using {}", key, file, p.trim(), defaultVal);
            return defaultVal;
        }
        return r;
    }

    public static boolean getBoolOr(Identifier file, Properties properties, String key, boolean defaultVal) throws PropertyParseException {
        var p = properties.getProperty(key);
        if (p == null) {
            return defaultVal;
        }
        p = p.trim();
        if ("false".equalsIgnoreCase(p) || "true".equalsIgnoreCase(p)) {
            return "true".equalsIgnoreCase(p);
        }
        throw new InvalidPropertyException(file, key, "boolean (false/true)");
    }

    public static Map<Integer, Integer> intToIntMap(Properties in) {
        var builder = ImmutableMap.<Integer, Integer>builder();
        for (String k : in.stringPropertyNames()) {
            try {
                builder.put(Integer.parseInt(k), Integer.parseInt(in.getProperty(k).trim()));
            } catch (NumberFormatException ignored) {}
        }
        return builder.build();
    }
}
