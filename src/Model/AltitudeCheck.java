package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies when a drone exceeds its maximum permitted altitude.
 * An anomaly is detected when the drone's current altitude exceeds
 * the configured altitude threshold.
 */
public class AltitudeCheck implements AnomalyCheck {

    /**
     * Maximum permitted drone altitude, measured in meters.
     */
    private final double myMaxAltitudeThreshold;

    /**
     * Constructs an altitude check with the specified maximum altitude.
     *
     * @param theThreshold maximum permitted altitude in meters
     */
    public AltitudeCheck(final double theThreshold) {
        myMaxAltitudeThreshold = theThreshold;
    }

    /**
     * Checks whether the drone's current altitude exceeds the configured
     * maximum altitude threshold.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if the maximum altitude is exceeded;
     *         otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious,
                                TelemetryData theCurrent,
                                String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        if (theCurrent.altitude() > myMaxAltitudeThreshold) {
            final String anomalyType = "DRONE_ALTITUDE";
            final String details = "The drones altitude has exceeded the maximum altitude. Current altitude: "
                    + theCurrent.altitude();

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}