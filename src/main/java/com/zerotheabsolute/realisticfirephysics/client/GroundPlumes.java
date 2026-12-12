package com.zerotheabsolute.realisticfirephysics.client;

import com.zerotheabsolute.realisticfirephysics.FireField;
import com.zerotheabsolute.realisticfirephysics.FirePacket;

import java.util.Arrays;

/** Heat-weighted roots track the fine fire front without drawing one flame per sample. */
final class GroundPlumes {
    static final int WIDTH = 4, COUNT = 4;
    final double[] x = new double[COUNT], z = new double[COUNT], age = new double[COUNT];
    final float[] weight = new float[COUNT], heat = new float[COUNT];
    final boolean[] vegetation = new boolean[COUNT];
    private FirePacket.Sample[] burning;
    private long active;
    boolean occupied;

    boolean active() {
        return active != 0;
    }

    private static int index(FireField.Site site) {
        return (site.x() & 7) + (site.z() & 7) * 8;
    }

    void accept(FirePacket.Sample sample, double now) {
        int cell = index(sample.site());
        if (sample.quenched()
                || sample.fuel() != 1 && sample.fuel() != 2
                || now - sample.ignition() >= FireField.lifetime(sample.fuel())) {
            remove(cell);
            return;
        }
        if (burning == null) burning = new FirePacket.Sample[64];
        burning[cell] = sample;
        active |= 1L << cell;
    }

    void remove(FireField.Site site) {
        remove(index(site));
    }

    private void remove(int cell) {
        if (burning == null) return;
        burning[cell] = null;
        active &= ~(1L << cell);
        if (active == 0) burning = null;
    }

    void update(double now) {
        clear();
        collect(now, null);
    }

    void collectActivity(double now, FireActivity activity) {
        collect(now, activity);
    }

    // A tile belongs to one chunk, so all its sources share the same combustion clock.
    private void collect(double now, FireActivity activity) {
        for (long mask = active; mask != 0; mask &= mask - 1) {
            int cell = Long.numberOfTrailingZeros(mask);
            var sample = burning[cell];
            double elapsed = now - sample.ignition();
            int lifetime = FireField.lifetime(sample.fuel());
            if (elapsed >= lifetime) {
                remove(cell);
                continue;
            }
            var site = sample.site();
            float strength = strength(sample, now);
            boolean grass = sample.fuel() == 2;
            if (activity != null) {
                activity.add(
                        (site.x() + .5) / 8,
                        site.y() + 1,
                        (site.z() + .5) / 8,
                        strength * (grass ? 2f : 1f) / 64,
                        .15f);
            } else if (strength >= .01) {
                add(site.x(), site.z(), strength, elapsed / lifetime, grass);
            }
        }
    }

    static float strength(FirePacket.Sample sample, double time) {
        if (sample.quenched() || sample.fuel() == 3) return 0;
        double age = time - sample.ignition();
        return (float) Math.clamp(age / 3, 0, 1)
                * (float)
                        Math.clamp(
                                (FireField.lifetime(sample.fuel()) - age)
                                        / (sample.fuel() == 2 ? 40.0 : 12.0),
                                0,
                                1);
    }

    private void clear() {
        Arrays.fill(x, 0);
        Arrays.fill(z, 0);
        Arrays.fill(age, 0);
        Arrays.fill(weight, 0);
        Arrays.fill(heat, 0);
        Arrays.fill(vegetation, false);
        occupied = false;
    }

    private void add(int cellX, int cellZ, float strength, double fraction, boolean grass) {
        int group = (cellX & 7) / WIDTH + ((cellZ & 7) / WIDTH) * 2;
        x[group] += (cellX + .5) / 8.0 * strength;
        z[group] += (cellZ + .5) / 8.0 * strength;
        age[group] += fraction * strength;
        weight[group] += strength;
        heat[group] = Math.max(heat[group], strength);
        vegetation[group] |= grass;
        occupied = true;
    }
}
