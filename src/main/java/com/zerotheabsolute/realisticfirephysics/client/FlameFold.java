package com.zerotheabsolute.realisticfirephysics.client;

/**
 * A cross section through a sheet of flame. The ridge rolls in depth as the sides twist; the root
 * always stays on its fuel. Offsets are relative to the root in world axes.
 */
final class FlameFold {
    double x, y, z, sideX, sideZ, ridgeX, ridgeZ, skirt, skew;
    float v;

    void set(
            double tx,
            double tz,
            double span,
            double depth,
            double height,
            double leanX,
            double leanZ,
            double bend,
            double curlX,
            double curlZ,
            double phase,
            double rise) {
        // The shoulder follows the rising air before the upper, older gas turns downwind.
        double turn = rise * (2 * rise - 1);
        double shoulder = rise * (1 - rise) * 4;
        double sway = height * (.21 * turn - .068 * shoulder);
        double twist = .33 * (phase * turn + (curlX - curlZ) * .42 * shoulder);
        double half = .5 * span * (1 + .09 * shoulder - .18 * rise * rise);
        double bow = span * depth * (.055 + .13 * shoulder + .035 * rise);
        x = leanX * bend + curlX * sway;
        y = height * rise;
        z = leanZ * bend + curlZ * sway;
        sideX = (tx - tz * twist) * half;
        sideZ = (tz + tx * twist) * half;
        ridgeX = x - tz * bow;
        ridgeZ = z + tx * bow;
        v = (float) rise;
        skirt = skew = 0;
    }

    /** Stagger the hot boundary along a wall and roll out beneath overhangs. */
    void drape(double drop, double slope, double spillX, double spillZ) {
        double root = (1 - v) * (1 - v);
        y -= drop * root;
        skirt = .55 * drop * root;
        skew = slope * root;
        double spill = v * (2 - v);
        x += spillX * spill;
        z += spillZ * spill;
        ridgeX += spillX * spill;
        ridgeZ += spillZ * spill;
    }

    /** Keep the hot ridge out of a wall, even when a gust points straight into it. */
    void followSurface(double nx, double nz) {
        double inward = Math.min(0, x * nx + z * nz);
        double buried = Math.min(0, (ridgeX - x) * nx + (ridgeZ - z) * nz);
        x -= nx * inward;
        z -= nz * inward;
        ridgeX -= nx * (inward + 2 * buried);
        ridgeZ -= nz * (inward + 2 * buried);
    }

    /** A surface moving one block per tick leaves a visible wake without a stretched tip. */
    static double trail(double delta) {
        return -.74 * delta / Math.sqrt(.035 + delta * delta);
    }

    static double roll(double seconds, double x, double y, double z) {
        return Math.sin(6.4 * seconds - 1.47 * x - .83 * z - 1.13 * y);
    }

    static double eddy(double seconds, double x, double y, double z) {
        return Math.sin(4.9 * seconds + .82 * x - 1.61 * z - .91 * y);
    }
}
