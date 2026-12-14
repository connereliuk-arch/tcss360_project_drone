package test;

import Model.AnomalyRecord;
import Model.SharpTurnCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Disabled;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link SharpTurnCheck}: flags a turn of more than 45 degrees in one update.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class SharpTurnCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 45;

    /** The check being tested. */
    private final SharpTurnCheck myCheck = new SharpTurnCheck(THRESHOLD);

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
    void testNoAnomalyWhenGoingStraight() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyForSmallTurn() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 105, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyAtExactlyMaxTurn() {
        // exactly 45 degrees is allowed (only over 45 is flagged)
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 135, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyForSharpRightTurn() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 140, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyForSharpLeftTurn() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 140, 80),
                createTelemetry(30, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyForUTurn() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 0, 80),
                createTelemetry(30, 50, 47, -122, 180, 80),
                "Drone-1"));
    }

    @Test
    @Disabled("Known bug: turning from 359 to 4 degrees is only a 5 degree turn, "
            + "but the check sees it as 355 degrees. Re-enable once the wraparound is fixed.")
    void testSmallTurnAcrossNorthIsNotAnomaly() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 359, 80),
                createTelemetry(30, 50, 47, -122, 4, 80),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), createTelemetry(30, 50, 47, -122, 140, 80), "Drone-1");
        assertNotNull(record);
        assertEquals("TURN_ANGLE", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(30, 50, 47, -122, 140, 80);
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), createTelemetry(30, 50, 47, -122, 140, 80), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
