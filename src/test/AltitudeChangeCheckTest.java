package test;

import Model.AnomalyRecord;
import Model.AltitudeChangeCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AltitudeChangeCheck}: flags an altitude change of 10 m or more in one update, up or down.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class AltitudeChangeCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 10;

    /** The check being tested. */
    private final AltitudeChangeCheck myCheck = new AltitudeChangeCheck(THRESHOLD);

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
    void testNoAnomalyWhenAltitudeStaysTheSame() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyForSmallAltitudeChange() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 53, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyJustUnderThreshold() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 59.9, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyAtThreshold() {
        // a change of exactly 10 m counts (inclusive)
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 60, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyForSuddenDrop() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 35, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyForSuddenClimb() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 65, 47, -122, 90, 80),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), createTelemetry(30, 35, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertEquals("ALTITUDE_CHANGE", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(30, 35, 47, -122, 90, 80);
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 50, 47, -122, 90, 80), createTelemetry(30, 35, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
