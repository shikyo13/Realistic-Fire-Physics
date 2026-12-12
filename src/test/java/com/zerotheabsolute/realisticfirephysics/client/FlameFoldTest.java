package com.zerotheabsolute.realisticfirephysics.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FlameFoldTest {
    @Test
    void rootsStayPutAndARollTravelsUpTheSheet() {
        var fold = new FlameFold();
        for (int frame = 0; frame < 180; frame++) {
            double t = frame / 60.0;
            double roll = FlameFold.roll(t, 3, 7, -5);
            double eddy = FlameFold.eddy(t, 3, 7, -5);
            fold.set(1, 0, .8, 1, 1.5, .5, .5, 0, roll, eddy, .4, 0);
            assertEquals(0, fold.x, 1e-9);
            assertEquals(0, fold.y, 1e-9);
            assertEquals(0, fold.z, 1e-9);
            assertEquals(.4, fold.sideX);
            assertEquals(roll, FlameFold.roll(t + 1.13 / 6.4, 3, 8, -5), 1e-12);
            assertEquals(eddy, FlameFold.eddy(t + .91 / 4.9, 3, 8, -5), 1e-12);
        }
    }

    @Test
    void aGustCannotPushTheSpineThroughAnUprightWall() {
        var fold = new FlameFold();
        for (int side = 0; side < 4; side++) {
            int nx = (side % 2 == 0 ? side - 1 : 0);
            int nz = (side % 2 == 1 ? side - 2 : 0);
            for (double t = 0; t <= 1; t += .125) {
                fold.set(nz, -nx, 1, 1, 2, -nx, -nz, t * t, .65, -.6, .7, t);
                fold.followSurface(nx, nz);
                assertTrue(fold.x * nx + fold.z * nz >= 0);
                assertTrue(fold.ridgeX * nx + fold.ridgeZ * nz >= 0);
            }
        }
    }

    @Test
    void wakeOpposesMotionAndStaysBoundedThroughLargePositionCorrections() {
        assertEquals(0, FlameFold.trail(0), 0);
        for (double motion : new double[] {.01, .25, 1, 64, 100000}) {
            assertTrue(FlameFold.trail(motion) < 0 && FlameFold.trail(motion) > -.75);
            assertEquals(-FlameFold.trail(motion), FlameFold.trail(-motion));
        }
    }

    @Test
    void projectionPreservesTheRidgeDepthInsteadOfReflectingTheEntireGust() {
        var fold = new FlameFold();
        fold.set(0, 1, 1, 1, 2, -1, 0, 1, 0, 0, 0, 1);
        double depth = Math.abs(fold.ridgeX - fold.x);
        fold.followSurface(1, 0);
        assertEquals(0, fold.x, 1e-12);
        assertEquals(depth, fold.ridgeX, 1e-12);
        fold.drape(.3, .1, .2, 0);
        assertEquals(2, fold.y, 1e-12);
        assertEquals(.2, fold.x, 1e-12);
        fold.set(1, 0, 1, 1, 2, -1, 0, 0, 0, 0, 0, 0);
        assertEquals(0, fold.skirt + Math.abs(fold.skew), 1e-12);
    }
}
