package com.zerotheabsolute.realisticfirephysics.client;

import static org.junit.jupiter.api.Assertions.*;

import com.zerotheabsolute.realisticfirephysics.FireField;
import com.zerotheabsolute.realisticfirephysics.FirePacket;

import org.junit.jupiter.api.Test;

import java.util.Random;

class GroundPlumesTest {
    private final GroundPlumes plumes = new GroundPlumes();

    @Test
    void tracksAllSixtyFourSitesIncludingTheSignBitAndReusesAnEmptyTile() {
        for (int i = 0; i < 64; i++)
            plumes.accept(new FirePacket.Sample(site(i), 100, 2, false), 100);
        plumes.update(104);
        assertArrayEquals(new float[] {16, 16, 16, 16}, plumes.weight);
        for (int i = 0; i < 63; i++) plumes.remove(site(i));
        plumes.update(104);
        assertArrayEquals(new float[] {0, 0, 0, 1}, plumes.weight);
        plumes.remove(site(63));
        assertFalse(plumes.active());
        plumes.accept(new FirePacket.Sample(site(63), 120, 1, false), 120);
        plumes.update(124);
        assertEquals(1, plumes.weight[3]);
        assertFalse(plumes.vegetation[3]);
        plumes.update(146);
        assertFalse(plumes.active());
        assertFalse(plumes.occupied);
    }

    private static FireField.Site site(int index) {
        return new FireField.Site(-16 + index % 8, 3, -8 + index / 8);
    }

    @Test
    void matchesFullRescanAfterPartialIgnitionQuenchAndArchive() {
        var random = new Random(34097);
        var cells = new FirePacket.Sample[64];
        for (int tick = 0; tick < 512; tick++) {
            double now = tick * .75;
            for (int n = 0; n < 7; n++) {
                int i = random.nextInt(64);
                if (random.nextInt(5) == 0) {
                    cells[i] = null;
                    plumes.remove(site(i));
                } else {
                    cells[i] =
                            new FirePacket.Sample(
                                    site(i),
                                    (long) now - random.nextInt(45),
                                    1 + random.nextInt(3),
                                    random.nextInt(5) == 0);
                    plumes.accept(cells[i], now);
                }
            }
            plumes.update(now);
            for (int group = 0; group < 4; group++) {
                float sum = 0, peak = 0;
                double x = 0, z = 0, age = 0;
                boolean grass = false;
                for (int i = 0; i < cells.length; i++) {
                    var s = cells[i];
                    if (s == null
                            || s.quenched()
                            || s.fuel() == 3
                            || (i % 8 / 4 + i / 32 * 2) != group) continue;
                    double t = now - s.ignition();
                    int life = FireField.lifetime(s.fuel());
                    float f =
                            (float) Math.min(1, t / 3)
                                    * (float) Math.min(1, (life - t) / (s.fuel() == 2 ? 40 : 12));
                    if (f < .01) continue;
                    sum += f;
                    peak = Math.max(peak, f);
                    x += (s.site().x() + .5) / 8 * f;
                    z += (s.site().z() + .5) / 8 * f;
                    age += t / life * f;
                    grass |= s.fuel() == 2;
                }
                assertEquals(sum, plumes.weight[group]);
                assertEquals(peak, plumes.heat[group]);
                assertEquals(x, plumes.x[group]);
                assertEquals(z, plumes.z[group]);
                assertEquals(age, plumes.age[group]);
                assertEquals(grass, plumes.vegetation[group]);
            }
        }
    }
}
