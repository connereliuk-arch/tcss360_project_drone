package Model;

import java.time.LocalDateTime;

/**
 * Detects anomalies caused by sudden changes in a drone's altitude.
 * An anomaly is detected when the absolute difference between the
 * previous and current altitude meets or exceeds the configured threshold.
 */
public class AltitudeChangeCheck implements AnomalyCheck {

    /**
     * Maximum permitted altitude change, measured in meters.
     */
    public final double myMaxAltitudeChangeThreshold;

    /**
     * Constructs an altitude change check with the specified threshold.
     *
     * @param theThreshold maximum permitted altitude change in meters
     */
    public AltitudeChangeCheck(final double theThreshold) {
        myMaxAltitudeChangeThreshold = theThreshold;
    }

    /**
     * Checks whether a drone's altitude has changed by an amount that
     * meets or exceeds the configured threshold.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} if an altitude change anomaly is
     *         detected; otherwise, {@code null}
     */
    @Override
    public AnomalyRecord detect(TelemetryData thePrevious, TelemetryData theCurrent, String theDroneId) {
        final LocalDateTime timestamp = LocalDateTime.now();
        AnomalyRecord record = null;

        if (Math.abs(thePrevious.altitude() - theCurrent.altitude()) >= myMaxAltitudeChangeThreshold) {
            final String anomalyType = "ALTITUDE_CHANGE";
            final String details = "Altitude level has moved too fast from "
                    + thePrevious.altitude() + " to " + theCurrent.altitude() + ".";

            record = new AnomalyRecord(theDroneId, theCurrent, timestamp, anomalyType, details);
        }

        return record;
    }
}
