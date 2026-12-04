package pe.odontosync.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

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

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ex) {
            throw new ExceptionInInitializerError("No se encontró el driver JDBC de MySQL: " + ex.getMessage());
        }
    }

    private DatabaseConnection() { }

    /** One disposable production connection for startup diagnostics; never a demo connection. */
    static Connection openWarmupConnection() throws SQLException {
        if (pe.odontosync.demo.DemoConfig.enabled()) {
            throw new SQLException("El calentamiento principal no está disponible en demo.");
        }
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new SQLException("Configura ODONTOSYNC_DB_PASSWORD antes de iniciar OdontoSync.");
        }
        Properties properties = new Properties();
        properties.setProperty("user", USER);
        properties.setProperty("password", PASSWORD);
        properties.setProperty("connectTimeout", "5000");
        properties.setProperty("socketTimeout", "5000");
        return DriverManager.getConnection(URL, properties);
    }

    public static Connection getConnection() throws SQLException {
        if (pe.odontosync.demo.DemoConfig.enabled()) return pe.odontosync.demo.DemoRuntime.connection();
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new SQLException("Configura ODONTOSYNC_DB_PASSWORD antes de iniciar OdontoSync.");
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
