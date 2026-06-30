package com.chikochiko.core;

import ij.Prefs;
import ij.process.AutoThresholder;

/**
 * Holds all user-adjustable parameters for ChikoChikoMachine.
 * Values are persisted between sessions via ImageJ Prefs.
 */
public class Settings {

    private static final String P = "chikochiko.";

    // --- Tracking mode ---
    public enum TrackMode { AUTO, SEMI_AUTO, MANUAL }

    public TrackMode trackMode = TrackMode.AUTO;

    // --- Geometry ---
    public int roiSize = 100;          // square crop size (px)
    public int cellDiameter = 50;      // approx. cell diameter (px)
    public int maxDisplacement = 30;   // max movement per frame for auto-track (px)

    // --- Detection ---
    public boolean brightCells = true; // bright cells on dark bg (fluorescence)
    public AutoThresholder.Method thresholdMethod = AutoThresholder.Method.Otsu;
    public boolean morphologicalOpen = true;

    // --- Channels (multichannel support) ---
    public int trackingChannel = 1;    // channel used for detection/tracking (1-based)
    public boolean measureAllChannels = true; // measure intensity on all channels

    // --- Frame range ---
    public int startFrame = 1;
    public int endFrame = -1;          // -1 = last frame

    // --- Display ---
    public boolean showCentroidMarker = true;
    public boolean showTrackPath = true;
    public boolean autoCropAfterTracking = true;

    // --- Review ---
    public int reviewStartIndex = 1;

    // --- Measure ---
    public boolean saveContourRois = false;

    public Settings() {
        load();
    }

    public void load() {
        trackMode = TrackMode.valueOf(Prefs.get(P + "trackMode", trackMode.name()));
        roiSize = (int) Prefs.get(P + "roiSize", roiSize);
        cellDiameter = (int) Prefs.get(P + "cellDiameter", cellDiameter);
        maxDisplacement = (int) Prefs.get(P + "maxDisplacement", maxDisplacement);
        brightCells = Prefs.get(P + "brightCells", brightCells);
        try {
            thresholdMethod = AutoThresholder.Method.valueOf(
                    Prefs.get(P + "thresholdMethod", thresholdMethod.name()));
        } catch (Exception e) {
            thresholdMethod = AutoThresholder.Method.Otsu;
        }
        morphologicalOpen = Prefs.get(P + "morphOpen", morphologicalOpen);
        trackingChannel = (int) Prefs.get(P + "trackingChannel", trackingChannel);
        measureAllChannels = Prefs.get(P + "measureAllChannels", measureAllChannels);
        showCentroidMarker = Prefs.get(P + "showCentroidMarker", showCentroidMarker);
        showTrackPath = Prefs.get(P + "showTrackPath", showTrackPath);
        autoCropAfterTracking = Prefs.get(P + "autoCrop", autoCropAfterTracking);
        saveContourRois = Prefs.get(P + "saveContours", saveContourRois);
    }

    public void save() {
        Prefs.set(P + "trackMode", trackMode.name());
        Prefs.set(P + "roiSize", roiSize);
        Prefs.set(P + "cellDiameter", cellDiameter);
        Prefs.set(P + "maxDisplacement", maxDisplacement);
        Prefs.set(P + "brightCells", brightCells);
        Prefs.set(P + "thresholdMethod", thresholdMethod.name());
        Prefs.set(P + "morphOpen", morphologicalOpen);
        Prefs.set(P + "trackingChannel", trackingChannel);
        Prefs.set(P + "measureAllChannels", measureAllChannels);
        Prefs.set(P + "showCentroidMarker", showCentroidMarker);
        Prefs.set(P + "showTrackPath", showTrackPath);
        Prefs.set(P + "autoCrop", autoCropAfterTracking);
        Prefs.set(P + "saveContours", saveContourRois);
        Prefs.savePreferences();
    }

    /** Search radius used for the first click / semi-auto detection. */
    public int firstClickSearchRadius() {
        return Math.max(cellDiameter, 10);
    }

    /** Search radius used for auto-track based on previous centroid. */
    public int autoSearchRadius() {
        return maxDisplacement + cellDiameter / 2;
    }

    public int half() {
        return roiSize / 2;
    }
}
