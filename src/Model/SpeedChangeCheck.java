package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies caused by sudden changes in a drone's speed.
 * An anomaly is detected when the absolute difference between consecutive
 * speed readings meets or exceeds the configured threshold.
 */
public class SpeedChangeCheck implements AnomalyCheck {

    /**
     * Maximum permitted change in drone speed, measured in miles per hour.
     */
    private final double myMaxSpeedChangeThreshold;

    /**
     * Constructs a speed change check with the specified threshold.
     *
     * @param theThreshold maximum permitted speed change in miles per hour
     */
    public SpeedChangeCheck(final double theThreshold) {
        myMaxSpeedChangeThreshold = theThreshold;
    }

    /**
     * Checks whether the difference between the previous and current
     * speed readings meets or exceeds the configured threshold.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if the speed change meets or exceeds
     *         the threshold; otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious,
                                TelemetryData theCurrent,
                                String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        if (Math.abs(thePrevious.speed() - theCurrent.speed())
                >= myMaxSpeedChangeThreshold) {
            final String anomalyType = "SPEED_CHANGE";
            final String details = "Speed has changed too fast from "
                    + thePrevious.speed() + " to " + theCurrent.speed() + ".";

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}