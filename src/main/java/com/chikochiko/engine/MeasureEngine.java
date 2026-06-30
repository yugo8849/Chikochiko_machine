package com.chikochiko.engine;

import com.chikochiko.core.CellDetector;
import com.chikochiko.core.DetectionResult;
import com.chikochiko.core.ImageAccess;
import com.chikochiko.core.Settings;
import com.chikochiko.core.Track;
import com.chikochiko.core.TrackModel;
import com.chikochiko.core.TrackPoint;

import ij.IJ;
import ij.ImagePlus;
import ij.gui.PolygonRoi;
import ij.gui.Roi;
import ij.measure.Measurements;
import ij.measure.ResultsTable;
import ij.plugin.frame.RoiManager;
import ij.process.EllipseFitter;
import ij.process.ImageProcessor;
import ij.process.ImageStatistics;

/**
 * Detects the cell outline at every track point and measures shape
 * (Area, Perimeter, Circularity, AR, Roundness, Solidity, Feret) and
 * intensity (Mean, StdDev, Min, Max, IntDen). When measureAllChannels is on,
 * the outline is detected on the tracking channel and applied to every channel.
 */
public class MeasureEngine {

    private final ImagePlus imp;
    private final ImageAccess access;
    private final Settings s;
    private final CellDetector detector;

    public MeasureEngine(ImagePlus imp, Settings s) {
        this.imp = imp;
        this.access = new ImageAccess(imp);
        this.s = s;
        this.detector = new CellDetector(s);
    }

    public ResultsTable measure(TrackModel model) {
        ResultsTable rt = new ResultsTable();
        rt.showRowNumbers(true);

        int nCh = access.channelCount();
        boolean allCh = s.measureAllChannels && nCh > 1;

        int detected = 0;
        int total = model.totalPoints();
        int done = 0;

        RoiManager rm = s.saveContourRois ? RoiManager.getRoiManager() : null;

        for (Track t : model.tracks) {
            for (TrackPoint p : t.points) {
                // Detect outline on the tracking channel
                ImageProcessor trackIp = access.getProcessor(s.trackingChannel, p.frame);
                DetectionResult det = detector.detect(trackIp,
                        (int) Math.round(p.cx), (int) Math.round(p.cy),
                        s.firstClickSearchRadius());

                int channelsToMeasure = allCh ? nCh : 1;
                for (int mc = 0; mc < channelsToMeasure; mc++) {
                    int ch = allCh ? (mc + 1) : s.trackingChannel;

                    rt.incrementCounter();
                    rt.addValue("Cell", t.id);
                    rt.addValue("Frame", p.frame);
                    if (allCh) rt.addValue("Channel", ch);

                    if (det.found && det.contour != null) {
                        ImageProcessor measIp = access.getProcessor(ch, p.frame);
                        addMeasurements(rt, measIp, det.contour);
                    } else {
                        rt.addValue("CentroidX", p.cx);
                        rt.addValue("CentroidY", p.cy);
                        addNaN(rt);
                    }
                }

                if (det.found) {
                    detected++;
                    if (rm != null && det.contour != null) {
                        Roi c = (Roi) det.contour.clone();
                        c.setName(String.format("Contour_C%02d_T%04d", t.id, p.frame));
                        c.setStrokeColor(t.color);
                        rm.addRoi(c);
                    }
                }
                done++;
                IJ.showProgress(done, total);
            }
        }

        IJ.showProgress(1.0);
        rt.show("ChikoChiko Measurements");
        IJ.showStatus("ChikoChiko: measured " + total + " points, detected "
                + detected + " outlines");
        return rt;
    }

    private void addMeasurements(ResultsTable rt, ImageProcessor ip, Roi contour) {
        ip.setRoi(contour);
        int flags = Measurements.AREA + Measurements.CENTROID + Measurements.MEAN
                + Measurements.STD_DEV + Measurements.MIN_MAX
                + Measurements.INTEGRATED_DENSITY;
        ImageStatistics st = ImageStatistics.getStatistics(ip, flags, imp.getCalibration());

        double area = st.area;
        double perim = contour.getLength();
        double circ = perim <= 0 ? 0 : 4.0 * Math.PI * (st.pixelCount) / (perim * perim);
        if (circ > 1.0) circ = 1.0;

        // Ellipse fit for AR / Roundness
        double ar = Double.NaN, round = Double.NaN;
        if (contour instanceof PolygonRoi) {
            ImageProcessor mask = contour.getMask();
            if (mask != null) {
                EllipseFitter ef = new EllipseFitter();
                ImageProcessor m2 = mask.duplicate();
                m2.setRoi(0, 0, mask.getWidth(), mask.getHeight());
                ImageStatistics ms = ImageStatistics.getStatistics(m2, Measurements.AREA, null);
                ef.fit(m2, ms);
                if (ef.minor > 0) {
                    ar = ef.major / ef.minor;
                    round = 4.0 * (st.pixelCount) / (Math.PI * ef.major * ef.major);
                    if (round > 1.0) round = 1.0;
                }
            }
        }

        double solidity = computeSolidity(contour, st.pixelCount);

        double[] feret = contour.getFeretValues(); // [maxFeret, angle, minFeret, x, y]
        double maxFeret = feret != null ? feret[0] : Double.NaN;
        double minFeret = feret != null ? feret[2] : Double.NaN;

        rt.addValue("CentroidX", st.xCentroid);
        rt.addValue("CentroidY", st.yCentroid);
        rt.addValue("Area", area);
        rt.addValue("Perimeter", perim);
        rt.addValue("Circularity", circ);
        rt.addValue("AspectRatio", ar);
        rt.addValue("Roundness", round);
        rt.addValue("Solidity", solidity);
        rt.addValue("Feret", maxFeret);
        rt.addValue("MinFeret", minFeret);
        rt.addValue("Mean", st.mean);
        rt.addValue("StdDev", st.stdDev);
        rt.addValue("Min", st.min);
        rt.addValue("Max", st.max);
        rt.addValue("IntDen", st.area * st.mean);

        ip.resetRoi();
    }

    private double computeSolidity(Roi contour, double pixelArea) {
        try {
            java.awt.Polygon poly = contour.getConvexHull();
            if (poly == null) return Double.NaN;
            double hull = polygonArea(poly);
            if (hull <= 0) return Double.NaN;
            double sol = pixelArea / hull;
            return sol > 1.0 ? 1.0 : sol;
        } catch (Exception e) {
            return Double.NaN;
        }
    }

    private double polygonArea(java.awt.Polygon p) {
        double a = 0;
        for (int i = 0; i < p.npoints; i++) {
            int j = (i + 1) % p.npoints;
            a += (double) p.xpoints[i] * p.ypoints[j];
            a -= (double) p.xpoints[j] * p.ypoints[i];
        }
        return Math.abs(a) / 2.0;
    }

    private void addNaN(ResultsTable rt) {
        String[] cols = {"Area", "Perimeter", "Circularity", "AspectRatio", "Roundness",
                "Solidity", "Feret", "MinFeret", "Mean", "StdDev", "Min", "Max", "IntDen"};
        for (String c : cols) rt.addValue(c, Double.NaN);
    }
}
