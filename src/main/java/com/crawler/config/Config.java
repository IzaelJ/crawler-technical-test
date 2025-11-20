package com.crawler.config;

import java.io.InputStream;
import java.util.Optional;
import java.util.Properties;

public final class Config {
    private final Properties props = new Properties();

    private Config() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("app.properties")) {
            if (is != null) props.load(is);
            else throw new IllegalStateException("Missing app.properties in resources");
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load app.properties", e);
        }
    }

    private static final Config INSTANCE = new Config();

    private static Optional<String> findRaw(String key) {
        return Optional.ofNullable(System.getProperty(key))
                .or(() -> Optional.ofNullable(System.getenv(key)))
                .or(() -> Optional.ofNullable(INSTANCE.props.getProperty(key)));
    }

    public static String get(String key) {
        return findRaw(key).orElseThrow(() ->
                new IllegalStateException("Missing configuration key: " + key));
    }

    public static int getInt(String key) {
        return Integer.parseInt(get(key));
    }

    public static long getLong(String key) {
        return Long.parseLong(get(key));
    }
}


