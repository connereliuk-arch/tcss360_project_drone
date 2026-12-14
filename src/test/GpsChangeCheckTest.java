package test;

import Model.AnomalyRecord;
import Model.GpsChangeCheck;
import Model.TelemetryData;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link GpsChangeCheck}: flags the drone's position jumping more than 50 m in one update (possible GPS spoofing).
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
class GpsChangeCheckTest {

    /** Threshold used for these tests. */
    private static final double THRESHOLD = 50;

    /** The check being tested. */
    private final GpsChangeCheck myCheck = new GpsChangeCheck(THRESHOLD);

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

    /** About how many meters are in one degree of latitude. */
    private static final double METERS_PER_DEGREE = 111_320.0;

    /** Starting latitude for these tests (UW Tacoma). */
    private static final double START_LAT = 47.2454;

    /** Starting longitude for these tests (UW Tacoma). */
    private static final double START_LON = -122.4385;

    /*
     * Helper method that makes telemetry moved the given number of meters
     * north (positive) or south (negative) from the start spot.
     */
    private TelemetryData movedNorth(final double theMeters) {
        return createTelemetry(30, 50, START_LAT + theMeters / METERS_PER_DEGREE,
                START_LON, 0, 80);
    }

    /*
     * Helper method that makes telemetry moved the given number of meters
     * east (positive) or west (negative) from the start spot.
     */
    private TelemetryData movedEast(final double theMeters) {
        final double metersPerLonDegree =
                METERS_PER_DEGREE * Math.cos(Math.toRadians(START_LAT));
        return createTelemetry(30, 50, START_LAT,
                START_LON + theMeters / metersPerLonDegree, 90, 80);
    }

    // ------------------------------------------
    // detect()
    // ------------------------------------------

    @Test
    void testNoAnomalyWhenNotMoving() {
        assertNull(myCheck.detect(movedNorth(0), movedNorth(0), "Drone-1"));
    }

    @Test
    void testNoAnomalyForNormalMovement() {
        // about 22 m is how far a drone at 50 mph goes in one update
        assertNull(myCheck.detect(movedNorth(0), movedNorth(22), "Drone-1"));
    }

    @Test
    void testNoAnomalyJustUnderThreshold() {
        assertNull(myCheck.detect(movedNorth(0), movedNorth(49), "Drone-1"));
    }

    @Test
    void testAnomalyJustOverThreshold() {
        assertNotNull(myCheck.detect(movedNorth(0), movedNorth(51), "Drone-1"));
    }

    @Test
    void testAnomalyForBigJumpNorth() {
        assertNotNull(myCheck.detect(movedNorth(0), movedNorth(100), "Drone-1"));
    }

    @Test
    void testAnomalyForBigJumpSouth() {
        assertNotNull(myCheck.detect(movedNorth(0), movedNorth(-100), "Drone-1"));
    }

    @Test
    void testAnomalyForBigJumpEast() {
        assertNotNull(myCheck.detect(movedEast(0), movedEast(100), "Drone-1"));
    }

    @Test
    void testAnomalyForBigJumpWest() {
        assertNotNull(myCheck.detect(movedEast(0), movedEast(-100), "Drone-1"));
    }

    @Test
    void testNoAnomalyForSmallMoveEast() {
        assertNull(myCheck.detect(movedEast(0), movedEast(30), "Drone-1"));
    }

    @Test
    void testOtherValuesDoNotMatter() {
        // big speed/altitude/turn changes but same spot, so no GPS anomaly
        assertNull(myCheck.detect(
                createTelemetry(0, 20, START_LAT, START_LON, 0, 100),
                createTelemetry(90, 200, START_LAT, START_LON, 180, 5),
                "Drone-1"));
    }

    // ------------------------------------------
    // Record contents
    // ------------------------------------------

    @Test
    void testRecordHasCorrectType() {
        AnomalyRecord record = myCheck.detect(movedNorth(0), movedNorth(100), "Drone-1");
        assertNotNull(record);
        assertEquals("GPS_CHANGE", record.myAnomalyType());
    }

    @Test
    void testRecordHasDroneIdAndCurrentData() {
        TelemetryData current = movedNorth(100);
        AnomalyRecord record = myCheck.detect(movedNorth(0), current, "Drone-7");
        assertNotNull(record);
        assertEquals("Drone-7", record.myDroneId());
        assertSame(current, record.myData());
    }

    @Test
    void testRecordHasTimestampAndDetails() {
        AnomalyRecord record = myCheck.detect(movedNorth(0), movedNorth(100), "Drone-1");
        assertNotNull(record);
        assertNotNull(record.myTimestamp());
        assertNotNull(record.myDetails());
        assertFalse(record.myDetails().isEmpty());
    }
}
