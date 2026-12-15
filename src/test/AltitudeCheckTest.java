package test;

import Model.AnomalyRecord;
import Model.AltitudeCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AltitudeCheck}: flags a drone flying higher than 120 m.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class AltitudeCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 120;

    /** The check being tested. */
    private final AltitudeCheck myCheck = new AltitudeCheck(THRESHOLD);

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
    void testNoAnomalyAtNormalAltitude() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(30, 60, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyAtExactlyMaxAltitude() {
        // exactly 120 m is allowed (only over 120 is flagged)
        assertNull(myCheck.detect(
                createTelemetry(30, 115, 47, -122, 90, 80),
                createTelemetry(30, 120, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyJustOverMaxAltitude() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 115, 47, -122, 90, 80),
                createTelemetry(30, 120.1, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenWayTooHigh() {
        assertNotNull(myCheck.detect(
                createTelemetry(30, 115, 47, -122, 90, 80),
                createTelemetry(30, 200, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testOnlyCurrentAltitudeMatters() {
        // was too high before, but came back down, so no anomaly now
        assertNull(myCheck.detect(
                createTelemetry(30, 200, 47, -122, 90, 80),
                createTelemetry(30, 100, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyOnTheGround() {
        assertNull(myCheck.detect(
                createTelemetry(0, 0, 47, -122, 90, 80),
                createTelemetry(0, 0, 47, -122, 90, 80),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 115, 47, -122, 90, 80), createTelemetry(30, 130, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertEquals("DRONE_ALTITUDE", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(30, 130, 47, -122, 90, 80);
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 115, 47, -122, 90, 80), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(30, 115, 47, -122, 90, 80), createTelemetry(30, 130, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
