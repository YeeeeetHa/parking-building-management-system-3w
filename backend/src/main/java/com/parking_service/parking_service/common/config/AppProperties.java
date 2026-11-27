package com.parking_service.parking_service.common.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Strongly typed application properties bound from {@code app.*}.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Cors cors = new Cors();
    private Google google = new Google();
    private Auth auth = new Auth();
    private Security security = new Security();
    private Support support = new Support();
    private Storage storage = new Storage();
    private Mail mail = new Mail();

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));
    }

    @Getter
    @Setter
    public static class Google {
        private String clientId = "";
    }

    @Getter
    @Setter
    public static class Auth {
        private Duration sessionTtl = Duration.ofHours(8);
        private Duration otpTtl = Duration.ofMinutes(5);
        private Duration resetTokenTtl = Duration.ofMinutes(10);
        private Duration nonceTtl = Duration.ofMinutes(10);
        private boolean cookieSecure = false;
    }

    @Getter
    @Setter
    public static class Security {
        private List<String> protectedSuperAdmins = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class Support {
        private String phone = "0813583888";
    }

    @Getter
    @Setter
    public static class Storage {
        private String uploadDir = "./uploads";
        private String profileImageDir = "../storage/profile_image";
        private String parkingImageDir = "../storage/parking_image";
    }

    @Getter
    @Setter
    public static class Mail {
        private String fromName = "SmartParking Support";
        private boolean mock = false;
    }
}
