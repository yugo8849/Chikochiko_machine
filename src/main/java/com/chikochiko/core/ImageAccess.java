package com.chikochiko.core;

import ij.ImagePlus;
import ij.process.ImageProcessor;

/**
 * Abstracts navigation across plain stacks and hyperstacks, including
 * multichannel selection for tracking and measurement.
 */
public class ImageAccess {

    public final ImagePlus imp;
    public final boolean hyperstack;
    public final int nChannels;
    public final int nSlices;   // Z
    public final int nFrames;   // T

    public ImageAccess(ImagePlus imp) {
        this.imp = imp;
        this.nChannels = imp.getNChannels();
        this.nSlices = imp.getNSlices();
        this.nFrames = imp.getNFrames();
        this.hyperstack = imp.isHyperStack() || (nChannels > 1 || nFrames > 1);
    }

    /** Number of time points to iterate over. */
    public int frameCount() {
        if (imp.isHyperStack()) return nFrames;
        return imp.getStackSize();
    }

    public boolean isHyper() {
        return imp.isHyperStack();
    }

    /** Move the display to the given frame on the given channel (current Z kept). */
    public void setPosition(int channel, int frame) {
        if (imp.isHyperStack()) {
            int z = imp.getZ();
            if (z < 1) z = 1;
            channel = clamp(channel, 1, nChannels);
            frame = clamp(frame, 1, nFrames);
            imp.setPosition(channel, z, frame);
        } else {
            imp.setSlice(clamp(frame, 1, imp.getStackSize()));
        }
    }

    /** Get the processor for a given channel+frame without changing the display. */
    public ImageProcessor getProcessor(int channel, int frame) {
        if (imp.isHyperStack()) {
            int z = imp.getZ();
            if (z < 1) z = 1;
            channel = clamp(channel, 1, nChannels);
            frame = clamp(frame, 1, nFrames);
            int idx = imp.getStackIndex(channel, z, frame);
            return imp.getStack().getProcessor(idx);
        } else {
            int slice = clamp(frame, 1, imp.getStackSize());
            return imp.getStack().getProcessor(slice);
        }
    }

    public int channelCount() {
        return nChannels;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
