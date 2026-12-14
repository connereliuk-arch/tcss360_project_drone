package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies caused by unusually large changes in a drone's
 * orientation between consecutive telemetry readings.
 * An anomaly is detected when the absolute difference between the
 * previous and current orientation exceeds the configured threshold.
 */
public class SharpTurnCheck implements AnomalyCheck {

    /**
     * Maximum permitted change in drone orientation, measured in degrees.
     */
    private final double myMaxTurnAngleThreshold;

    /**
     * Constructs a sharp turn check with the specified angle threshold.
     *
     * @param theThreshold maximum permitted orientation change in degrees
     */
    public SharpTurnCheck(final double theThreshold) {
        myMaxTurnAngleThreshold = theThreshold;
    }

    /**
     * Checks whether the change in drone orientation exceeds the configured
     * maximum turn angle threshold.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if the orientation change exceeds
     *         the threshold; otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious,
                                TelemetryData theCurrent,
                                String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        if (Math.abs(theCurrent.orientation() - thePrevious.orientation())
                > myMaxTurnAngleThreshold) {
            final String anomalyType = "TURN_ANGLE";
            final String details = "The drones turn angle has increased too much from "
                    + thePrevious.orientation() + " to " + theCurrent.orientation() + ".";

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}