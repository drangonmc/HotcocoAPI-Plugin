package cn.hotcoco.api.internal;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {
    private static String defaults() throws Exception {
        try (InputStream input = ConfigurationTest.class.getResourceAsStream("/config.yml")) {
            return new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void freshInstallRequiresNoExternalService() throws Exception {
        var settings = Configuration.read(defaults(), Map.of());
        assertTrue(settings.sqliteEnabled());
        assertFalse(settings.preferMysql());
        assertNull(settings.mysql());
        assertNull(settings.redis());
    }

    @Test
    void neverGuessTheDefaultDatabaseFromBadInput() throws Exception {
        String text = defaults();
        for (String bad : new String[]{
                text.replace("default-sql: sqlite", "default-sql: mysql"),
                text.replace("default-sql: sqlite", "default-sql: mysq1"),
                text.replace("default-sql:", "default:"),
                text + "\ndefault-sql: mysql\n",
                text.replace("queue-capacity: 512", "queue-capacity: -1"),
                text.replace("enabled: true", "enabled: 'true'"),
                "mysql: [broken\npassword: PRIVATE-TEST-VALUE"}) {
            var error = assertThrows(IllegalArgumentException.class, () -> Configuration.read(bad, Map.of()));
            assertFalse(error.getMessage().contains("PRIVATE-TEST-VALUE"));
        }
    }

    @Test
    void secretsCanStayOutOfConfigAndDiagnostics() throws Exception {
        String text = defaults().replace("mysql:\n  enabled: false", "mysql:\n  enabled: true")
                .replace("default-sql: sqlite", "default-sql: mysql")
                .replace("password-env: ''", "password-env: 'HOTCOCO_TEST_PASSWORD'");
        assertThrows(IllegalArgumentException.class, () -> Configuration.read(text, Map.of()));
        var settings = Configuration.read(text, Map.of("HOTCOCO_TEST_PASSWORD", "秘密 & : #"));
        assertEquals("秘密 & : #", settings.mysql().password());
        assertFalse(settings.toString().contains("秘密"));
    }
}
