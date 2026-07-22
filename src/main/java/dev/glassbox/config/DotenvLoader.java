package dev.glassbox.config;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvEntry;

public final class DotenvLoader {

    private DotenvLoader() {
    }

    public static void load() {
        for (java.util.Map.Entry<String, String> envEntry : System.getenv().entrySet()) {
            String key = envEntry.getKey();
            String value = envEntry.getValue();
            if (value != null) {
                String trimmed = value.trim();
                if (!trimmed.equals(value)) {
                    System.setProperty(key, trimmed);
                }
            }
        }

        Dotenv dotenv = Dotenv.configure()
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();

        for (DotenvEntry entry : dotenv.entries()) {
            String key = entry.getKey();
            if (System.getenv(key) == null && System.getProperty(key) == null) {
                String value = entry.getValue();
                System.setProperty(key, value != null ? value.trim() : null);
            }
        }
        mapSpringProperty("SPRING_PROFILES_ACTIVE", "spring.profiles.active");
        mapSpringBootDebug();
        mapAwsCredential("AWS_REGION", "aws.region");
        mapAwsCredential("AWS_ACCESS_KEY_ID", "aws.accessKeyId");
        mapAwsCredential("AWS_SECRET_ACCESS_KEY", "aws.secretAccessKey");
        mapAwsCredential("AWS_SESSION_TOKEN", "aws.sessionToken");
    }

    private static void mapSpringProperty(String environmentKey, String systemPropertyKey) {
        if (System.getenv(environmentKey) != null || System.getProperty(systemPropertyKey) != null) {
            return;
        }
        String value = System.getProperty(environmentKey);
        if (value != null && !value.isBlank()) {
            System.setProperty(systemPropertyKey, value);
        }
    }

    private static void mapSpringBootDebug() {
        if (System.getProperty("debug") != null) {
            return;
        }
        String explicitDebug = System.getProperty("SPRING_BOOT_DEBUG");
        System.setProperty("debug", explicitDebug == null || explicitDebug.isBlank() ? "false" : explicitDebug);
    }

    private static void mapAwsCredential(String environmentKey, String systemPropertyKey) {
        if (System.getenv(environmentKey) != null || System.getProperty(systemPropertyKey) != null) {
            return;
        }
        String value = System.getProperty(environmentKey);
        if (value != null && !value.isBlank()) {
            System.setProperty(systemPropertyKey, value);
        }
    }
}
