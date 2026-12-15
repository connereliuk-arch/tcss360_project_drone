package Model;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages database operations for storing and retrieving drone anomaly records.
 * Provides functionality for initializing the anomalies table, saving anomaly
 * records, querying anomalies by different criteria, and closing the database
 * connection.
 */
public class AnomalyRepository {

    /**
     * JDBC URL used to establish the database connection.
     */
    private final String myDatabaseUrl;

    /**
     * Active database connection used for executing SQL statements.
     */
    private Connection myDatabase;

    /**
     * Constructs an anomaly repository using the specified database URL.
     *
     * @param theDatabaseUrl JDBC URL identifying the database connection
     */
    public AnomalyRepository(final String theDatabaseUrl) {
        myDatabaseUrl = theDatabaseUrl;
    }

    /**
     * Establishes a database connection and creates the anomalies table
     * if it does not already exist.
     *
     * @throws SQLException if a database access error occurs or the
     *                      table cannot be created
     */
    public void initializeDatabase() throws SQLException {
        final String sql = "CREATE TABLE IF NOT EXISTS anomalies ("
                + "anomaly_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "drone_id TEXT NOT NULL,"
                + "anomaly_type TEXT NOT NULL,"
                + "details TEXT,"
                + "time_stamp TEXT NOT NULL,"
                + "speed REAL NOT NULL,"
                + "altitude REAL NOT NULL,"
                + "gps_latitude REAL NOT NULL,"
                + "gps_longitude REAL NOT NULL,"
                + "orientation REAL NOT NULL,"
                + "battery_level REAL NOT NULL)";
        myDatabase = DriverManager.getConnection(myDatabaseUrl);

        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.execute();
        }
    }

    /**
     * Saves an anomaly record and its associated telemetry data to the database.
     *
     * @param theAnomaly anomaly record to store
     * @return {@code true} if exactly one row was inserted; otherwise,
     *         {@code false}
     * @throws SQLException if the database connection is unavailable
     *                      or the insertion fails
     */
    public boolean saveAnomaly(final AnomalyRecord theAnomaly) throws SQLException {
        ensureConnected();
        String sql = "INSERT INTO anomalies (drone_id, anomaly_type, details, time_stamp, "
                + "speed, altitude, gps_latitude, "
                + "gps_longitude, orientation, battery_level) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theAnomaly.myDroneId());
            statement.setString(2, theAnomaly.myAnomalyType());
            statement.setString(3, theAnomaly.myDetails());
            statement.setString(4, theAnomaly.myTimestamp().toString());
            statement.setDouble(5, theAnomaly.myData().speed());
            statement.setDouble(6, theAnomaly.myData().altitude());
            statement.setDouble(7, theAnomaly.myData().latitude());
            statement.setDouble(8, theAnomaly.myData().longitude());
            statement.setDouble(9, theAnomaly.myData().orientation());
            statement.setDouble(10, theAnomaly.myData().batteryLevel());

            final int rowsAffected = statement.executeUpdate();
            return rowsAffected == 1;
        }
    }

    /**
     * Retrieves all anomaly records from the database, ordered by timestamp
     * in descending order.
     *
     * @return list of all stored anomaly records, newest first
     * @throws SQLException if the database connection is unavailable
     *                      or the query fails
     */
    public List<AnomalyRecord> getAllAnomalies() throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    /**
     * Retrieves anomaly records associated with a specific drone.
     * Results are ordered by timestamp in descending order.
     *
     * @param theDroneId unique identifier of the drone
     * @return list of anomaly records associated with the specified drone
     * @throws SQLException if the database connection is unavailable
     *                      or the query fails
     */
    public List<AnomalyRecord> getAnomaliesByDroneId(final String theDroneId)
            throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies WHERE drone_id = ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theDroneId);
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    /**
     * Retrieves anomaly records matching a specific anomaly type.
     * Results are ordered by timestamp in descending order.
     *
     * @param theAnomalyType type of anomaly to search for
     * @return list of anomaly records matching the specified type
     * @throws SQLException if the database connection is unavailable
     *                      or the query fails
     */
    public List<AnomalyRecord> getAnomaliesByType(final String theAnomalyType)
            throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies WHERE anomaly_type = ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theAnomalyType);
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    /**
     * Retrieves anomaly records whose timestamps fall within the specified
     * date range, including both endpoints.
     * Results are ordered by timestamp in descending order.
     *
     * @param theStart beginning of the date range
     * @param theEnd end of the date range
     * @return list of anomaly records within the specified date range
     * @throws IllegalArgumentException if the start date occurs after the end date
     * @throws SQLException if the database connection is unavailable
     *                      or the query fails
     */
    public List<AnomalyRecord> getAnomaliesByDateRange(
            final LocalDateTime theStart, final LocalDateTime theEnd)
            throws SQLException {
        ensureConnected();
        if (theStart.isAfter(theEnd)) {
            throw new IllegalArgumentException("Invalid date range.");
        }

        final String sql = "SELECT * FROM anomalies WHERE time_stamp BETWEEN ? AND ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theStart.toString());
            statement.setString(2, theEnd.toString());
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    /**
     * Converts database query results into a list of anomaly records.
     * Each database row is reconstructed into an {@code AnomalyRecord}
     * containing its associated {@code TelemetryData}.
     *
     * @param theItems result set containing anomaly records
     * @return list of reconstructed anomaly records
     * @throws SQLException if an error occurs while reading the result set
     */
    private List<AnomalyRecord> getAnomalies(final ResultSet theItems)
            throws SQLException {
        List<AnomalyRecord> anomalies = new ArrayList<>();
        while (theItems.next()) {
            final LocalDateTime timestamp = LocalDateTime.parse(theItems.getString("time_stamp"));

            final TelemetryData data = new TelemetryData(
                    theItems.getDouble("speed"),
                    theItems.getDouble("altitude"),
                    theItems.getDouble("gps_latitude"),
                    theItems.getDouble("gps_longitude"),
                    theItems.getDouble("orientation"),
                    theItems.getDouble("battery_level"),
                    timestamp
            );

            anomalies.add(new AnomalyRecord(
                    theItems.getString("drone_id"),
                    data,
                    timestamp,
                    theItems.getString("anomaly_type"),
                    theItems.getString("details"))
            );
        }
        return anomalies;
    }

    /**
     * Verifies that the database connection has been initialized and remains open.
     *
     * @throws SQLException if the database connection is null or closed
     */
    private void ensureConnected() throws SQLException {
        if (myDatabase == null || myDatabase.isClosed()) {
            throw new SQLException("Database connection is not initialized.");
        }
    }

    /**
     * Closes the active database connection.
     *
     * @throws SQLException if an error occurs while closing the connection
     */
    public void close() throws SQLException {
        myDatabase.close();
    }
}