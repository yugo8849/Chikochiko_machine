package com.chikochiko.core;

import ij.gui.Roi;

/** Result of a single cell-detection attempt. */
public class DetectionResult {
    public boolean found;
    public double cx, cy;     // centroid in global image coordinates
    public Roi contour;       // detected outline in global coordinates (PolygonRoi)
    public double area;       // area in pixels

    public static DetectionResult notFound() {
        DetectionResult r = new DetectionResult();
        r.found = false;
        return r;
    }

    public static DetectionResult of(double cx, double cy, Roi contour, double area) {
        DetectionResult r = new DetectionResult();
        r.found = true;
        r.cx = cx;
        r.cy = cy;
        r.contour = contour;
        r.area = area;
        return r;
    }
}
