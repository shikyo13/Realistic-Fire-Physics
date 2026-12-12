package com.zerotheabsolute.realisticfirephysics.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ThermalDraftTest {
    private final ThermalDraft field = new ThermalDraft();

    private double[] sample(double time, double x, double y, double z) {
        var wind = new double[3];
        field.apply(time, x, y, z, wind);
        return wind;
    }

    private void burn(double time, double cameraX, double x, float heat) {
        field.begin(time, cameraX, 1, 0);
        field.add(x, 0, 0, heat);
        field.finish();
    }

    @Test
    void inflowConvergesAndHeatRisesAboveTheFuel() {
        burn(1, 0, 0, 8);
        var east = sample(2, 2, 0, 0);
        var west = sample(2, -2, 0, 0);
        assertTrue(east[0] < 0);
        assertEquals(-east[0], west[0], 1e-9);
        assertEquals(0, east[2], 1e-9);
        assertEquals(0, sample(2, 0, 0, 0)[0], 1e-9);
        assertTrue(sample(2, 0, 6, 0)[1] > sample(2, 0, 9, 0)[1]);
        assertTrue(sample(2, 0, 9, 0)[1] > 0);
        assertArrayEquals(new double[3], sample(2, 0, -3, 0));
        assertArrayEquals(new double[3], sample(2, 0, 15, 0));
    }

    @Test
    void coalescingFrontsIncreaseLiftWithoutUnboundedAcceleration() {
        burn(0, 0, 0, 1);
        double single = sample(1, 0, 0, 0)[1];
        field.begin(1, 0, 0, 0);
        for (int i = 0; i < 1000; i++) {
            field.add(-1, 0, 0, 2);
            field.add(1, 0, 0, 2);
        }
        field.finish();
        double[] combined = sample(2, 0, 0, 0);
        assertTrue(combined[1] > single && combined[1] <= 3.8);
        assertEquals(0, combined[0], 1e-6);
    }

    @Test
    void timeInterpolationSurvivesCameraCrossingsAndQuenching() {
        burn(1, -3.01, -4.7, 10);
        double[] warm = sample(1.25, -3, .5, .1);
        assertTrue(warm[1] > 0);
        burn(1.25, 3.01, -4.7, 10);
        assertArrayEquals(warm, sample(1.375, -3, .5, .1), 1e-9);
        burn(1.5, 0, 0, 0);
        assertEquals(warm[1] * .5, sample(1.625, -3, .5, .1)[1], 1e-9);
        assertArrayEquals(new double[3], sample(1.75, -3, .5, .1));
        burn(2, 30_000_000, 30_000_000, 10);
        assertArrayEquals(new double[3], sample(2.25, -3, .5, .1));
        assertTrue(sample(2.25, 30_000_000, 0, 0)[1] > 0);
        field.clear();
        assertArrayEquals(new double[3], sample(3, 30_000_000, 0, 0));
    }

    @Test
    void invalidAndDistantInputsLeaveTheAmbientWindIntact() {
        field.begin(1, 2, 0, 1);
        field.add(2, 1, 0, Float.POSITIVE_INFINITY);
        field.add(Double.NaN, 1, 0, 2);
        field.add(900, 1, 0, 4);
        field.finish();
        var wind = new double[] {2, -1, .5};
        field.apply(1.5, 2, 1, 0, wind);
        assertArrayEquals(new double[] {2, -1, .5}, wind);
    }

    @Test
    void localGradientIsContinuousAcrossNegativeAndPositiveSeams() {
        burn(0, 0, .2, 16);
        for (double x : new double[] {-4.5, -1.5, 0, 1.5, 4.5})
            assertArrayEquals(sample(1, x - 1e-6, 1, 0), sample(1, x + 1e-6, 1, 0), 1e-5);
    }
}
