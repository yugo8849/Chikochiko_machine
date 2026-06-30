package com.chikochiko.core;

import ij.gui.Roi;

/** A single tracked position of a cell at one frame. */
public class TrackPoint {
    public int frame;          // 1-based frame (time) index
    public double cx, cy;      // centroid in global image coordinates
    public Roi contour;        // optional detected cell outline (global coords), may be null

    public TrackPoint(int frame, double cx, double cy) {
        this.frame = frame;
        this.cx = cx;
        this.cy = cy;
    }

    public TrackPoint(int frame, double cx, double cy, Roi contour) {
        this(frame, cx, cy);
        this.contour = contour;
    }
}
