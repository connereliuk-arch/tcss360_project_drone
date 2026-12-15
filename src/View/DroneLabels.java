package View;

import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Holds the telemetry labels for one drone and the panel that displays them.
 * Each instance represents a single "drone card" on the {@link MonitorDashboard}:
 * a bordered panel containing one line each for the drone's ID, speed,
 * altitude, latitude, longitude, battery level, and orientation.
 * <p>
 * All labels start with a "--" placeholder and are updated through the
 * setter methods as new telemetry arrives. Like any Swing component, the
 * labels should only be modified on the Event Dispatch Thread.
 *
 * @author Conner Eliuk
 * @version December 2026
 */
public class DroneLabels {
    /** Bordered panel that lays out all of this drone's labels in one column. */
    private final JPanel myPanel;
    /** Label showing the drone's unique identifier. */
    private final JLabel myDroneIdLabel;
    /** Label showing the drone's current speed. */
    private final JLabel mySpeedLabel;
    /** Label showing the drone's current altitude. */
    private final JLabel myAltitudeLabel;
    /** Label showing the drone's current GPS latitude. */
    private final JLabel myLatitudeLabel;
    /** Label showing the drone's current GPS longitude. */
    private final JLabel myLongitudeLabel;
    /** Label showing the drone's remaining battery percentage. */
    private final JLabel myBatteryLabel;
    /** Label showing the drone's current heading. */
    private final JLabel myOrientationLabel;

    /**
     * Creates a complete set of initialized labels for one drone.
     * Every label displays a "--" placeholder until its setter is called, and
     * all labels are added to a single-column, etched-border panel that can be
     * retrieved with {@link #getPanel()}.
     */
    public DroneLabels() {
        myPanel = new JPanel(new GridLayout(0, 1, 4, 4));
        myPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));

        myDroneIdLabel = createLabel("Drone ID: --", Font.BOLD);
        mySpeedLabel = createLabel("Speed: --", Font.PLAIN);
        myAltitudeLabel = createLabel("Altitude: --", Font.PLAIN);
        myLatitudeLabel = createLabel("Latitude: --", Font.PLAIN);
        myLongitudeLabel = createLabel("Longitude: --", Font.PLAIN);
        myBatteryLabel = createLabel("Battery: --", Font.PLAIN);
        myOrientationLabel = createLabel("Orientation: --", Font.PLAIN);

        myPanel.add(myDroneIdLabel);
        myPanel.add(mySpeedLabel);
        myPanel.add(myAltitudeLabel);
        myPanel.add(myLatitudeLabel);
        myPanel.add(myLongitudeLabel);
        myPanel.add(myBatteryLabel);
        myPanel.add(myOrientationLabel);
    }

    /**
     * Creates a label with the dashboard's standard 14-point Arial font.
     *
     * @param theText  the initial text to display
     * @param theStyle the font style, such as {@link Font#BOLD} or {@link Font#PLAIN}
     * @return a new label using the given text and style
     */
    private JLabel createLabel(final String theText, final int theStyle) {
        JLabel myLabel = new JLabel(theText);
        myLabel.setFont(new Font("Arial", theStyle, 14));
        return myLabel;
    }

    /**
     * Returns the panel that holds this drone's telemetry labels so it can be
     * added to the dashboard's drone information area.
     *
     * @return the panel containing this drone's telemetry labels
     */
    public JPanel getPanel() {
        return myPanel;
    }

    /**
     * Updates the drone ID label.
     *
     * @param theDroneId the drone's unique identifier
     */
    public void setMyDroneIdLabel(final String theDroneId) {
        myDroneIdLabel.setText("Drone ID: " + theDroneId);
    }

    /**
     * Updates the speed label, formatted to two decimal places.
     *
     * @param theSpeed the drone's speed
     */
    public void setMySpeedLabel(final double theSpeed) {
        mySpeedLabel.setText(String.format("Speed: %.2f", theSpeed));
    }

    /**
     * Updates the altitude label, formatted to two decimal places.
     *
     * @param theAltitude the drone's altitude
     */
    public void setMyAltitudeLabel(final double theAltitude) {
        myAltitudeLabel.setText(String.format("Altitude: %.2f", theAltitude));
    }

    /**
     * Updates the latitude label, formatted to two decimal places.
     *
     * @param theLatitude the drone's GPS latitude in degrees
     */
    public void setMyLatitudeLabel(final double theLatitude) {
        myLatitudeLabel.setText(String.format("Latitude: %.2f", theLatitude));
    }

    /**
     * Updates the longitude label, formatted to two decimal places.
     *
     * @param theLongitude the drone's GPS longitude in degrees
     */
    public void setMyLongitudeLabel(final double theLongitude) {
        myLongitudeLabel.setText(String.format("Longitude: %.2f", theLongitude));
    }

    /**
     * Updates the battery label, rounded to a whole-number percentage.
     *
     * @param theBattery the remaining battery charge as a percent (0 - 100)
     */
    public void setMyBatteryLabel(final double theBattery) {
        myBatteryLabel.setText(String.format("Battery: %.0f%%", theBattery));
    }

    /**
     * Updates the orientation label, formatted to two decimal places with a
     * degree sign.
     *
     * @param theOrientation the drone's clockwise heading in degrees, where
     *                       0 is north and 90 is east
     */
    public void setMyOrientationLabel(final double theOrientation) {
        myOrientationLabel.setText(String.format(
                "Orientation: %.2f°", theOrientation));
    }

}
