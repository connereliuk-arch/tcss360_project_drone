package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies when a drone's battery level reaches or falls below
 * a configured minimum threshold.
 * An anomaly is detected when the current battery level crosses the
 * threshold from above, or when no previous telemetry data is available.
 */
public class LowBatteryCheck implements AnomalyCheck {

    /**
     * Minimum permitted battery percentage before triggering an anomaly.
     */
    private final double myLowBatteryThreshold;

    /**
     * Constructs a low battery check with the specified battery threshold.
     *
     * @param theThreshold minimum permitted battery percentage
     */
    public LowBatteryCheck(final double theThreshold) {
        myLowBatteryThreshold = theThreshold;
    }

    /**
     * Checks whether the drone's battery level has reached or fallen below
     * the configured threshold.
     * An anomaly is generated only when the battery crosses the threshold
     * from above, or when previous telemetry data is unavailable.
     *
     * @param thePrevious previous telemetry data for the drone, or
     *                    {@code null} if unavailable
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if a low battery anomaly is detected;
     *         otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious,
                                TelemetryData theCurrent,
                                String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        if (theCurrent.batteryLevel() <= myLowBatteryThreshold && (thePrevious == null
                || thePrevious.batteryLevel() > myLowBatteryThreshold)) {
            final String anomalyType = "LOW_BATTERY";
            final String details = "Battery has depleted below " + myLowBatteryThreshold + "%. Current battery level: "
                    + theCurrent.batteryLevel();

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}