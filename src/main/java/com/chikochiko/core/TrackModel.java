package com.chikochiko.core;

import ij.gui.Roi;
import ij.plugin.frame.RoiManager;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds all tracks (one per cell) and handles conversion to/from
 * the ImageJ ROI Manager.
 *
 * ROI naming convention (back-compatible, with optional cell id):
 *   "C01_T0001_X0123_Y0456"
 *     C01  = cell id (1-based, zero padded to 2)
 *     T... = frame/time index
 *     X..Y = centroid coordinates (rounded)
 */
public class TrackModel {

    public final List<Track> tracks = new ArrayList<>();
    private int activeIndex = -1;

    public Track active() {
        if (activeIndex < 0 || activeIndex >= tracks.size()) return null;
        return tracks.get(activeIndex);
    }

    public int activeIndex() {
        return activeIndex;
    }

    public void setActive(int idx) {
        if (idx >= 0 && idx < tracks.size()) activeIndex = idx;
    }

    public Track newTrack() {
        int id = tracks.size() + 1;
        Track t = new Track(id);
        tracks.add(t);
        activeIndex = tracks.size() - 1;
        return t;
    }

    public Track ensureActive() {
        Track t = active();
        if (t == null) t = newTrack();
        return t;
    }

    public void clear() {
        tracks.clear();
        activeIndex = -1;
    }

    public int totalPoints() {
        int n = 0;
        for (Track t : tracks) n += t.size();
        return n;
    }

    // ---------- ROI Manager export ----------

    public static String roiName(int cellId, int frame, double cx, double cy) {
        return String.format("C%02d_T%04d_X%04d_Y%04d",
                cellId, frame, Math.round(cx), Math.round(cy));
    }

    /** Parse a ROI name into [cellId, frame, x, y] or null if it doesn't match. */
    public static int[] parseRoiName(String name) {
        try {
            // New format: C01_T0001_X0123_Y0456
            if (name.startsWith("C") && name.contains("_T") && name.contains("_X") && name.contains("_Y")) {
                int cellId = Integer.parseInt(name.substring(1, name.indexOf("_T")));
                int tPos = name.indexOf("_T") + 2;
                int xPos = name.indexOf("_X");
                int frame = Integer.parseInt(name.substring(tPos, xPos));
                int yPos = name.indexOf("_Y");
                int x = Integer.parseInt(name.substring(xPos + 2, yPos));
                int y = Integer.parseInt(name.substring(yPos + 2));
                return new int[]{cellId, frame, x, y};
            }
            // Legacy format: S0001_C123_456 or T0001_C123_456
            char p = name.charAt(0);
            if ((p == 'S' || p == 'T') && name.contains("_C")) {
                int cPos = name.indexOf("_C");
                int frame = Integer.parseInt(name.substring(1, cPos));
                String coord = name.substring(cPos + 2);
                int us = coord.indexOf('_');
                int x = Integer.parseInt(coord.substring(0, us));
                int y = Integer.parseInt(coord.substring(us + 1));
                return new int[]{1, frame, x, y};
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Push all tracks to the ROI Manager as square ROIs centered on each centroid. */
    public void exportToRoiManager(RoiManager rm, int roiSize) {
        if (rm == null) rm = RoiManager.getRoiManager();
        rm.reset();
        int half = roiSize / 2;
        for (Track t : tracks) {
            for (TrackPoint pt : t.points) {
                int x = (int) Math.round(pt.cx) - half;
                int y = (int) Math.round(pt.cy) - half;
                Roi roi = new Roi(x, y, roiSize, roiSize);
                roi.setName(roiName(t.id, pt.frame, pt.cx, pt.cy));
                roi.setStrokeColor(t.color);
                rm.addRoi(roi);
            }
        }
    }

    /** Rebuild the model from ROIs currently in the ROI Manager. */
    public static TrackModel fromRoiManager(RoiManager rm) {
        TrackModel m = new TrackModel();
        if (rm == null) return m;
        Roi[] rois = rm.getRoisAsArray();
        java.util.Map<Integer, Track> byId = new java.util.LinkedHashMap<>();
        for (Roi roi : rois) {
            int[] parsed = parseRoiName(roi.getName());
            if (parsed == null) continue;
            int cellId = parsed[0], frame = parsed[1], x = parsed[2], y = parsed[3];
            Track t = byId.get(cellId);
            if (t == null) {
                t = new Track(cellId);
                byId.put(cellId, t);
            }
            t.add(new TrackPoint(frame, x, y));
        }
        m.tracks.addAll(byId.values());
        if (!m.tracks.isEmpty()) m.activeIndex = 0;
        return m;
    }
}
