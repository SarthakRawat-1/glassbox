package dev.glassbox.config;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvEntry;

public final class DotenvLoader {

    private DotenvLoader() {
    }

    public static void load() {
        Dotenv dotenv = Dotenv.configure()
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();

        for (DotenvEntry entry : dotenv.entries()) {
            String key = entry.getKey();
            if (System.getenv(key) == null && System.getProperty(key) == null) {
                System.setProperty(key, entry.getValue());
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
