package View;

import Model.AnomalyRecord;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Plays sounds for the dashboard. Right now it beeps when a new anomaly
 * notification shows up (low battery only beeps once per drone), but
 * playSound can play any .wav file in the View folder, so more sounds
 * can be added later. Sounds can also be muted.
 *
 * @author Aaron Azurin
 * @version Autumn 2026
 */
public class SoundNotification {

    // sound files (sit in the View folder, next to this class)
    private static final String ALERT_FILE = "alert.wav";

    // low battery fires every update, so it only beeps once per drone
    private static final String LOW_BATTERY = "LOW_BATTERY";

    // sounds that have already been loaded, by file name (so each file only loads once)
    private final Map<String, Clip> sounds;

    // IDs of drones that already got their low battery beep
    private final Set<String> lowBatteryAlerted;

    // true = no sound
    private boolean muted;

    public SoundNotification() {
        sounds = new HashMap<>();
        lowBatteryAlerted = new HashSet<>();
        muted = false;
        getClip(ALERT_FILE);    // load the alert sound now so the first beep isn't delayed
    } // end of SoundNotification

    // plays the anomaly alert for one anomaly (low battery only plays once per drone)
    public void playAnomalyAlert(final AnomalyRecord anomaly) {
        if (anomaly != null && isNewAnomaly(anomaly)) {
            playSound(ALERT_FILE);
        }
    } // end of playAnomalyAlert

    // plays any sound file in the View folder (use this for new sounds later)
    public void playSound(final String fileName) {
        if (muted) {
            return;
        }
        final Clip clip = getClip(fileName);
        if (clip != null) {
            clip.stop();
            clip.setFramePosition(0);
            clip.start();
        }
    } // end of playSound

    // turns sound on or off (for a mute button later)
    public void setMuted(final boolean muted) {
        this.muted = muted;
    } // end of setMuted

    public boolean isMuted() {
        return muted;
    } // end of isMuted

    // true if this anomaly is worth beeping for. Low battery only counts the first time per drone
    private boolean isNewAnomaly(final AnomalyRecord anomaly) {
        if (LOW_BATTERY.equals(anomaly.myAnomalyType())) {
            // add() only returns true the first time this drone is added
            return lowBatteryAlerted.add(anomaly.myDroneId());
        }
        return true;
    } // end of isNewAnomaly

    // gets a sound, loading it the first time it's asked for
    private Clip getClip(final String fileName) {
        if (!sounds.containsKey(fileName)) {
            sounds.put(fileName, loadClip(fileName));
        }
        return sounds.get(fileName);
    } // end of getClip

    // opens a sound file and gets it ready to play
    private Clip loadClip(final String fileName) {
        final URL file = SoundNotification.class.getResource(fileName);
        if (file == null) {
            System.err.println("Couldn't find sound file: " + fileName);
            return null;
        }
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(file)) {
            final Clip clip = AudioSystem.getClip();
            clip.open(stream);
            return clip;
        } catch (UnsupportedAudioFileException | IOException | LineUnavailableException
                 | IllegalArgumentException e) {
            // IllegalArgumentException = computer has no speakers/audio output
            System.err.println("Couldn't load sound: " + e.getMessage());
            return null;
        }
    } // end of loadClip

} // end of SoundNotification