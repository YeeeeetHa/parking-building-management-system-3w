package utils;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.logging.Logger;

/**
 * Immutable SMTP configuration holder loaded from JVM system properties,
 * environment variables, or the bundled smartparking.properties classpath file.
 *
 * <p>Resolution priority (highest wins):
 * <ol>
 *   <li>JVM system properties (set via Tomcat context params or -D flags)</li>
 *   <li>OS environment variables</li>
 *   <li>smartparking.properties bundled at WEB-INF/classes</li>
 *   <li>Hardcoded defaults (smtp.gmail.com:587)</li>
 * </ol>
 *
 * <p>When username or password are absent, mock mode is activated automatically
 * so that local development environments never receive HTTP 503 errors during
 * password-reset OTP requests. The generated OTP is printed to the server console.
 */
public final class SmtpSettings {
    private static final Logger LOGGER = Logger.getLogger(SmtpSettings.class.getName());

    /* ── Instance Fields ─────────────────────────────────────────────────────── */

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String fromEmail;
    private final String fromName;
    private final boolean ssl;
    private final boolean startTls;
    private final boolean mock;

    /* ── Constructors ────────────────────────────────────────────────────────── */

    private SmtpSettings(String host, int port, String username, String password,
                         String fromEmail, String fromName, boolean ssl,
                         boolean startTls, boolean mock) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.fromEmail = fromEmail;
        this.fromName = fromName;
        this.ssl = ssl;
        this.startTls = startTls;
        this.mock = mock;
    }

    /* ── Factory Methods ─────────────────────────────────────────────────────── */

    /**
     * Loads SMTP settings from all environment sources and returns an immutable
     * configuration instance. JVM system properties take priority over environment
     * variables, which take priority over smartparking.properties.
     *
     * <p>If SMARTPARKING_SMTP_USERNAME or SMARTPARKING_SMTP_APP_PASSWORD are missing
     * or blank, mock mode is automatically enabled so password-reset OTP requests
     * succeed locally without requiring live Gmail credentials. The OTP value is
     * printed to the Tomcat console log for manual verification.
     *
     * @return configured SmtpSettings instance, never null
     */
    public static SmtpSettings fromEnvironment() {
        // Attempt to load bundled smartparking.properties from the classpath (WEB-INF/classes)
        Properties fileProps = new Properties();
        try (InputStream input = SmtpSettings.class.getClassLoader().getResourceAsStream("smartparking.properties")) {
            if (input != null) {
                fileProps.load(input);
            }
        } catch (IOException e) {
            // Properties loading failure is non-fatal; all values fall back to defaults
        }

        String host     = setting(fileProps, "SMARTPARKING_SMTP_HOST", "smtp.gmail.com");
        int    port     = integerSetting(fileProps, "SMARTPARKING_SMTP_PORT", 587);
        String username = setting(fileProps, "SMARTPARKING_SMTP_USERNAME", "");
        String password = setting(fileProps, "SMARTPARKING_SMTP_APP_PASSWORD",
                          setting(fileProps, "SMARTPARKING_SMTP_PASSWORD", ""));
        String fromEmail = setting(fileProps, "SMARTPARKING_SMTP_FROM_EMAIL", username);
        String fromName  = setting(fileProps, "SMARTPARKING_SMTP_FROM_NAME", "SmartParking");
        boolean ssl      = booleanSetting(fileProps, "SMARTPARKING_SMTP_SSL", port == 465);
        boolean startTls = booleanSetting(fileProps, "SMARTPARKING_SMTP_STARTTLS", !ssl);

        // Read the explicit mock flag first; if not set, fall back to auto-detection
        boolean explicitMock = booleanSetting(fileProps, "SMARTPARKING_SMTP_USE_MOCK", false);

        // Auto-enable mock mode when credentials are absent to avoid HTTP 503 errors locally.
        // This preserves real SMTP delivery whenever credentials are properly configured.
        boolean credentialsMissing = blank(username) || blank(password);
        boolean mock = explicitMock || credentialsMissing;

        if (credentialsMissing && !explicitMock) {
            LOGGER.warning(
                "[SmartParking SMTP] Gmail credentials are not configured. "
                + "OTP emails will be printed to the console instead of sent. "
                + "To enable real Gmail delivery, open src/java/smartparking.properties "
                + "and set SMARTPARKING_SMTP_USERNAME and SMARTPARKING_SMTP_APP_PASSWORD "
                + "to a Gmail address and its 16-character App Password."
            );
        }

        return new SmtpSettings(host, port, username, password, fromEmail,
                fromName, ssl, startTls, mock);
    }

    /* ── Validation & Getters ────────────────────────────────────────────────── */

    /**
     * Checks whether all mandatory SMTP connection fields are present and valid.
     *
     * @return true if mandatory host, port, username, password, and sender email are present
     */
    public boolean isConfigured() {
        return !blank(host) && port > 0 && !blank(username)
                && !blank(password) && !blank(fromEmail);
    }

    public String getHost() { return host; }
    public int getPort() { return port; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getFromEmail() { return fromEmail; }
    public String getFromName() { return fromName; }
    public boolean isSsl() { return ssl; }
    public boolean isStartTls() { return startTls; }
    public boolean isMock() { return mock; }

    /* ── Configuration Resolution Helpers ───────────────────────────────────── */

    private static String setting(Properties fileProps, String name, String fallback) {
        String value = System.getProperty(name);
        if (blank(value)) value = System.getenv(name);
        if (blank(value) && fileProps != null) value = fileProps.getProperty(name);
        return blank(value) ? fallback : value.trim();
    }

    private static int integerSetting(Properties fileProps, String name, int fallback) {
        String value = setting(fileProps, name, String.valueOf(fallback));
        try {
            int parsed = Integer.parseInt(value);
            return parsed > 0 && parsed <= 65535 ? parsed : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static boolean booleanSetting(Properties fileProps, String name, boolean fallback) {
        String value = setting(fileProps, name, String.valueOf(fallback));
        if ("true".equalsIgnoreCase(value) || "1".equals(value)
                || "yes".equalsIgnoreCase(value)) return true;
        if ("false".equalsIgnoreCase(value) || "0".equals(value)
                || "no".equalsIgnoreCase(value)) return false;
        return fallback;
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

