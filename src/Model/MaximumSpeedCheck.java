package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies when a drone exceeds its maximum permitted speed.
 * An anomaly is detected when the drone's current speed exceeds
 * the configured speed threshold.
 */
public class MaximumSpeedCheck implements AnomalyCheck {

    /**
     * Maximum permitted drone speed, measured in miles per hour.
     */
    private final double myMaxSpeedThreshold;

    /**
     * Constructs a maximum speed check with the specified speed threshold.
     *
     * @param theThreshold maximum permitted speed in miles per hour
     */
    public MaximumSpeedCheck(final double theThreshold) {
        myMaxSpeedThreshold = theThreshold;
    }

    /**
     * Checks whether the drone's current speed exceeds the configured
     * maximum speed threshold.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if the maximum speed is exceeded;
     *         otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious,
                                TelemetryData theCurrent,
                                String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        // Check if speed has changed outside the limit
        if (theCurrent.speed() > myMaxSpeedThreshold) {
            final String anomalyType = "HIGH_SPEED";
            final String details = "Speed is too fast. Current speed: "
                    + theCurrent.speed() + ".";

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}