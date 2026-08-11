package utils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public final class SmartParkingConfig {

    private SmartParkingConfig() {
    }

    public static String value(String key) {
        String value = clean(System.getProperty(key));
        if (!value.isEmpty()) return value;

        value = clean(System.getenv(key));
        if (!value.isEmpty()) return value;

        String[] aliases = "OCR_API_KEY".equals(key)
                ? new String[] {
                        "PLATE_RECOGNIZER_API_KEY",
                        "PLATERECOGNIZER_API_KEY",
                        "PLATE_RECOGNISER_API_KEY",
                        "PLATE_API_KEY",
                        "OCR_TOKEN"
                }
                : new String[0];

        if ("OCR_API_KEY".equals(key)) {
            for (String alias : aliases) {
                value = clean(System.getProperty(alias));
                if (!value.isEmpty()) return value;
                value = clean(System.getenv(alias));
                if (!value.isEmpty()) return value;
            }
        }

        for (File file : configFiles()) {
            value = readConfigFile(file, key);
            if (!value.isEmpty()) return value;
        }

        for (String alias : aliases) {
            for (File file : configFiles()) {
                value = readConfigFile(file, alias);
                if (!value.isEmpty()) return value;
            }
        }

        return "";
    }

    public static File tomcatDataDir(String child) {
        String configured = value("SMARTPARKING_DATA_DIR");
        File root;
        if (!configured.isEmpty()) {
            root = new File(configured);
        } else {
            String catalinaBase = clean(System.getProperty("catalina.base"));
            root = catalinaBase.isEmpty()
                    ? new File(System.getProperty("user.home"), ".smartparking-data")
                    : new File(catalinaBase, "smartparking-data");
        }
        return child == null || child.trim().isEmpty() ? root : new File(root, child);
    }

    private static File[] configFiles() {
        String catalinaBase = clean(System.getProperty("catalina.base"));
        String userDir = clean(System.getProperty("user.dir"));
        return new File[] {
                catalinaBase.isEmpty() ? null : new File(new File(catalinaBase, "conf"), "smartparking.properties"),
                catalinaBase.isEmpty() ? null : new File(new File(catalinaBase, "conf"), ".env"),
                userDir.isEmpty() ? null : new File(userDir, "smartparking.properties"),
                userDir.isEmpty() ? null : new File(userDir, ".env")
        };
    }

    private static String readConfigFile(File file, String key) {
        if (file == null || !file.isFile()) {
            return "";
        }

        Properties properties = new Properties();
        try (FileInputStream in = new FileInputStream(file)) {
            properties.load(in);
            String value = clean(properties.getProperty(key));
            if (!value.isEmpty()) return value;
        } catch (Exception ignored) {
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int eq = trimmed.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                if (key.equals(trimmed.substring(0, eq).trim())) {
                    return clean(trimmed.substring(eq + 1));
                }
            }
        } catch (Exception ignored) {
        }

        return "";
    }

    private static String clean(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.trim();
        if ((cleaned.startsWith("\"") && cleaned.endsWith("\""))
                || (cleaned.startsWith("'") && cleaned.endsWith("'"))) {
            cleaned = cleaned.substring(1, cleaned.length() - 1).trim();
        }
        return cleaned;
    }
}
