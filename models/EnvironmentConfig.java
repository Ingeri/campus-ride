package models;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Reads local .env settings, while allowing real environment variables to override them. */
public final class EnvironmentConfig {
    private static final Map<String, String> dotEnv = new HashMap<>();
    private static boolean loaded;

    private EnvironmentConfig() { }

    public static synchronized void loadDotEnv() {
        if (loaded) return;
        loaded = true;
        Path file = Path.of(".env");
        if (!Files.isRegularFile(file)) return;
        try {
            for (String line : Files.readAllLines(file)) {
                String entry = line.trim();
                if (entry.isEmpty() || entry.startsWith("#")) continue;
                if (entry.startsWith("export ")) entry = entry.substring(7).trim();
                int equals = entry.indexOf('=');
                if (equals <= 0) continue;
                String key = entry.substring(0, equals).trim();
                if (!key.matches("[A-Za-z_][A-Za-z0-9_]*")) continue;
                String value = entry.substring(equals + 1).trim();
                if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'")))) {
                    value = value.substring(1, value.length() - 1);
                } else {
                    int comment = value.indexOf(" #");
                    if (comment >= 0) value = value.substring(0, comment).trim();
                }
                dotEnv.put(key, value);
            }
        } catch (IOException e) {
            System.err.println("Could not read .env: " + e.getMessage());
        }
    }

    public static String get(String key, String defaultValue) {
        loadDotEnv();
        String environmentValue = System.getenv(key);
        if (environmentValue != null) return environmentValue;
        return dotEnv.getOrDefault(key, defaultValue);
    }
}
