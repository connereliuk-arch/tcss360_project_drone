package Controller;
import Model.*;
import View.*;

import java.sql.SQLException;
import java.util.*;

/**
 * Main class that will actually run the loop.
 * @author Imran Ahmed
 */
public class DroneMonitorApp implements Runnable{
    private volatile boolean paused = false;
    private volatile boolean running = true;
    private final Object lock = new Object();

    private static final int DELAY = 1000;
    // UI instance
    private final MonitorDashboard myDash;
    // List of the actual drones that are being simulated
    private final List<Drone> myDrones;
    // List of the drones from the previous iteration for comparison
    private List<Drone> myOldDrones;
    private final Map<String, TelemetryData> myDroneDataMap;
    private final Random myRand;
    private final TelemetryGenerator myTeleGen;
    private final List<AnomalyCheck> myChecks;
    private final AnomalyRepository myRepo;


    public DroneMonitorApp(
                           final MonitorDashboard theDash,
                           final List<Drone> theDrones,
                           final Random theRand,
                           final TelemetryGenerator theTeleGen,
                           final List<AnomalyCheck> theChecks,
                           final AnomalyRepository theRepo) {
        this.myDash = theDash;
        this.myDrones = theDrones;
        this.myRand = theRand;
        this.myTeleGen = theTeleGen;
        this.myChecks = theChecks;
        this.myRepo = theRepo;


        // myOldDrones starts as a copy of myDrones
        this.myOldDrones = copyOfDrones(this.myDrones);

        // Initialize myDroneDataMap with myDrones
        this.myDroneDataMap = new HashMap<>();
        for (Drone drone : myDrones) {
            myDroneDataMap.put(drone.getDroneId(), drone.getData());
        }
    }


    @Override
    public void run() {
        myDash.display();
        myDash.updateDroneTelemetry(myDroneDataMap);
        while (running) {

            // The synchronized block is only for the pause waiting loop.
            synchronized (lock) {
                while (running && paused) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        running = false;
                        break;
                    }
                }
                if (!running) {
                    break;
                }
            }

            // Actual work
            // Initialize list of anomalies that will be sent to myDash.
            List<AnomalyRecord> anomalies = new ArrayList<>();
            // Iterate through list of myDrones.
            for (int i = 0; i < myDrones.size(); i++) {

                Drone drone = myDrones.get(i);
                Drone oldDrone = myOldDrones.get(i);

                TelemetryData newData = updateDrone(drone, myTeleGen, myRand);
                // Replace the data corresponding to the droneID in myDroneDataMap
                // This should also add any new drones to the map
                myDroneDataMap.put(drone.getDroneId(), newData);
                // Check for anomalies
                List<AnomalyRecord> anomaliesForThisDrone = new ArrayList<>();
                for (AnomalyCheck check : myChecks) {

                    AnomalyRecord record = check.detect(oldDrone.getData(), newData, drone.getDroneId());
                    if (record != null) {
                        anomaliesForThisDrone.add(record);
                    }
                }
                anomalies.addAll(anomaliesForThisDrone);
            }


            // Have myDash show the new anomalies if there are any.
            if (!anomalies.isEmpty()) {
                myDash.refreshAnomalyLog(anomalies);
            }
            for (AnomalyRecord anomaly : anomalies) {
                try {
                    myRepo.saveAnomaly(anomaly);
                } catch (SQLException e) {
                    running = false;
                    throw new RuntimeException(e);
                }
            }


            // Give myDash the new data
            myDash.updateDroneTelemetry(myDroneDataMap);
            // Update myOldDrones for it to be used in the next iteration of the loop
           myOldDrones = copyOfDrones(myDrones);

            // This is just here to display the changes as text until the map functions
//            System.out.println(myDroneDataMap);
//            System.out.println("running is" + running);
//            System.out.println("paused is" + paused);


            // Delay between iterations
            synchronized (lock) {
                if (running && !paused) {
                    try {
                        lock.wait(DELAY);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        running = false;
                        break;
                    }
                }

            }
        }
    }


    /**
     * Pauses app loop.
     */
    protected void pause() {
        paused = true;
    }

    /**
     * Resumes app loop after it has been paused.
     */
    protected void resume() {
        if (!paused) {
            synchronized (lock) {
                paused = false;
                lock.notifyAll();
            }
        }
    }

    protected void stop() {
        if (running) {
            synchronized (lock) {
                running = false;
                paused = false;
                lock.notifyAll();
            }
        }
    }

    /**
     * Updates the given {@link Drone}.
     * @return {@link TelemetryData} that has the new data and also possible GPS spoofing.
     */
    static public TelemetryData updateDrone(final Drone theDrone, final TelemetryGenerator theTeleGen, final Random theRandom) {
        TelemetryData oldData = theDrone.getData();
        TelemetryData newData = theTeleGen.generateTelemetry(oldData);
        theDrone.updateTelemetry(newData);
        // Random chance for GPS spoofing
        final int gpsChance = theRandom.nextInt(99) + 1;
        newData = theTeleGen.gpsSpoofer(newData, gpsChance);
        return newData;

    }

    /**
     * Helper method for getting a copy of a {@link Drone} list.
     * Makes use of {@link Drone}'s shallow copy constructor. Since the only object that would share reference is a record
     * we don't need to worry about the shared reference causing issues.
     * @param theDrones The list of drones to copy.
     * @return The copied list of {@link Drone}s
     */
    private static List<Drone> copyOfDrones(final List<Drone> theDrones) {
        List<Drone> toReturn = new ArrayList<>();
        for (Drone drone : theDrones) {
            toReturn.add(new Drone(drone));
        }
        return toReturn;
    }

}
