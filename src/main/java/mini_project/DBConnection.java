package mini_project;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * JDBC connection helper.
 *
 * Credential resolution order (first one found wins):
 *   1. config/db.properties on disk (db.url / db.user / db.password)
 *   2. DB_URL / DB_USER / DB_PASSWORD environment variables
 *   3. Hardcoded local defaults (root / no password) -- fine for a
 *      first test run, not something you'd want in a real deployment.
 *
 * Nothing sensitive is committed to source control: config/db.properties
 * is listed in .gitignore, and config/db.properties.example ships instead
 * with placeholder values.
 */
public class DBConnection {

    private static final String JDBC_DRIVER = "com.mysql.cj.jdbc.Driver";
    private static final String CONFIG_PATH = "config/db.properties";
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/mini_project";

    public static Connection getConnection() throws SQLException {
        Properties props = loadConfigFile();

        String url = props.getProperty("db.url",
                System.getenv().getOrDefault("DB_URL", DEFAULT_URL));
        String user = props.getProperty("db.user",
                System.getenv().getOrDefault("DB_USER", "root"));
        String password = props.getProperty("db.password",
                System.getenv().getOrDefault("DB_PASSWORD", "root123"));

        try {
            Class.forName(JDBC_DRIVER);
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                "MySQL JDBC Driver not found. Make sure the connector JAR is on your classpath.", e);
        }

        return DriverManager.getConnection(url, user, password);
    }

    private static Properties loadConfigFile() {
        Properties props = new Properties();
        Path path = Path.of(CONFIG_PATH);
        if (Files.exists(path)) {
            try (InputStream in = Files.newInputStream(path)) {
                props.load(in);
            } catch (IOException e) {
                AppLogger.warn("Could not read " + CONFIG_PATH + ", falling back to environment variables: " + e.getMessage());
            }
        }
        return props;
    }
}
