package com.chikochiko.engine;

import com.chikochiko.core.ImageAccess;
import com.chikochiko.core.Settings;
import com.chikochiko.core.Track;
import com.chikochiko.core.TrackModel;
import com.chikochiko.core.TrackPoint;

import ij.IJ;
import ij.ImagePlus;
import ij.ImageStack;
import ij.process.ImageProcessor;

/**
 * Produces cell-centered cropped movies from tracks.
 * For multichannel hyperstacks, all channels are preserved in the output.
 */
public class CropEngine {

    private final ImagePlus imp;
    private final ImageAccess access;
    private final Settings s;

    public CropEngine(ImagePlus imp, Settings s) {
        this.imp = imp;
        this.access = new ImageAccess(imp);
        this.s = s;
    }

    /** Crop every track; each cell becomes its own output image. */
    public void cropAll(TrackModel model) {
        int produced = 0;
        for (Track t : model.tracks) {
            if (t.isEmpty()) continue;
            ImagePlus out = cropTrack(t);
            if (out != null) {
                out.show();
                produced++;
            }
        }
        IJ.showStatus("ChikoChiko: cropped " + produced + " cell(s)");
    }

    /** Crop a single track to a centered stack (all channels kept). */
    public ImagePlus cropTrack(Track t) {
        int size = s.roiSize;
        int half = size / 2;
        int nCh = access.channelCount();

        ImageStack outStack = new ImageStack(size, size);
        int nFrames = t.size();

        for (TrackPoint p : t.points) {
            int cx = (int) Math.round(p.cx);
            int cy = (int) Math.round(p.cy);
            for (int ch = 1; ch <= nCh; ch++) {
                ImageProcessor src = access.getProcessor(ch, p.frame);
                ImageProcessor crop = cropCentered(src, cx - half, cy - half, size, size);
                outStack.addSlice("C" + ch + "_T" + p.frame, crop);
            }
            IJ.showProgress(outStack.getSize(), nFrames * nCh);
        }

        ImagePlus out = new ImagePlus(
                imp.getShortTitle() + "_Cell" + t.id + "_crop", outStack);
        if (nCh > 1) {
            out.setDimensions(nCh, 1, nFrames);
            out.setOpenAsHyperStack(true);
        }
        IJ.showProgress(1.0);
        return out;
    }

    /**
     * Crop with edge handling: regions outside the image are filled with the
     * processor's background (zero). Keeps the cell centered even at borders.
     */
    private ImageProcessor cropCentered(ImageProcessor src, int x0, int y0, int w, int h) {
        ImageProcessor out = src.createProcessor(w, h);
        int sw = src.getWidth();
        int sh = src.getHeight();
        for (int yy = 0; yy < h; yy++) {
            int sy = y0 + yy;
            if (sy < 0 || sy >= sh) continue;
            for (int xx = 0; xx < w; xx++) {
                int sx = x0 + xx;
                if (sx < 0 || sx >= sw) continue;
                out.setf(xx, yy, src.getf(sx, sy));
            }
        }
        return out;
    }
}
