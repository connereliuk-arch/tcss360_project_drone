package Model;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AnomalyRepository {
    private final String myDatabaseUrl;

    private Connection myDatabase;

    public AnomalyRepository(final String theDatabaseUrl) {
        myDatabaseUrl = theDatabaseUrl;
    }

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

    public List<AnomalyRecord> getAllAnomalies() throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    public List<AnomalyRecord> getAnomaliesByDroneId(final String theDroneId) throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies WHERE drone_id = ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theDroneId);
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    public List<AnomalyRecord> getAnomaliesByType(final String theAnomalyType) throws SQLException {
        ensureConnected();
        final String sql = "SELECT * FROM anomalies WHERE anomaly_type = ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theAnomalyType);
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    public List<AnomalyRecord> getAnomaliesByDateRange(final LocalDateTime theStart, final LocalDateTime theEnd) throws SQLException {
        ensureConnected();
        if (theStart.isAfter(theEnd)) throw new IllegalArgumentException("Invalid date range.");

        final String sql = "SELECT * FROM anomalies WHERE time_stamp BETWEEN ? AND ? ORDER BY time_stamp DESC";
        try (final PreparedStatement statement = myDatabase.prepareStatement(sql)) {
            statement.setString(1, theStart.toString());
            statement.setString(2, theEnd.toString());
            try (final ResultSet items = statement.executeQuery()) {
                return getAnomalies(items);
            }
        }
    }

    private List<AnomalyRecord> getAnomalies(final ResultSet theItems) throws SQLException {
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

    private void ensureConnected() throws SQLException {
        if (myDatabase == null || myDatabase.isClosed()) {
            throw new SQLException("Database connection is not initialized.");
        }
    }

    public void close() throws SQLException {
        myDatabase.close();
    }

}
