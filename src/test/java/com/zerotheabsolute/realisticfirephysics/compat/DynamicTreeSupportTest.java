package com.zerotheabsolute.realisticfirephysics.compat;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import org.junit.jupiter.api.Test;

class DynamicTreeSupportTest {
    @Test
    void shellDirectionsPointBackToTheSameTrunkAcrossChunkEdges() {
        BlockPos core = new BlockPos(-16, 70, 15);
        for (String direction : new String[] {"n", "ne", "e", "se", "s", "sw", "w", "nw"}) {
            int x = direction.contains("e") ? -1 : direction.contains("w") ? 1 : 0;
            int z = direction.contains("s") ? -1 : direction.contains("n") ? 1 : 0;
            assertEquals(core, DynamicTreeSupport.offset(core.offset(x, 0, z), direction));
        }
        assertNull(DynamicTreeSupport.offset(core, "up"));
    }

    @Test
    void aWideSurfacePreservesHeightAndRoundTripsToTheSameCell() {
        BlockPos core = new BlockPos(-4, 7, 9);
        Vec3 point = new Vec3(-3, 7.125, 9.25);
        assertSame(point, DynamicTreeSupport.scale(core, point, 1));
        Vec3 bark = DynamicTreeSupport.scale(core, point, 14.0 / 8);
        assertEquals(-2.625, bark.x);
        assertEquals(7.125, bark.y);
        assertEquals(9.0625, bark.z);
        assertEquals(point, DynamicTreeSupport.scale(core, bark, 8.0 / 14));
    }
}
