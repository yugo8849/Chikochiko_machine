package com.chikochiko.core;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** An ordered sequence of positions for a single cell across frames. */
public class Track {
    public int id;
    public Color color;
    public final List<TrackPoint> points = new ArrayList<>();

    private static final Color[] PALETTE = {
        new Color(0xFFEB3B), // yellow
        new Color(0x4CAF50), // green
        new Color(0x2196F3), // blue
        new Color(0xFF5722), // deep orange
        new Color(0xE91E63), // pink
        new Color(0x9C27B0), // purple
        new Color(0x00BCD4), // cyan
        new Color(0xFF9800), // orange
        new Color(0x8BC34A), // light green
        new Color(0x3F51B5), // indigo
    };

    public Track(int id) {
        this.id = id;
        this.color = PALETTE[(id - 1) % PALETTE.length];
    }

    public void add(TrackPoint p) {
        // keep points ordered by frame; replace if same frame exists
        for (int i = 0; i < points.size(); i++) {
            if (points.get(i).frame == p.frame) {
                points.set(i, p);
                return;
            }
            if (points.get(i).frame > p.frame) {
                points.add(i, p);
                return;
            }
        }
        points.add(p);
    }

    public TrackPoint last() {
        return points.isEmpty() ? null : points.get(points.size() - 1);
    }

    public TrackPoint atFrame(int frame) {
        for (TrackPoint p : points) {
            if (p.frame == frame) return p;
        }
        return null;
    }

    public void removeLast() {
        if (!points.isEmpty()) points.remove(points.size() - 1);
    }

    public int size() {
        return points.size();
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }
}
