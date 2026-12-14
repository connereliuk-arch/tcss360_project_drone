package Model;

import java.time.LocalDateTime;

/**
 * Holds all the telemetry for one drone at one point in time.
 * This is a record since all it really does is carry data between classes.
 * Records can't be changed once they're made, and Java makes the constructor
 * and the accessors (speed(), altitude(), etc.) for us automatically.
 *
 * @param speed        how fast the drone is going (mph)
 * @param altitude     how high up the drone is (meters)
 * @param latitude     GPS north/south position (degrees)
 * @param longitude    GPS east/west position (degrees)
 * @param orientation  which way the drone is facing (0 - 360 degrees, 0 is north)
 * @param batteryLevel battery left as a percent (0 - 100)
 * @param timestamp    when this reading was taken
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
public record TelemetryData(double speed,
                            double altitude,
                            double latitude,
                            double longitude,
                            double orientation,
                            double batteryLevel,
                            LocalDateTime timestamp) {

} // end of TelemetryData