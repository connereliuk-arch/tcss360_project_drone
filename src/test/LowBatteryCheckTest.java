package test;

import Model.AnomalyRecord;
import Model.LowBatteryCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link LowBatteryCheck}: flags the battery the first time it drops to 15% or lower.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class LowBatteryCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 15;

    /** The check being tested. */
    private final LowBatteryCheck myCheck = new LowBatteryCheck(THRESHOLD);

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
    void testNoAnomalyWhenBatteryIsHigh() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 90, 79.5),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyJustAboveThreshold() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 16),
                createTelemetry(30, 50, 47, -122, 90, 15.1),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenBatteryDropsToThreshold() {
        // 15% counts as low (inclusive)
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 15.5),
                createTelemetry(30, 50, 47, -122, 90, 15),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenBatteryDropsBelowThreshold() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 16),
                createTelemetry(30, 50, 47, -122, 90, 14),
                "Drone-1"));
    }

    @Test
    void testOnlyFlagsTheFirstTimeBatteryGoesLow() {
        // already low last update, so it shouldn't be flagged again
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 14),
                createTelemetry(30, 50, 47, -122, 90, 13.5),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenNoPreviousDataAndBatteryLow() {
        assertNotNull(myCheck.detect(
                null,
                createTelemetry(30, 50, 47, -122, 90, 10),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyWhenNoPreviousDataAndBatteryHigh() {
        assertNull(myCheck.detect(
                null,
                createTelemetry(30, 50, 47, -122, 90, 90),
                "Drone-1"));
    }

    @Test
    void testDeadBatteryAfterBeingHigh() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 50),
                createTelemetry(30, 50, 47, -122, 90, 0),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 16), createTelemetry(30, 50, 47, -122, 90, 10), "Drone-1");
        assertNotNull(record);
        assertEquals("LOW_BATTERY", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(30, 50, 47, -122, 90, 10);
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 16), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 16), createTelemetry(30, 50, 47, -122, 90, 10), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
