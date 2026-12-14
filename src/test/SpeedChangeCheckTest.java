package test;

import Model.AnomalyRecord;
import Model.SpeedChangeCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SpeedChangeCheck}: flags a speed change of 20 mph or more in one update, speeding up or slowing down.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class SpeedChangeCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 20;

    /** The check being tested. */
    private final SpeedChangeCheck myCheck = new SpeedChangeCheck(THRESHOLD);

    /*
     * Helper method to create telemetry data.
     * Parameter order:
     * speed, altitude, latitude, longitude, orientation, batteryLevel
     */
    private TelemetryData createTelemetry(
            final double theSpeed,
            final double theAltitude,
            final double theLatitude,
            final double theLongitude,
            final double theOrientation,
            final double theBattery) {

        return new TelemetryData(
                theSpeed,
                theAltitude,
                theLatitude,
                theLongitude,
                theOrientation,
                theBattery,
                LocalDateTime.now()
        );
    }

    // ------------------------------------------
    // detect()
    // ------------------------------------------

    @Test
    void testNoAnomalyWhenSpeedStaysTheSame() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyForSmallSpeedChange() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(35, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyJustUnderThreshold() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(49.9, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyAtThreshold() {
        // a change of exactly 20 mph counts (inclusive)
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(50, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenSpeedingUpFast() {
        assertNotNull(myCheck.detect(
                createTelemetry(10, 50, 47, -122, 90, 80),
                createTelemetry(45, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenSlowingDownFast() {
        assertNotNull(myCheck.detect(
                createTelemetry(45, 50, 47, -122, 90, 80),
                createTelemetry(10, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(10, 50, 47, -122, 90, 80), createTelemetry(45, 50, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertEquals("SPEED_CHANGE", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(45, 50, 47, -122, 90, 80);
        AnomalyRecord record = myCheck.detect(createTelemetry(10, 50, 47, -122, 90, 80), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(10, 50, 47, -122, 90, 80), createTelemetry(45, 50, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
