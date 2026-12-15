package View;

import Model.AnomalyRecord;
import Model.TelemetryData;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Polygon;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.awt.GridLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.regex.Pattern;
import java.util.regex.Matcher;
import java.math.BigDecimal;
import java.math.RoundingMode;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JTextArea;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.TableRowSorter;
import javax.swing.table.TableCellRenderer;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/**
 * The main window of the drone monitoring application.
 * <p>
 * The dashboard has four areas:
 * <ul>
 *   <li>a title header;</li>
 *   <li>a "Recent Anomaly Notifications" list showing the anomalies raised
 *       for the current telemetry frame;</li>
 *   <li>a "Map View" tab with a live OpenStreetMap display of every drone
 *       (colored by altitude and rotated to its heading) beside a scrollable
 *       list of {@link DroneLabels} telemetry cards; and</li>
 *   <li>an "Anomaly Log" tab with a searchable table of recent anomalies.</li>
 * </ul>
 * A popup menu lets the user pause or resume monitoring, center the map on a
 * chosen drone, or exit the application.
 * <p>
 * The public update methods ({@link #updateDroneTelemetry(Map)},
 * {@link #displayAnomaly(AnomalyRecord)} and {@link #refreshAnomalyLog(List)})
 * are safe to call from any thread; the work is marshalled onto the Swing
 * Event Dispatch Thread. While monitoring is paused, incoming data is held
 * and applied when monitoring resumes. Pausing also fires a
 * {@code "PausePlay"} property change so a controller can react to it.
 *
 * @author Conner Eliuk
 * @version December 2026
 */
public class MonitorDashboard extends JFrame {

    // Dashboard components

    /** Root panel that holds the header and the bottom content area. */
    private JPanel myMainPanel;
    /** Titled panel wrapping the live map. */
    private JPanel myMapPanel;
    /** Titled panel wrapping the scrollable drone telemetry cards. */
    private JPanel myDroneInfoPanel;
    /** Panel that stacks one {@link DroneLabels} card per drone. */
    private JPanel myDroneCardsPanel;
    /** Titled panel wrapping the scrollable recent-anomaly notifications. */
    private JPanel myAnomalyNotificationPanel;
    /** Vertical list that holds the individual anomaly notification labels. */
    private JPanel myAnomalyNotificationsList;
    /** Content of the "Map View" tab: the map beside the drone cards. */
    private JPanel myMapViewPanel;
    /** Content of the "Anomaly Log" tab: the search field and anomaly table. */
    private JPanel myAnomalyLogPanel;
    /** Swing-based OpenStreetMap viewer that plots the drones. */
    private OsmMapPanel myOsmMapPanel;

    /** Telemetry card for each known drone, keyed by drone ID, in arrival order. */
    private final Map<String, DroneLabels> myDroneLabelMap = new LinkedHashMap<>();
    /** Plays an audible alert whenever an anomaly notification is shown. */
    private final SoundNotification mySoundNotification = new SoundNotification();

    /** Tabbed pane switching between the map view and the anomaly log. */
    private JTabbedPane myTabbedPane;
    /** Table listing the retained anomalies. */
    private JTable myAnomalyTable;
    /** Non-editable data model backing the anomaly table. */
    private DefaultTableModel myAnomalyTableModel;
    /** Sorter/filter that lets the anomaly table be sorted and searched. */
    private TableRowSorter<DefaultTableModel> myAnomalyTableSorter;
    /** Text field whose contents filter the rows of the anomaly table. */
    private JTextField myAnomalySearchField;
    /** Formats anomaly timestamps as {@code yyyy-MM-dd HH:mm:ss}. */
    private final DateTimeFormatter myAnomalyTimeFormatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Most anomalies kept in memory / shown in the log table (full history is in the database). */
    private static final int MAX_RETAINED_ANOMALIES = 500;
    /** Most notification labels shown in the "Recent Anomaly Notifications" panel. */
    private static final int MAX_NOTIFICATIONS = 10;

    /** Bounded, oldest-first history of anomalies shown by the dashboard. */
    private final java.util.LinkedHashSet<AnomalyRecord> myAnomalyRecords =
            new java.util.LinkedHashSet<>();
    /** Placeholder shown while there are no notifications. */
    private JLabel myEmptyNotificationLabel;
    /** Reused for measuring wrapped row heights instead of allocating one per row. */
    private final JTextArea myRowHeightMeasurer = new JTextArea();

    /** Button that opens the dashboard menu. */
    private JButton myMenuButton;
    /** Popup menu with the pause/resume, select drone, and exit options. */
    private JPopupMenu myMenu;

    /**
     * Whether the user has paused monitoring. Exposed through
     * {@link #isMonitoringPaused()} so the monitoring loop can pause/resume.
     */
    private volatile boolean myMonitoringPaused;
    /** Latest telemetry received while paused, applied when monitoring resumes. */
    private volatile Map<String, TelemetryData> myPendingTelemetry;
    /** Anomalies received while paused, applied when monitoring resumes. */
    private final List<AnomalyRecord> myPendingAnomalies = new ArrayList<>();
    /** Guards {@link #myPendingAnomalies}, which is touched from several threads. */
    private final Object myPendingUpdatesLock = new Object();
    /** Last telemetry snapshot applied; a change marks the start of a new frame. */
    private Map<String, TelemetryData> myLastFrameTelemetry;
    /** True when the notifications shown belong to the frame not yet advanced past. */
    private boolean myNotificationsCurrent;

    /**
     * Creates the drone monitoring dashboard with monitoring running (not
     * paused) and all components built. The window is not shown until
     * {@link #display()} is called.
     */
    public MonitorDashboard() {
        myMonitoringPaused = false;
        initializeDashboard();
    }

    /**
     * Initializes the dashboard window (title, size, close behavior, layout)
     * and builds each of its components.
     */
    private void initializeDashboard() {
        setTitle("Drone Monitoring Dashboard");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setMinimumSize(new Dimension(850, 600));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        myMainPanel = new JPanel(new BorderLayout(10, 10));
        myMainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        add(myMainPanel, BorderLayout.CENTER);

        createHeader();
        createMainDisplay();
        createAnomalyNotification();
        createBottomTabs();
        createMenu();
    }

    /**
     * Creates the dashboard title banner and adds it to the top of the window.
     */
    private void createHeader() {
        JLabel myTitleLabel = new JLabel(
                "DRONE MONITORING DASHBOARD",
                SwingConstants.CENTER);

        myTitleLabel.setFont(new Font("Arial", Font.BOLD, 22));
        myTitleLabel.setOpaque(true);
        myTitleLabel.setBackground(new Color(40, 55, 75));
        myTitleLabel.setForeground(Color.WHITE);
        myTitleLabel.setBorder(
                BorderFactory.createEmptyBorder(15, 10, 15, 10));

        myMainPanel.add(myTitleLabel, BorderLayout.NORTH);
    }

    /**
     * Creates the live map panel and the scrollable drone information panel.
     * The panels are placed into the Map View tab by {@link #createBottomTabs()}.
     */
    private void createMainDisplay() {
        // OpenStreetMap is rendered directly inside Swing; no browser is required.
        myMapPanel = new JPanel(new BorderLayout());
        myMapPanel.setBorder(BorderFactory.createTitledBorder("Live Drone Map"));
        myOsmMapPanel = new OsmMapPanel();
        myMapPanel.add(myOsmMapPanel, BorderLayout.CENTER);

        // Scrollable grid containing one telemetry card for every drone.
        myDroneInfoPanel = new JPanel(new BorderLayout());
        myDroneInfoPanel.setBorder(
                BorderFactory.createTitledBorder("Drone Information"));

        myDroneCardsPanel = new JPanel(new GridLayout(0, 1, 6, 6));
        myDroneCardsPanel.add(new JLabel(
                "Waiting for drone telemetry...", SwingConstants.CENTER));

        JScrollPane myDroneScrollPane = new JScrollPane(myDroneCardsPanel);
        myDroneScrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        myDroneInfoPanel.add(myDroneScrollPane, BorderLayout.CENTER);
    }

    /**
     * Creates the scrollable "Recent Anomaly Notifications" area, which can show
     * several simultaneous notifications and starts with an empty placeholder.
     */
    private void createAnomalyNotification() {
        myAnomalyNotificationPanel = new JPanel(new BorderLayout());
        myAnomalyNotificationPanel.setBorder(
                BorderFactory.createTitledBorder("Recent Anomaly Notifications"));

        myAnomalyNotificationsList = new JPanel();
        myAnomalyNotificationsList.setLayout(
                new javax.swing.BoxLayout(myAnomalyNotificationsList,
                        javax.swing.BoxLayout.Y_AXIS));
        myEmptyNotificationLabel = new JLabel("No recent anomalies");
        myEmptyNotificationLabel.setBorder(
                BorderFactory.createEmptyBorder(4, 6, 4, 6));
        myAnomalyNotificationsList.add(myEmptyNotificationLabel);

        JScrollPane myNotificationScrollPane =
                new JScrollPane(myAnomalyNotificationsList);
        myNotificationScrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        myAnomalyNotificationPanel.add(
                myNotificationScrollPane, BorderLayout.CENTER);
        myAnomalyNotificationPanel.setPreferredSize(new Dimension(0, 115));
    }

    /**
     * Creates the Map View and Anomaly Log tabs, including the searchable
     * anomaly table, and places them with the notification panel and the menu
     * button in the center of the window.
     */
    private void createBottomTabs() {
        myTabbedPane = new JTabbedPane(
                SwingConstants.TOP,
                JTabbedPane.WRAP_TAB_LAYOUT);

        // Map View tab: show the live map and scrollable drone cards side by side.
        myMapViewPanel = new JPanel(new GridBagLayout());
        GridBagConstraints myMapConstraints = new GridBagConstraints();
        myMapConstraints.fill = GridBagConstraints.BOTH;
        myMapConstraints.insets = new Insets(5, 5, 5, 5);
        myMapConstraints.gridy = 0;
        myMapConstraints.weighty = 1.0;

        myMapConstraints.gridx = 0;
        myMapConstraints.weightx = 0.68;
        myMapViewPanel.add(myMapPanel, myMapConstraints);

        myMapConstraints.gridx = 1;
        myMapConstraints.weightx = 0.32;
        myMapViewPanel.add(myDroneInfoPanel, myMapConstraints);

        // Anomaly Log tab.
        myAnomalyLogPanel = new JPanel(new BorderLayout());

        String[] myColumnNames = {
                "Drone ID",
                "Timestamp",
                "Anomaly Type",
                "Details"
        };

        myAnomalyTableModel = new DefaultTableModel(
                myColumnNames, 0) {
            @Override
            public boolean isCellEditable(
                    final int theRow,
                    final int theColumn) {
                return false;
            }
        };

        myAnomalyTable = new JTable(myAnomalyTableModel);
        myAnomalyTable.setFillsViewportHeight(true);
        // Keep column widths at their preferred sizes so wide data can be
        // viewed by scrolling horizontally instead of being compressed.
        myAnomalyTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        myAnomalyTable.getColumnModel().getColumn(0).setPreferredWidth(110);
        myAnomalyTable.getColumnModel().getColumn(1).setPreferredWidth(190);
        myAnomalyTable.getColumnModel().getColumn(2).setPreferredWidth(180);
        myAnomalyTable.getColumnModel().getColumn(3).setPreferredWidth(500);
        // Render the full details text on multiple lines instead of truncating it.
        myAnomalyTable.getColumnModel().getColumn(3).setCellRenderer(
                new AnomalyDetailsRenderer());
        myAnomalyTable.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(final java.awt.event.ComponentEvent theEvent) {
                updateAnomalyRowHeights();
            }
        });
        myAnomalyTableSorter = new TableRowSorter<>(myAnomalyTableModel);
        myAnomalyTable.setRowSorter(myAnomalyTableSorter);

        JPanel mySearchPanel = new JPanel(new BorderLayout(8, 4));
        mySearchPanel.add(new JLabel("Search anomalies:"), BorderLayout.WEST);
        myAnomalySearchField = new JTextField();
        myAnomalySearchField.setToolTipText(
                "Filter by drone ID, timestamp, anomaly type, or details");
        myAnomalySearchField.getDocument().addDocumentListener(
                new DocumentListener() {
                    private void applySearch() {
                        String myQuery = myAnomalySearchField.getText().trim();
                        if (myQuery.isEmpty()) {
                            myAnomalyTableSorter.setRowFilter(null);
                        } else {
                            myAnomalyTableSorter.setRowFilter(
                                    RowFilter.regexFilter(
                                            "(?i)" + Pattern.quote(myQuery)));
                        }
                    }

                    @Override
                    public void insertUpdate(final DocumentEvent theEvent) {
                        applySearch();
                    }

                    @Override
                    public void removeUpdate(final DocumentEvent theEvent) {
                        applySearch();
                    }

                    @Override
                    public void changedUpdate(final DocumentEvent theEvent) {
                        applySearch();
                    }
                });
        mySearchPanel.add(myAnomalySearchField, BorderLayout.CENTER);
        mySearchPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        myAnomalyLogPanel.add(mySearchPanel, BorderLayout.NORTH);
        JScrollPane myAnomalyTableScrollPane = new JScrollPane(myAnomalyTable);
        myAnomalyTableScrollPane.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        myAnomalyTableScrollPane.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        myAnomalyLogPanel.add(
                myAnomalyTableScrollPane, BorderLayout.CENTER);

        myTabbedPane.addTab("Map View", myMapViewPanel);
        myTabbedPane.addTab("Anomaly Log", myAnomalyLogPanel);

        // Place the tabs and menu button together.
        JPanel myBottomPanel = new JPanel(new BorderLayout(5, 5));
        JPanel myBottomContentPanel = new JPanel(new BorderLayout(5, 5));
        myBottomContentPanel.add(myAnomalyNotificationPanel, BorderLayout.NORTH);
        myBottomContentPanel.add(myTabbedPane, BorderLayout.CENTER);
        myBottomPanel.add(myBottomContentPanel, BorderLayout.CENTER);

        myMenuButton = new JButton("Menu \u2630");
        myMenuButton.setFocusable(false);
        myBottomPanel.add(myMenuButton, BorderLayout.EAST);

        myMainPanel.add(myBottomPanel, BorderLayout.CENTER);
    }

    /**
     * Creates the popup menu and wires its actions: pause/resume monitoring,
     * select a drone to center on the map, and exit (with confirmation).
     * Toggling pause fires a {@code "PausePlay"} property change.
     */
    private void createMenu() {
        myMenu = new JPopupMenu();

        JMenuItem myPauseItem = new JMenuItem("Pause Monitoring");
        JMenuItem mySelectDroneItem = new JMenuItem("Select Drone");
        JMenuItem myExitItem = new JMenuItem("Exit");

        myPauseItem.addActionListener(theEvent -> {
            myMonitoringPaused = !myMonitoringPaused;

            if (myMonitoringPaused) {
                myPauseItem.setText("Resume Monitoring");
            } else {
                myPauseItem.setText("Pause Monitoring");
                applyPendingUpdates();
            }
            MonitorDashboard.this.firePropertyChange("PausePlay", !myMonitoringPaused, myMonitoringPaused);
        });

        mySelectDroneItem.addActionListener(theEvent -> {
            if (myDroneLabelMap.isEmpty()) {
                JOptionPane.showMessageDialog(this,
                        "No drone telemetry has been received yet.",
                        "Select Drone", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            Object mySelectedDrone = JOptionPane.showInputDialog(
                    this, "Select a drone to center on the map:",
                    "Select Drone", JOptionPane.PLAIN_MESSAGE, null,
                    myDroneLabelMap.keySet().toArray(),
                    myDroneLabelMap.keySet().iterator().next());
            if (mySelectedDrone != null) {
                DroneLabels myLabels = myDroneLabelMap.get(mySelectedDrone.toString());
                if (myLabels != null) {
                    myDroneCardsPanel.scrollRectToVisible(
                            myLabels.getPanel().getBounds());
                }
                myTabbedPane.setSelectedComponent(myMapViewPanel);
                myOsmMapPanel.centerOnDrone(mySelectedDrone.toString());
            }
        });

        myExitItem.addActionListener(theEvent -> {
            int myChoice = JOptionPane.showConfirmDialog(
                    this,
                    "Are you sure you want to exit?",
                    "Exit Dashboard",
                    JOptionPane.YES_NO_OPTION);

            if (myChoice == JOptionPane.YES_OPTION) {
                dispose();
                System.exit(0);
            }
        });

        myMenu.add(myPauseItem);
        myMenu.add(mySelectDroneItem);
        myMenu.addSeparator();
        myMenu.add(myExitItem);

        myMenuButton.addActionListener(theEvent ->
                myMenu.show(
                        myMenuButton,
                        0,
                        myMenuButton.getHeight()));
    }

    /**
     * Updates the displayed telemetry for every drone in the supplied map.
     * The map key is the drone ID and the value is that drone's telemetry.
     * Existing drone cards are updated; newly seen drones receive a new card,
     * and cards for drones missing from the map are removed. The map markers
     * are refreshed from the same snapshot.
     * <p>
     * May be called from any thread. While monitoring is paused the latest
     * snapshot is stored and applied when monitoring resumes. A {@code null}
     * map is ignored.
     *
     * @param theDrones map of drone IDs to telemetry data
     */
    public void updateDroneTelemetry(
            final Map<String, TelemetryData> theDrones) {
        if (theDrones == null) {
            return;
        }

        // Snapshot the map so the Swing update is not affected by caller changes.
        final Map<String, TelemetryData> myTelemetrySnapshot =
                new LinkedHashMap<>(theDrones);
        if (myMonitoringPaused) {
            myPendingTelemetry = myTelemetrySnapshot;
            return;
        }
        Runnable myUpdate = () -> {
            if (myMonitoringPaused) {
                myPendingTelemetry = myTelemetrySnapshot;
                return;
            }
            // Keep the map markers synchronized with the same telemetry snapshot
            // used to update the drone information cards.
            myOsmMapPanel.setDroneTelemetry(myTelemetrySnapshot);
            advanceFrame(myTelemetrySnapshot);

            if (myDroneLabelMap.isEmpty()
                    && myDroneCardsPanel.getComponentCount() == 1
                    && myDroneCardsPanel.getComponent(0) instanceof JLabel
                    && "Waiting for drone telemetry...".equals(
                    ((JLabel) myDroneCardsPanel.getComponent(0)).getText())
                    && !myTelemetrySnapshot.isEmpty()) {
                myDroneCardsPanel.removeAll();
            }

            // Remove cards for drones that are no longer present in this snapshot.
            java.util.Iterator<Map.Entry<String, DroneLabels>> myIterator =
                    myDroneLabelMap.entrySet().iterator();
            while (myIterator.hasNext()) {
                Map.Entry<String, DroneLabels> myExisting = myIterator.next();
                if (!myTelemetrySnapshot.containsKey(myExisting.getKey())) {
                    myDroneCardsPanel.remove(myExisting.getValue().getPanel());
                    myIterator.remove();
                }
            }

            for (Map.Entry<String, TelemetryData> myEntry
                    : myTelemetrySnapshot.entrySet()) {
                String myDroneId = myEntry.getKey();
                TelemetryData myData = myEntry.getValue();
                if (myDroneId == null || myData == null) {
                    continue;
                }

                DroneLabels myLabels = myDroneLabelMap.get(myDroneId);
                if (myLabels == null) {
                    myLabels = new DroneLabels();
                    myDroneLabelMap.put(myDroneId, myLabels);
                    myDroneCardsPanel.add(myLabels.getPanel());
                }
                myLabels.setMyDroneIdLabel(myDroneId);
                myLabels.setMySpeedLabel(myData.speed());
                myLabels.setMyAltitudeLabel(myData.altitude());
                myLabels.setMyLatitudeLabel(myData.latitude());
                myLabels.setMyLongitudeLabel(myData.longitude());
                myLabels.setMyBatteryLabel(myData.batteryLevel());
                myLabels.setMyOrientationLabel(myData.orientation());
            }
            if (myDroneLabelMap.isEmpty()
                    && myDroneCardsPanel.getComponentCount() == 0) {
                myDroneCardsPanel.add(new JLabel(
                        "Waiting for drone telemetry...", SwingConstants.CENTER));
            }
            myDroneCardsPanel.revalidate();
            myDroneCardsPanel.repaint();
        };

        if (SwingUtilities.isEventDispatchThread()) {
            myUpdate.run();
        } else {
            SwingUtilities.invokeLater(myUpdate);
        }
    }

    /**
     * Detects the start of a new frame (the telemetry changed). Notifications
     * raised for the previous frame are cleared; ones just raised for this
     * frame are kept until the following frame. Must run on the EDT.
     *
     * @param theSnapshot the telemetry snapshot now being applied
     */
    private void advanceFrame(final Map<String, TelemetryData> theSnapshot) {
        if (theSnapshot.equals(myLastFrameTelemetry)) {
            return;
        }
        myLastFrameTelemetry = theSnapshot;
        if (myNotificationsCurrent) {
            // Anomalies for this frame arrived just before its telemetry.
            myNotificationsCurrent = false;
        } else {
            clearNotifications();
        }
    }

    /**
     * Removes all notification labels and restores the "No recent anomalies"
     * placeholder. Must run on the EDT.
     */
    private void clearNotifications() {
        myAnomalyNotificationsList.removeAll();
        myAnomalyNotificationsList.add(myEmptyNotificationLabel);
        myAnomalyNotificationsList.revalidate();
        myAnomalyNotificationsList.repaint();
    }

    /**
     * Applies the most recent telemetry and all anomalies that were received
     * while monitoring was paused, then clears the pending data. Called when
     * monitoring is resumed.
     */
    private void applyPendingUpdates() {
        final Map<String, TelemetryData> myTelemetryToApply = myPendingTelemetry;
        myPendingTelemetry = null;

        final List<AnomalyRecord> myAnomaliesToApply;
        synchronized (myPendingUpdatesLock) {
            myAnomaliesToApply = new ArrayList<>(myPendingAnomalies);
            myPendingAnomalies.clear();
        }

        if (myTelemetryToApply != null) {
            updateDroneTelemetry(myTelemetryToApply);
        }
        if (!myAnomaliesToApply.isEmpty()) {
            refreshAnomalyLog(myAnomaliesToApply);
        }
    }

    /**
     * Returns whether the user has paused monitoring in the dashboard.
     * The application monitoring loop must check this value before generating
     * telemetry or running anomaly detection.
     *
     * @return true while monitoring is paused
     */
    public boolean isMonitoringPaused() {
        return myMonitoringPaused;
    }

    /**
     * Adds an anomaly to the notification list and the anomaly log without
     * replacing notifications already shown. Duplicate records are ignored.
     * <p>
     * May be called from any thread. While monitoring is paused the record is
     * queued and shown when monitoring resumes. A {@code null} record is ignored.
     *
     * @param theRecord anomaly to display
     */
    public void displayAnomaly(final AnomalyRecord theRecord) {
        if (theRecord == null) {
            return;
        }
        if (myMonitoringPaused) {
            synchronized (myPendingUpdatesLock) {
                myPendingAnomalies.add(theRecord);
            }
            return;
        }
        Runnable myUpdate = () -> {
            if (myMonitoringPaused) {
                synchronized (myPendingUpdatesLock) {
                    myPendingAnomalies.add(theRecord);
                }
                return;
            }
            appendAnomalies(List.of(theRecord));
        };
        if (SwingUtilities.isEventDispatchThread()) {
            myUpdate.run();
        } else {
            SwingUtilities.invokeLater(myUpdate);
        }
    }

    /**
     * Adds one row to the anomaly table for the given record, formatting its
     * timestamp and the numbers in its details.
     *
     * @param theRecord the anomaly to add; must not be null
     */
    private void addAnomalyToTable(final AnomalyRecord theRecord) {
        myAnomalyTableModel.addRow(new Object[] {
                theRecord.myDroneId(),
                theRecord.myTimestamp() == null ? "" :
                        theRecord.myTimestamp().format(myAnomalyTimeFormatter),
                theRecord.myAnomalyType(),
                formatAnomalyDetails(theRecord.myDetails())
        });
    }

    /**
     * Calculates and sets each anomaly table row's height so the wrapped text
     * in the Details column remains fully visible. Re-run when rows are added
     * or the table is resized.
     */
    private void updateAnomalyRowHeights() {
        if (myAnomalyTable == null || myAnomalyTable.getColumnCount() < 4) {
            return;
        }
        final int myDetailsWidth = Math.max(1,
                myAnomalyTable.getColumnModel().getColumn(3).getWidth());
        final JTextArea myTextArea = myRowHeightMeasurer;
        for (int myRow = 0; myRow < myAnomalyTable.getRowCount(); myRow++) {
            final Object myValue = myAnomalyTable.getValueAt(myRow, 3);
            myTextArea.setText(myValue == null ? "" : myValue.toString());
            myTextArea.setFont(myAnomalyTable.getFont());
            myTextArea.setLineWrap(true);
            myTextArea.setWrapStyleWord(true);
            myTextArea.setSize(myDetailsWidth, Short.MAX_VALUE);
            final int myHeight = Math.max(myAnomalyTable.getRowHeight(),
                    myTextArea.getPreferredSize().height + 8);
            myAnomalyTable.setRowHeight(myRow, myHeight);
        }
    }

    /**
     * Table cell renderer for the anomaly Details column. It draws the text in
     * a word-wrapped {@link JTextArea} so long details span several lines
     * instead of being truncated.
     */
    private static class AnomalyDetailsRenderer extends JTextArea
            implements TableCellRenderer {
        /** Creates a renderer with line and word wrapping enabled. */
        private AnomalyDetailsRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(true);
        }

        /**
         * Configures this component to display the given cell value, using the
         * table's font and its normal or selected colors.
         *
         * @param theTable      the table being rendered
         * @param theValue      the cell value, shown as text ({@code null} shows nothing)
         * @param theIsSelected whether the cell is selected
         * @param theHasFocus   whether the cell has focus
         * @param theRow        the row index of the cell
         * @param theColumn     the column index of the cell
         * @return this renderer, configured for the cell
         */
        @Override
        public Component getTableCellRendererComponent(
                final JTable theTable, final Object theValue,
                final boolean theIsSelected, final boolean theHasFocus,
                final int theRow, final int theColumn) {
            setText(theValue == null ? "" : theValue.toString());
            setFont(theTable.getFont());
            setForeground(theIsSelected ? theTable.getSelectionForeground()
                    : theTable.getForeground());
            setBackground(theIsSelected ? theTable.getSelectionBackground()
                    : theTable.getBackground());
            setBorder(BorderFactory.createEmptyBorder(4, 5, 4, 5));
            return this;
        }
    }

    /**
     * Rounds every decimal number in an anomaly's details text to two decimal
     * places (half-up) so the log and notifications are easy to read.
     *
     * @param theDetails the raw details text, possibly null or empty
     * @return the details with decimals rounded, or the input unchanged if it
     *         is null or empty
     */
    private String formatAnomalyDetails(final String theDetails) {
        if (theDetails == null || theDetails.isEmpty()) {
            return theDetails;
        }

        final Pattern myDecimalPattern = Pattern.compile("(?<![\\w.])-?\\d+\\.\\d+");
        final Matcher myMatcher = myDecimalPattern.matcher(theDetails);
        final StringBuffer myFormattedDetails = new StringBuffer();
        while (myMatcher.find()) {
            final String myNumber = myMatcher.group();
            final String myFormattedNumber = new BigDecimal(myNumber)
                    .setScale(2, RoundingMode.HALF_UP)
                    .toPlainString();
            myMatcher.appendReplacement(myFormattedDetails,
                    Matcher.quoteReplacement(myFormattedNumber));
        }
        myMatcher.appendTail(myFormattedDetails);
        return myFormattedDetails.toString();
    }

    /**
     * Adds a visible notification label for one anomaly to the notification
     * list and plays the anomaly alert sound.
     *
     * @param theRecord the anomaly to announce; must not be null
     */
    private void addAnomalyNotification(final AnomalyRecord theRecord) {
        String myTimestamp = theRecord.myTimestamp() == null ? "Unknown time"
                : theRecord.myTimestamp().format(myAnomalyTimeFormatter);
        String myMessage = "<html><b>" + escapeHtml(theRecord.myAnomalyType())
                + "</b> — " + escapeHtml(theRecord.myDetails())
                + " (Drone: " + escapeHtml(theRecord.myDroneId())
                + ", " + myTimestamp + ")</html>";
        JLabel myNotification = new JLabel(myMessage);
        myNotification.setFont(new Font("Arial", Font.PLAIN, 13));
        myNotification.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Color.LIGHT_GRAY),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)));
        myNotification.setAlignmentX(LEFT_ALIGNMENT);
        myAnomalyNotificationsList.add(myNotification);
        mySoundNotification.playAnomalyAlert(theRecord);
    }

    /**
     * Escapes HTML special characters so record text can be safely placed in a
     * Swing HTML label.
     *
     * @param theText the text to escape, possibly null
     * @return the escaped text, or an empty string if the input is null
     */
    private String escapeHtml(final String theText) {
        if (theText == null) {
            return "";
        }
        return theText.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /**
     * Merges the supplied anomaly records into the anomaly log and notification
     * list. Records already shown are skipped and existing history is kept, so
     * the caller may pass only recent data.
     * <p>
     * May be called from any thread. While monitoring is paused the records
     * are queued and shown when monitoring resumes.
     *
     * @param theRecords anomaly records to display; a null list is treated as empty
     */
    public void refreshAnomalyLog(final List<AnomalyRecord> theRecords) {
        final List<AnomalyRecord> myRecordSnapshot = theRecords == null
                ? new ArrayList<>() : new ArrayList<>(theRecords);
        if (myMonitoringPaused) {
            synchronized (myPendingUpdatesLock) {
                myPendingAnomalies.addAll(myRecordSnapshot);
            }
            return;
        }
        Runnable myUpdate = () -> {
            if (myMonitoringPaused) {
                synchronized (myPendingUpdatesLock) {
                    myPendingAnomalies.addAll(myRecordSnapshot);
                }
                return;
            }
            // Merge incoming records with the existing history instead of
            // clearing the display when the caller supplies only recent data.
            appendAnomalies(myRecordSnapshot);
        };
        if (SwingUtilities.isEventDispatchThread()) {
            myUpdate.run();
        } else {
            SwingUtilities.invokeLater(myUpdate);
        }
    }

    /**
     * Appends new anomalies to both views without rebuilding existing rows, and
     * evicts the oldest entries so memory use stays bounded (at most
     * {@link #MAX_RETAINED_ANOMALIES} log rows and {@link #MAX_NOTIFICATIONS}
     * notifications). Must run on the EDT.
     *
     * @param theRecords the anomalies to append; null and duplicate entries are skipped
     */
    private void appendAnomalies(final List<AnomalyRecord> theRecords) {
        boolean myAdded = false;
        for (AnomalyRecord myRecord : theRecords) {
            if (myRecord == null || !myAnomalyRecords.add(myRecord)) {
                continue;
            }
            if (!myNotificationsCurrent) {
                // First anomaly of a new frame: drop the previous frame's.
                clearNotifications();
                myNotificationsCurrent = true;
            }
            myAdded = true;
            addAnomalyToTable(myRecord);
            addAnomalyNotification(myRecord);
        }
        if (!myAdded) {
            return;
        }

        // Evict oldest records from history and table.
        if (myAnomalyRecords.size() > MAX_RETAINED_ANOMALIES) {
            final java.util.Iterator<AnomalyRecord> myIterator =
                    myAnomalyRecords.iterator();
            while (myAnomalyRecords.size() > MAX_RETAINED_ANOMALIES) {
                myIterator.next();
                myIterator.remove();
                myAnomalyTableModel.removeRow(0);
            }
        }

        // Keep only the newest few notification labels.
        if (myEmptyNotificationLabel.getParent() != null) {
            myAnomalyNotificationsList.remove(myEmptyNotificationLabel);
        }
        while (myAnomalyNotificationsList.getComponentCount() > MAX_NOTIFICATIONS) {
            myAnomalyNotificationsList.remove(0);
        }

        updateAnomalyRowHeights();
        myAnomalyNotificationsList.revalidate();
        myAnomalyNotificationsList.repaint();
    }

    /**
     * Makes the dashboard window visible. Safe to call from any thread; the
     * window is shown on the Event Dispatch Thread.
     */
    public void display() {
        if (SwingUtilities.isEventDispatchThread()) {
            setVisible(true);
        } else {
            SwingUtilities.invokeLater(() -> setVisible(true));
        }
    }

    /**
     * Lightweight Swing OpenStreetMap viewer. Tiles are fetched directly from
     * the public OSM tile service and cached for the lifetime of this panel.
     * The panel supports mouse dragging to pan and the mouse wheel to zoom.
     */
    private static final class OsmMapPanel extends JPanel {
        /** Width and height, in pixels, of one OpenStreetMap tile. */
        private static final int TILE_SIZE = 256;
        /** Altitude (m) at or above which the marker is the lightest blue. */
        private static final double MAX_COLOR_ALTITUDE = 110.0;
        /** Lowest (most zoomed-out) zoom level the user can select. */
        private static final int MIN_ZOOM = 3;
        /** Highest (most zoomed-in) zoom level the user can select. */
        private static final int MAX_ZOOM = 19;
        /** URL template for a tile; arguments are zoom, x and y. */
        private static final String TILE_URL =
                "https://tile.openstreetmap.org/%d/%d/%d.png";

        /** Latest telemetry for each drone, keyed by ID; guard with its own lock. */
        private final Map<String, TelemetryData> myDrones =
                new LinkedHashMap<>();
        /** Max tiles kept in memory (256x256 images); least recently drawn are evicted. */
        private static final int MAX_CACHED_TILES = 150;
        /** Least-recently-drawn cache of loaded tile images, keyed by "zoom/x/y". */
        private final Map<String, BufferedImage> myTileCache =
                java.util.Collections.synchronizedMap(
                        new LinkedHashMap<String, BufferedImage>(32, 0.75f, true) {
                            @Override
                            protected boolean removeEldestEntry(
                                    final Map.Entry<String, BufferedImage> theEldest) {
                                return size() > MAX_CACHED_TILES;
                            }
                        });
        /** Keys of tiles currently being downloaded, to avoid duplicate requests. */
        private final Set<String> myTilesLoading =
                ConcurrentHashMap.newKeySet();
        /** Keys of tiles that failed to download and are not retried. */
        private final Set<String> myFailedTiles =
                ConcurrentHashMap.newKeySet();
        /** Pool of daemon threads that download tiles in the background. */
        private final ExecutorService myTileLoader =
                Executors.newFixedThreadPool(4, theRunnable -> {
                    Thread myThread = new Thread(theRunnable, "osm-tile-loader");
                    myThread.setDaemon(true);
                    return myThread;
                });

        /** Latitude, in degrees, at the center of the view (starts near Tacoma, WA). */
        private double myCenterLatitude = 47.2454;
        /** Longitude, in degrees, at the center of the view. */
        private double myCenterLongitude = -122.4385;
        /** Current zoom level, between {@link #MIN_ZOOM} and {@link #MAX_ZOOM}. */
        private int myZoom = 13;
        /** Screen X coordinate of the previous drag event. */
        private double myDragStartX;
        /** Screen Y coordinate of the previous drag event. */
        private double myDragStartY;
        /** Whether the user is currently dragging the map. */
        private boolean myDragging;
        /** Message shown over the map while no tile has loaded; null once one has. */
        private volatile String myTileStatus =
                "Loading OpenStreetMap tiles...";
        /** Whether at least one tile has been loaded successfully. */
        private volatile boolean myHasLoadedTile;

        /**
         * Creates the map panel, registers the mouse handlers for drag-to-pan
         * and wheel-to-zoom, and starts a timer that repaints periodically so
         * tiles loaded in the background appear promptly.
         */
        OsmMapPanel() {
            setBackground(new Color(235, 239, 242));
            setPreferredSize(new Dimension(500, 400));
            setOpaque(true);

            MouseAdapter myMouseHandler = new MouseAdapter() {
                @Override
                public void mousePressed(final MouseEvent theEvent) {
                    myDragStartX = theEvent.getX();
                    myDragStartY = theEvent.getY();
                    myDragging = true;
                }

                @Override
                public void mouseReleased(final MouseEvent theEvent) {
                    myDragging = false;
                }

                @Override
                public void mouseDragged(final MouseEvent theEvent) {
                    if (!myDragging) {
                        return;
                    }
                    double myDx = theEvent.getX() - myDragStartX;
                    double myDy = theEvent.getY() - myDragStartY;
                    Point2DWorld myCenter = project(
                            myCenterLatitude, myCenterLongitude, myZoom);
                    myCenter.x -= myDx;
                    myCenter.y -= myDy;
                    updateCenterFromWorld(myCenter);
                    myDragStartX = theEvent.getX();
                    myDragStartY = theEvent.getY();
                    repaint();
                }

                @Override
                public void mouseWheelMoved(final MouseWheelEvent theEvent) {
                    int myNewZoom = Math.max(MIN_ZOOM,
                            Math.min(MAX_ZOOM, myZoom - theEvent.getWheelRotation()));
                    if (myNewZoom != myZoom) {
                        myZoom = myNewZoom;
                        repaint();
                    }
                }
            };
            addMouseListener(myMouseHandler);
            addMouseMotionListener(myMouseHandler);
            addMouseWheelListener(myMouseHandler);

            // Repaint periodically so asynchronously loaded tiles appear promptly.
            Timer myRepaintTimer = new Timer(350, theEvent -> repaint());
            myRepaintTimer.start();
        }

        /**
         * Replaces all drone markers with the supplied telemetry and repaints.
         *
         * @param theTelemetry map of drone IDs to telemetry; null clears all markers
         */
        void setDroneTelemetry(final Map<String, TelemetryData> theTelemetry) {
            synchronized (myDrones) {
                myDrones.clear();
                if (theTelemetry != null) {
                    myDrones.putAll(theTelemetry);
                }
            }
            repaint();
        }

        /**
         * Centers the map on the given drone's latest known position. Does
         * nothing if the drone is unknown.
         *
         * @param theDroneId the ID of the drone to center on
         */
        void centerOnDrone(final String theDroneId) {
            TelemetryData myData;
            synchronized (myDrones) {
                myData = myDrones.get(theDroneId);
            }
            if (myData != null) {
                myCenterLatitude = myData.latitude();
                myCenterLongitude = myData.longitude();
                repaint();
            }
        }

        /**
         * Maps altitude to a shade of blue: dark for low, light for high. The
         * color is clamped at {@link #MAX_COLOR_ALTITUDE}.
         *
         * @param theAltitude the drone's altitude in meters
         * @return the marker color for that altitude
         */
        private static Color altitudeColor(final double theAltitude) {
            double myT = Math.max(0.0, Math.min(1.0,
                    theAltitude / MAX_COLOR_ALTITUDE));
            int myR = (int) Math.round(10 + myT * (150 - 10));
            int myG = (int) Math.round(30 + myT * (205 - 30));
            int myB = (int) Math.round(110 + myT * (255 - 110));
            return new Color(myR, myG, myB);
        }

        /**
         * Adds or updates the marker for a single drone and repaints.
         *
         * @param theDroneId the drone's ID
         * @param theData    the drone's latest telemetry
         */
        void updateDrone(final String theDroneId, final TelemetryData theData) {
            synchronized (myDrones) {
                myDrones.put(theDroneId, theData);
            }
            repaint();
        }

        /**
         * Paints the visible map tiles (requesting any that are missing), the
         * drone markers, a tile-status message while nothing has loaded, and
         * the required OpenStreetMap attribution.
         *
         * @param theGraphics the graphics context to paint with
         */
        @Override
        protected void paintComponent(final Graphics theGraphics) {
            super.paintComponent(theGraphics);
            Graphics2D myGraphics = (Graphics2D) theGraphics.create();
            myGraphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);

            Point2DWorld myCenter = project(
                    myCenterLatitude, myCenterLongitude, myZoom);
            double myLeft = myCenter.x - getWidth() / 2.0;
            double myTop = myCenter.y - getHeight() / 2.0;
            int myFirstTileX = (int) Math.floor(myLeft / TILE_SIZE);
            int myLastTileX = (int) Math.floor(
                    (myLeft + getWidth()) / TILE_SIZE);
            int myFirstTileY = (int) Math.floor(myTop / TILE_SIZE);
            int myLastTileY = (int) Math.floor(
                    (myTop + getHeight()) / TILE_SIZE);
            int myTileCount = 1 << myZoom;

            for (int myTileX = myFirstTileX; myTileX <= myLastTileX; myTileX++) {
                for (int myTileY = myFirstTileY; myTileY <= myLastTileY; myTileY++) {
                    if (myTileY < 0 || myTileY >= myTileCount) {
                        continue;
                    }
                    int myWrappedX = Math.floorMod(myTileX, myTileCount);
                    String myKey = myZoom + "/" + myWrappedX + "/" + myTileY;
                    BufferedImage myTile = myTileCache.get(myKey);
                    int myScreenX = (int) Math.round(
                            myTileX * TILE_SIZE - myLeft);
                    int myScreenY = (int) Math.round(
                            myTileY * TILE_SIZE - myTop);
                    if (myTile != null) {
                        myGraphics.drawImage(myTile, myScreenX, myScreenY, null);
                    } else {
                        myGraphics.setColor(new Color(225, 231, 234));
                        myGraphics.fillRect(myScreenX, myScreenY,
                                TILE_SIZE, TILE_SIZE);
                        loadTile(myKey, myZoom, myWrappedX, myTileY);
                    }
                }
            }

            drawDroneMarkers(myGraphics, myLeft, myTop);

            // Display a useful status instead of silently showing a blank map
            // when the tile service cannot be reached.
            if (!myHasLoadedTile && myTileStatus != null) {
                myGraphics.setColor(new Color(255, 255, 255, 225));
                myGraphics.fillRoundRect(12, 12,
                        Math.min(getWidth() - 24, 390), 42, 10, 10);
                myGraphics.setColor(new Color(35, 45, 55));
                myGraphics.setFont(new Font("Arial", Font.BOLD, 12));
                myGraphics.drawString(myTileStatus, 22, 37);
            }

            myGraphics.setColor(new Color(255, 255, 255, 220));
            myGraphics.fillRoundRect(8, getHeight() - 28, 230, 20, 8, 8);
            myGraphics.setColor(Color.DARK_GRAY);
            myGraphics.setFont(new Font("Arial", Font.PLAIN, 11));
            myGraphics.drawString("© OpenStreetMap contributors", 14,
                    getHeight() - 14);
            myGraphics.dispose();
        }

        /**
         * Draws an arrow marker and ID label for each drone that is within (or
         * just outside) the visible area. The arrow points along the drone's
         * heading and is colored by altitude.
         *
         * @param theGraphics the graphics context to draw with
         * @param theLeft     world X coordinate of the panel's left edge
         * @param theTop      world Y coordinate of the panel's top edge
         */
        private void drawDroneMarkers(final Graphics2D theGraphics,
                                      final double theLeft,
                                      final double theTop) {
            Map<String, TelemetryData> mySnapshot;
            synchronized (myDrones) {
                mySnapshot = new LinkedHashMap<>(myDrones);
            }
            for (Map.Entry<String, TelemetryData> myEntry : mySnapshot.entrySet()) {
                TelemetryData myData = myEntry.getValue();
                if (myData == null) {
                    continue;
                }
                Point2DWorld myWorld = project(
                        myData.latitude(), myData.longitude(), myZoom);
                int myX = (int) Math.round(myWorld.x - theLeft);
                int myY = (int) Math.round(myWorld.y - theTop);
                if (myX < -25 || myY < -25
                        || myX > getWidth() + 25 || myY > getHeight() + 25) {
                    continue;
                }

                Graphics2D myArrowGraphics = (Graphics2D) theGraphics.create();
                myArrowGraphics.translate(myX, myY);
                // Telemetry orientation is clockwise from North: 0=N, 90=E.
                myArrowGraphics.rotate(Math.toRadians(myData.orientation()));
                Polygon myArrow = new Polygon(
                        new int[] {0, 10, 0, -10},
                        new int[] {-16, 11, 6, 11}, 4);
                myArrowGraphics.setColor(altitudeColor(myData.altitude()));
                myArrowGraphics.fill(myArrow);
                myArrowGraphics.setColor(Color.WHITE);
                myArrowGraphics.setStroke(new java.awt.BasicStroke(2f));
                myArrowGraphics.draw(myArrow);
                myArrowGraphics.dispose();

                theGraphics.setFont(new Font("Arial", Font.BOLD, 11));
                String myLabel = myEntry.getKey();
                int myLabelWidth = theGraphics.getFontMetrics().stringWidth(myLabel);
                theGraphics.setColor(new Color(255, 255, 255, 220));
                theGraphics.fillRoundRect(myX - myLabelWidth / 2 - 4,
                        myY + 14, myLabelWidth + 8, 17, 7, 7);
                theGraphics.setColor(new Color(25, 45, 65));
                theGraphics.drawString(myLabel,
                        myX - myLabelWidth / 2, myY + 26);
            }
        }

        /**
         * Downloads a tile in the background if it is not already loading or
         * known to have failed. On success the image is cached; on failure the
         * tile is marked failed and a status message is set. Either way the
         * panel is repainted.
         *
         * @param theKey  the cache key for the tile ("zoom/x/y")
         * @param theZoom the tile's zoom level
         * @param theX    the tile's X index
         * @param theY    the tile's Y index
         */
        private void loadTile(final String theKey, final int theZoom,
                              final int theX, final int theY) {
            if (myFailedTiles.contains(theKey)
                    || !myTilesLoading.add(theKey)) {
                return;
            }
            myTileLoader.submit(() -> {
                HttpURLConnection myConnection = null;
                try {
                    URL myUrl = new URL(String.format(TILE_URL,
                            theZoom, theX, theY));
                    myConnection = (HttpURLConnection) myUrl.openConnection();
                    myConnection.setRequestProperty("User-Agent",
                            "TCSS360DroneMonitor/1.0 (Java Swing desktop map)");
                    myConnection.setConnectTimeout(10000);
                    myConnection.setReadTimeout(10000);
                    int myResponseCode = myConnection.getResponseCode();
                    if (myResponseCode != HttpURLConnection.HTTP_OK) {
                        myFailedTiles.add(theKey);
                        myTileStatus = "OpenStreetMap tile server returned HTTP "
                                + myResponseCode;
                    } else {
                        try (var myInput = myConnection.getInputStream()) {
                            BufferedImage myImage =
                                    javax.imageio.ImageIO.read(myInput);
                            if (myImage != null) {
                                myTileCache.put(theKey, myImage);
                                myHasLoadedTile = true;
                                myTileStatus = null;
                            } else {
                                myTileStatus = "Map tile response was not a PNG image.";
                            }
                        }
                    }
                } catch (IOException myException) {
                    myFailedTiles.add(theKey);
                    myTileStatus = "Map tiles unavailable: "
                            + myException.getClass().getSimpleName()
                            + (myException.getMessage() == null ? ""
                            : " - " + myException.getMessage());
                } finally {
                    if (myConnection != null) {
                        myConnection.disconnect();
                    }
                    myTilesLoading.remove(theKey);
                    SwingUtilities.invokeLater(this::repaint);
                }
            });
        }

        /**
         * Sets the map's center latitude and longitude from a world pixel
         * coordinate at the current zoom, wrapping longitude and clamping
         * the vertical position to the map.
         *
         * @param theWorld the new center in world pixel coordinates
         */
        private void updateCenterFromWorld(final Point2DWorld theWorld) {
            double myWorldSize = TILE_SIZE * (double) (1 << myZoom);
            double myX = ((theWorld.x % myWorldSize) + myWorldSize) % myWorldSize;
            double myY = Math.max(0, Math.min(myWorldSize, theWorld.y));
            double myLongitude = myX / myWorldSize * 360.0 - 180.0;
            double myN = Math.PI - 2.0 * Math.PI * myY / myWorldSize;
            double myLatitude = Math.toDegrees(Math.atan(Math.sinh(myN)));
            myCenterLatitude = myLatitude;
            myCenterLongitude = myLongitude;
        }

        /**
         * Converts a latitude/longitude to world pixel coordinates using the
         * Web Mercator projection used by OpenStreetMap.
         *
         * @param theLatitude  the latitude in degrees (clamped to the valid range)
         * @param theLongitude the longitude in degrees
         * @param theZoom      the zoom level
         * @return the position in world pixels at that zoom
         */
        private static Point2DWorld project(final double theLatitude,
                                            final double theLongitude,
                                            final int theZoom) {
            double myLat = Math.max(-85.05112878,
                    Math.min(85.05112878, theLatitude));
            double myWorldSize = TILE_SIZE * (double) (1 << theZoom);
            double myX = (theLongitude + 180.0) / 360.0 * myWorldSize;
            double mySinLatitude = Math.sin(Math.toRadians(myLat));
            double myY = (0.5 - Math.log(
                    (1 + mySinLatitude) / (1 - mySinLatitude))
                    / (4 * Math.PI)) * myWorldSize;
            return new Point2DWorld(myX, myY);
        }

        /** A mutable point in world pixel coordinates at a particular zoom level. */
        private static final class Point2DWorld {
            /** Horizontal pixel position. */
            private double x;
            /** Vertical pixel position. */
            private double y;

            /**
             * Creates a point.
             *
             * @param theX the horizontal pixel position
             * @param theY the vertical pixel position
             */
            Point2DWorld(final double theX, final double theY) {
                x = theX;
                y = theY;
            }
        }
    }

}