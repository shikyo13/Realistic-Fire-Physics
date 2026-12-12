package com.zerotheabsolute.realisticfirephysics.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FireAcousticsTest {
    @Test
    void fireFadesWithDistanceWhileLargeFiresCarryFarther() {
        for (float energy : new float[] {.02f, 1, 16, 1000}) {
            float previous = 1;
            for (double distance = 0; distance <= 64; distance += .25) {
                float gain = FireAcoustics.distanceGain(distance, energy);
                assertTrue(gain > 0 && gain <= previous);
                previous = gain;
            }
        }
        assertEquals(1, FireAcoustics.distanceGain(0, 1));
        assertTrue(FireAcoustics.distanceGain(16, 1) < .3f);
        assertTrue(FireAcoustics.distanceGain(16, 100) > FireAcoustics.distanceGain(16, 1));
        assertEquals(0, FireAcoustics.distanceGain(Double.NaN, 1));
        assertEquals(0, FireAcoustics.distanceGain(1, Float.POSITIVE_INFINITY));
    }

    @Test
    void thrownTorchRushIsBoundedAndFadesDuringACliffFall() {
        assertEquals(1, TorchAcoustics.motionGain(0));
        assertTrue(TorchAcoustics.motionGain(6) > 1.9);
        assertEquals(TorchAcoustics.motionGain(8), TorchAcoustics.motionGain(100));
        float nearbyRush = TorchAcoustics.motionGain(6) * TorchAcoustics.distanceGain(1);
        float fallingFarAway = TorchAcoustics.motionGain(30) * TorchAcoustics.distanceGain(24);
        assertTrue(fallingFarAway < nearbyRush * .15f);
        assertTrue(TorchAcoustics.distanceGain(16) < .17f);
        assertEquals(0, TorchAcoustics.distanceGain(Double.NaN));
        assertEquals(1, TorchAcoustics.motionGain(Float.NaN));
    }

    @Test
    void heldTorchFollowsTheHandAndYawInsteadOfTheCamera() {
        double[] right = new double[3], left = new double[3], turned = new double[3];
        double side = TorchAcoustics.handOffset(true, false, false);
        assertEquals(.32, side);
        TorchAcoustics.heldPosition(0, 2, 0, 0, 0, side, right);
        TorchAcoustics.heldPosition(0, 2, 0, 0, 0, -side, left);
        TorchAcoustics.heldPosition(0, 2, 0, 180, 0, side, turned);
        assertTrue(right[0] < 0 && left[0] > 0);
        assertEquals(right[1], left[1]);
        assertEquals(right[2], left[2]);
        assertEquals(-right[0], turned[0], .00001);
        assertEquals(-right[2], turned[2], .00001);
        assertEquals(1, TorchAcoustics.distanceGain(.6));
        assertTrue(TorchAcoustics.distanceGain(4) < .65f);
    }

    @Test
    void firstPersonTorchKeepsASmallMirroredHandCueAtEveryViewingAngle() {
        double side = TorchAcoustics.handOffset(true, false, true);
        assertTrue(side > 0 && side < .065);
        assertEquals(-side, TorchAcoustics.handOffset(false, true, true));
        assertEquals(0, TorchAcoustics.handOffset(true, true, true));
        assertEquals(0, TorchAcoustics.handOffset(false, false, true));
        double[] wick = new double[3];
        for (int yaw : new int[] {0, 43, 90, 180, 270}) {
            double radians = Math.toRadians(yaw);
            for (int pitch : new int[] {-90, 0, 22, 90}) {
                TorchAcoustics.heldPosition(0, 2, 0, yaw, pitch, side, wick);
                double lateral = -Math.cos(radians) * wick[0] - Math.sin(radians) * wick[2];
                assertEquals(side, lateral, 1e-9);
            }
        }
    }
}
