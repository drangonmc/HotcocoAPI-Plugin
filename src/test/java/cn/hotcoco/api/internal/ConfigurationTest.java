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
    void freshInstallStartsLocalServicesAndOldConfigIsNeverReinterpreted() throws Exception {
        String text = defaults();
        var fresh = Configuration.read(text, Map.of());
        assertTrue(fresh.embedded().mysql());
        assertTrue(fresh.embedded().redis());
        assertFalse(fresh.preferMysql());
        var legacy = Configuration.read(text.substring(0, text.indexOf("embedded:")), Map.of());
        assertFalse(legacy.embedded().mysql());
        assertFalse(legacy.embedded().redis());
    }

    @Test
    void conflictingServicesAndUnboundedMemoryAreRejected() throws Exception {
        String text = defaults();
        for (String invalid : new String[]{
                text.replace("redis-port: 16379", "redis-port: 13306"),
                text.replace("mysql-buffer-mib: 32", "mysql-buffer-mib: 0"),
                text.replace("redis-memory-mib: 32", "redis-memory-mib: -1"),
                text.replace("redis:\n  enabled: false", "redis:\n  enabled: true"),
                text.replace("mysql:\n  enabled: false", "mysql:\n  enabled: true")}) {
            assertThrows(IllegalArgumentException.class, () -> Configuration.read(invalid, Map.of()));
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
                text.replace("default-sql: sqlite", "default-sql: mysql").replace("mysql: true", "mysql: false"),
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
                .replace("mysql: true", "mysql: false")
                .replace("default-sql: sqlite", "default-sql: mysql")
                .replace("password-env: ''", "password-env: 'HOTCOCO_TEST_PASSWORD'");
        assertThrows(IllegalArgumentException.class, () -> Configuration.read(text, Map.of()));
        var settings = Configuration.read(text, Map.of("HOTCOCO_TEST_PASSWORD", "秘密 & : #"));
        assertEquals("秘密 & : #", settings.mysql().password());
        assertFalse(settings.toString().contains("秘密"));
    }
}
