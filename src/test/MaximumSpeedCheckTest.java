package test;

import Model.AnomalyRecord;
import Model.MaximumSpeedCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link MaximumSpeedCheck}: flags a drone going faster than 60 mph.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class MaximumSpeedCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 60;

    /** The check being tested. */
    private final MaximumSpeedCheck myCheck = new MaximumSpeedCheck(THRESHOLD);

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
    void testNoAnomalyAtNormalSpeed() {
        assertNull(myCheck.detect(
                createTelemetry(30, 50, 47, -122, 90, 80),
                createTelemetry(35, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyAtExactlyMaxSpeed() {
        // exactly 60 mph is allowed (only over 60 is flagged)
        assertNull(myCheck.detect(
                createTelemetry(55, 50, 47, -122, 90, 80),
                createTelemetry(60, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyJustOverMaxSpeed() {
        assertNotNull(myCheck.detect(
                createTelemetry(55, 50, 47, -122, 90, 80),
                createTelemetry(60.1, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testAnomalyWhenWayTooFast() {
        assertNotNull(myCheck.detect(
                createTelemetry(55, 50, 47, -122, 90, 80),
                createTelemetry(90, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testOnlyCurrentSpeedMatters() {
        // was too fast before, but slowed down, so no anomaly now
        assertNull(myCheck.detect(
                createTelemetry(90, 50, 47, -122, 90, 80),
                createTelemetry(50, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    @Test
    void testNoAnomalyWhenStopped() {
        assertNull(myCheck.detect(
                createTelemetry(0, 50, 47, -122, 90, 80),
                createTelemetry(0, 50, 47, -122, 90, 80),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(createTelemetry(55, 50, 47, -122, 90, 80), createTelemetry(65, 50, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertEquals("HIGH_SPEED", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = createTelemetry(65, 50, 47, -122, 90, 80);
        AnomalyRecord record = myCheck.detect(createTelemetry(55, 50, 47, -122, 90, 80), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(createTelemetry(55, 50, 47, -122, 90, 80), createTelemetry(65, 50, 47, -122, 90, 80), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
