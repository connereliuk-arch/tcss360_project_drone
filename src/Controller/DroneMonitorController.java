package Controller;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.sql.SQLException;
import java.util.*;

import Model.*;
import View.*;

import javax.swing.*;

/**
 * Controller class that will be used in {@link DroneMonitorApp}.
 *
 * @author Imran Ahmed
 * @version Autumn 2026
 * */
public class DroneMonitorController implements PropertyChangeListener {

    /**
     * Lower battery percent limit
     */
    private static final double LOW_BATTERY_THRESHOLD = 15;

    /**
     * Max altitude change in meters
     */
    public static final double MAX_ALTITUDE_CHANGE = 10;

    /**
     * Highest a drone can fly in meters
     */
    private static final double MAX_ALTITUDE = 120;


    /**
     * Max turn angle in degrees
     */
    private static final double MAX_TURN_ANGLE = 45;

    /**
     * Max speed change in mph
     */
    private static final double MAX_SPEED_CHANGE = 20;

    /**
     * The max speed a drone can travel in mph
     */
    private static final double MAX_SPEED = 60;

    /**
     * The max distance a drone can travel between intervals in meters
     */
    public static final double MAX_GPS_THRESHOLD = 50;

    private final DroneMonitorApp myApp;

    public DroneMonitorController() {
        // Initialize all the stuff that we will be using
        MonitorDashboard DashBoard = new MonitorDashboard();
        // Initializing drones list as 3 drones
        List<Drone> drones = new ArrayList<>(List.of(
                new Drone[]{
                        new Drone("Drone 1"),
                        new Drone("Drone 2"),
                        new Drone("Drone 3")
                }));
        // oldDrones exists to get previous data after drone update for comparison in anomaly detection.

        // Initialize random to be used for random change and value generation
        Random random = new Random();
        // Initialize Telemetry Generator and Anomaly Detector
        TelemetryGenerator TeleGen = new TelemetryGenerator(random);
        List<AnomalyCheck> checks = new ArrayList<>();
        checks.add(new GpsChangeCheck(MAX_GPS_THRESHOLD));
        checks.add(new MaximumSpeedCheck(MAX_SPEED));
        checks.add(new LowBatteryCheck(LOW_BATTERY_THRESHOLD));
        checks.add(new SharpTurnCheck(MAX_TURN_ANGLE));
        checks.add(new SpeedChangeCheck(MAX_SPEED_CHANGE));
        checks.add(new AltitudeCheck(MAX_ALTITUDE));
        checks.add(new AltitudeChangeCheck(MAX_ALTITUDE_CHANGE));

        AnomalyRepository AnomRepo = new AnomalyRepository("jdbc:sqlite:drone_monitor.db");
        try {
            AnomRepo.initializeDatabase();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        myApp = new DroneMonitorApp(
                DashBoard,
                drones,
                random,
                TeleGen,
                checks,
                AnomRepo
        );
        DashBoard.display();


        DashBoard.addPropertyChangeListener(this);
    }

    public void startSimulation() {
        Thread loopThread = new Thread(myApp, "DroneSimThread");
        loopThread.start();


    }

    /**
     * Main method that runs the whole thing.
     * Currently, this initializes all classes and whatnot then starts a loop for the display.
     *
     */
    static void main() {
        SwingUtilities.invokeLater(() -> {
            DroneMonitorController controller = new DroneMonitorController();
            try {
                controller.startSimulation();
            } catch (Exception e) {
                throw new RuntimeException(e);
            } finally {
                controller.myApp.stop();
            }
        });
    }



    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (evt.getPropertyName().equals("PausePlay")) {
            if ((boolean) evt.getNewValue()) {
                myApp.pause();
            } else {
                myApp.resume();
            }
        }
    }
}
