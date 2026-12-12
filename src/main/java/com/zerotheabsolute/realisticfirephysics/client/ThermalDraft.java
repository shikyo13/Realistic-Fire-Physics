package com.zerotheabsolute.realisticfirephysics.client;

import java.util.Arrays;

/**
 * Heat released by burning surfaces draws air into a shared updraft. Each snapshot is aligned to
 * the world lattice, even when the camera crosses a cell during the interpolation interval.
 */
final class ThermalDraft {
    private static final int SPACING = 3, WIDTH = 67, HEIGHT = 43, PLANE = WIDTH * WIDTH;
    private static final double MAX_LIFT = 3.8, MAX_INFLOW = 1.45;
    private Grid previous = new Grid(), current = new Grid();
    private double updated;

    void clear() {
        previous.reset(0, 0, 0);
        current.reset(0, 0, 0);
        updated = 0;
    }

    void begin(double seconds, double x, double y, double z) {
        var reuse = previous;
        previous = current;
        current = reuse;
        current.reset(x, y, z);
        updated = seconds;
    }

    void add(double x, double y, double z, float heat) {
        if (heat > 0 && Float.isFinite(heat) && Double.isFinite(x + y + z))
            current.deposit(x, y, z, heat);
    }

    void finish() {
        current.rise();
    }

    /** Add to the terrain wind in blocks per second, with no world reads on the render path. */
    void apply(double seconds, double x, double y, double z, double[] wind) {
        if ((!current.active && !previous.active) || !Double.isFinite(seconds + x + y + z)) return;
        double blend = Math.clamp((seconds - updated) * 20 / FireEnvironment.UPDATE_TICKS, 0, 1);
        blend = blend * blend * (3 - 2 * blend);
        if (blend < 1 && previous.active) previous.sample(x, y, z, 1 - blend, wind);
        if (blend > 0 && current.active) current.sample(x, y, z, blend, wind);
    }

    private static final class Grid {
        private final float[] energy = new float[PLANE * HEIGHT];
        private int ox, oy, oz;
        private boolean active;

        void reset(double x, double y, double z) {
            if (active) Arrays.fill(energy, 0);
            active = false;
            ox = (int) Math.floor(x / SPACING) - WIDTH / 2;
            oy = (int) Math.floor(y / SPACING) - HEIGHT / 2;
            oz = (int) Math.floor(z / SPACING) - WIDTH / 2;
        }

        void deposit(double x, double y, double z, float heat) {
            x = x / SPACING - ox;
            y = y / SPACING - oy;
            z = z / SPACING - oz;
            if (x < 0 || y < 0 || z < 0 || x >= WIDTH - 1 || y >= HEIGHT - 1 || z >= WIDTH - 1)
                return;
            int i = (int) x, j = (int) y, k = (int) z;
            float u = (float) (x - i), v = (float) (y - j), w = (float) (z - k);
            int at = i + k * WIDTH + j * PLANE;
            splat(at, u, w, heat * (1 - v));
            splat(at + PLANE, u, w, heat * v);
            active = true;
        }

        private void splat(int at, float u, float w, float heat) {
            energy[at] += heat * (1 - u) * (1 - w);
            energy[at + 1] += heat * u * (1 - w);
            energy[at + WIDTH] += heat * (1 - u) * w;
            energy[at + WIDTH + 1] += heat * u * w;
        }

        void rise() {
            if (!active) return;
            // Descending order keeps a column from injecting its own transported heat again.
            for (int i = energy.length - PLANE - 1; i >= 0; i--) {
                float heat = energy[i];
                if (heat <= 0) continue;
                energy[i + PLANE] += heat * .83f;
                if (i + 2 * PLANE < energy.length) energy[i + 2 * PLANE] += heat * .53f;
                if (i + 3 * PLANE < energy.length) energy[i + 3 * PLANE] += heat * .26f;
                if (i + 4 * PLANE < energy.length) energy[i + 4 * PLANE] += heat * .08f;
            }
        }

        void sample(double x, double y, double z, double weight, double[] wind) {
            x = x / SPACING - ox;
            y = y / SPACING - oy;
            z = z / SPACING - oz;
            if (x < .5
                    || z < .5
                    || y < 0
                    || x >= WIDTH - 1.5
                    || z >= WIDTH - 1.5
                    || y >= HEIGHT - 1) return;
            int i = (int) (x + .5), j = (int) y, k = (int) (z + .5);
            int at = i + j * PLANE + (k - 1) * WIDTH;
            double u = x - i, v = y - j, w = z - k;
            // Quadratic B-splines give continuous horizontal derivatives across cell boundaries.
            double left = .5 * (.5 - u) * (.5 - u), right = left + u;
            double near = .5 * (.5 - w) * (.5 - w), far = near + w;
            double heat = 0, dx = 0, dz = 0;
            for (int row = 0; row < 3; row++, at += WIDTH) {
                double a = vertical(at - 1, v), b = vertical(at, v), c = vertical(at + 1, v);
                double line = b + left * (a - b) + right * (c - b);
                double rz = row == 0 ? near : row == 1 ? 1 - near - far : far;
                heat += line * rz;
                dx += ((u - .5) * (a - b) + (u + .5) * (c - b)) * rz;
                dz += line * (row == 0 ? w - .5 : row == 1 ? -2 * w : w + .5);
            }
            if (!(heat > 0) || !Double.isFinite(heat)) return;
            double inflow = MAX_INFLOW * weight / Math.sqrt(4 + dx * dx + dz * dz);
            wind[0] += dx * inflow;
            wind[1] += MAX_LIFT * weight * heat / (heat + 4);
            wind[2] += dz * inflow;
        }

        private double vertical(int at, double v) {
            return energy[at] * (1 - v) + energy[at + PLANE] * v;
        }
    }
}
