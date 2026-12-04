package pe.odontosync.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Centraliza la configuración y apertura de conexiones JDBC.
 * Las credenciales se leen desde variables de entorno y no se guardan en el código.
 */
public final class DatabaseConnection {
    private static final String URL = System.getenv().getOrDefault(
        "ODONTOSYNC_DB_URL",
        "jdbc:mysql://localhost:3306/odontosync?useUnicode=true&characterEncoding=UTF-8"
    );
    private static final String USER = System.getenv().getOrDefault("ODONTOSYNC_DB_USER", "odontosync_app");
    private static final String PASSWORD = System.getenv("ODONTOSYNC_DB_PASSWORD");

    private static final boolean POOL_ENABLED = "true".equalsIgnoreCase(System.getenv("ODONTOSYNC_DB_POOL"));
    private static HikariDataSource pool;

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ex) {
            throw new ExceptionInInitializerError("No se encontró el driver JDBC de MySQL: " + ex.getMessage());
        }
    }

    private DatabaseConnection() { }

    /** Startup diagnostic: warm the actual pool when explicitly enabled. Never a demo connection. */
    static Connection openWarmupConnection() throws SQLException {
        if (pe.odontosync.demo.DemoConfig.enabled()) {
            throw new SQLException("El calentamiento principal no está disponible en demo.");
        }
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new SQLException("Configura ODONTOSYNC_DB_PASSWORD antes de iniciar OdontoSync.");
        }
        if (POOL_ENABLED) return getConnection();
        Properties properties = new Properties();
        properties.setProperty("user", USER);
        properties.setProperty("password", PASSWORD);
        properties.setProperty("connectTimeout", "5000");
        properties.setProperty("socketTimeout", "5000");
        return DriverManager.getConnection(URL, properties);
    }

    public static Connection getConnection() throws SQLException {
        if (pe.odontosync.demo.DemoConfig.enabled()) return pe.odontosync.demo.DemoRuntime.connection();
        long started = PerformanceLog.start();
        try {
            requirePassword();
            if (!POOL_ENABLED) return DriverManager.getConnection(URL, USER, PASSWORD);
            return pooled().getConnection();
        } finally {
            PerformanceLog.end(PerformanceLog.Stage.DB_ACQUIRE, started);
        }
    }

    /** Operations with MySQL session-scoped advisory locks must physically close their connection. */
    public static Connection openDedicatedConnection() throws SQLException {
        if (pe.odontosync.demo.DemoConfig.enabled()) return pe.odontosync.demo.DemoRuntime.connection();
        long started = PerformanceLog.start();
        try {
            requirePassword();
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } finally {
            PerformanceLog.end(PerformanceLog.Stage.DB_DEDICATED, started);
        }
    }

    private static void requirePassword() throws SQLException {
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new SQLException("Configura ODONTOSYNC_DB_PASSWORD antes de iniciar OdontoSync.");
        }
    }

    private static synchronized HikariDataSource pooled() throws SQLException {
        if (pool == null) {
            try {
                HikariConfig config = new HikariConfig();
                config.setPoolName("OdontoSyncDB");
                config.setJdbcUrl(URL);
                config.setUsername(USER);
                config.setPassword(PASSWORD);
                config.setMaximumPoolSize(5);
                config.setMinimumIdle(1);
                config.setConnectionTimeout(5_000);
                config.setValidationTimeout(2_000);
                config.setInitializationFailTimeout(-1);
                pool = new HikariDataSource(config);
            } catch (RuntimeException ex) {
                throw new SQLException("No se pudo iniciar el pool de conexiones.", ex);
            }
        }
        return pool;
    }

    static synchronized void closePool() {
        if (pool != null) {
            pool.close();
            pool = null;
        }
    }
}
