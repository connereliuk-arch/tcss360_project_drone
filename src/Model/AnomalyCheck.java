package Model;

/**
 * Defines a contract for detecting anomalies in drone telemetry data.
 * Implementations provide specific detection logic for different types
 * of telemetry anomalies.
 */
public interface AnomalyCheck {

    /**
     * Evaluates drone telemetry data to determine whether an anomaly
     * has occurred.
     *
     * @param thePrevious previous telemetry data for the drone
     * @param theCurrent current telemetry data for the drone
     * @param theDroneId unique identifier of the drone being monitored
     * @return an {@code AnomalyRecord} describing the detected anomaly,
     *         or {@code null} if no anomaly is detected
     */
    AnomalyRecord detect(final TelemetryData thePrevious,
                         final TelemetryData theCurrent,
                         final String theDroneId);
}