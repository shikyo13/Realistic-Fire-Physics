package com.zerotheabsolute.realisticfirephysics.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Resolve a trunk's extra collision blocks without loading Dynamic Trees classes or chunks. */
public final class DynamicTreeSupport {
    private static final ResourceLocation SHELL = id("trunk_shell");
    private static final ResourceLocation DARK_ROOT = id("dark_oak_root");
    private static final ResourceLocation JUNGLE_ROOT = id("jungle_root");
    private static final TagKey<Block> BRANCHES = TagKey.create(Registries.BLOCK, id("branches"));
    private static final TagKey<Block> STRIPPED = TagKey.create(Registries.BLOCK, id("stripped_branches"));
    private static final TagKey<Block> LEAVES = TagKey.create(Registries.BLOCK, id("leaves"));

    private DynamicTreeSupport() {}

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("dynamictrees", name);
    }

    private static ResourceLocation id(BlockState state) {
        return state.getBlock().builtInRegistryHolder().key().location();
    }

    public static boolean branch(BlockState state) {
        return state.is(BRANCHES) || state.is(STRIPPED);
    }

    public static boolean leaves(BlockState state) {
        return state.is(LEAVES);
    }

    /** Ordinary fuel owns itself. Invalid shells and detached roots have no fuel. */
    public static BlockPos owner(Level level, BlockPos pos, BlockState state) {
        if (state.isAir()) return pos;
        var key = id(state);
        if (key.equals(SHELL)) {
            if (!state.getFluidState().isEmpty()) return null;
            var property = state.getBlock().getStateDefinition().getProperty("coredir");
            if (property == null || !(state.getValue(property) instanceof StringRepresentable dir))
                return null;
            BlockPos core = offset(pos, dir.getSerializedName());
            if (core == null || !level.hasChunkAt(core)) return null;
            var wood = level.getBlockState(core);
            return branch(wood) && radius(wood) > 8 ? core : null;
        }
        if (!key.equals(DARK_ROOT) && !key.equals(JUNGLE_ROOT)) return pos;
        return followRoot(level, pos, state, key.equals(DARK_ROOT) ? "dark_oak_branch" : "jungle_branch", 4);
    }

    // Surface roots get thicker toward the trunk. Never search through empty space,
    // jump to an adjacent species or walk a cycle of equally thick roots.
    private static BlockPos followRoot(
            Level level, BlockPos pos, BlockState state, String species, int remaining) {
        if (!state.getFluidState().isEmpty()) return null;
        int size = radius(state);
        if (size <= 0) return null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            var next = pos.relative(side);
            if (!level.hasChunkAt(next)) continue;
            var neighbor = level.getBlockState(next);
            if (branch(neighbor)) {
                var key = id(neighbor);
                if (key.getNamespace().equals("dynamictrees")
                        && (key.getPath().equals(species) || key.getPath().equals("stripped_" + species))
                        && radius(neighbor) > 8) return next;
            } else if (remaining > 0 && neighbor.is(state.getBlock()) && radius(neighbor) > size) {
                var trunk = followRoot(level, next, neighbor, species, remaining - 1);
                if (trunk != null) return trunk;
            }
        }
        return null;
    }

    static BlockPos offset(BlockPos shell, String direction) {
        return switch (direction) {
            case "n" -> shell.north();
            case "ne" -> shell.north().east();
            case "e" -> shell.east();
            case "se" -> shell.south().east();
            case "s" -> shell.south();
            case "sw" -> shell.south().west();
            case "w" -> shell.west();
            case "nw" -> shell.north().west();
            default -> null;
        };
    }

    private static int radius(BlockState state) {
        var size = state.getBlock().getStateDefinition().getProperty("radius");
        return size != null && state.getValue(size) instanceof Integer n ? n : 0;
    }

    public static double width(BlockState state) {
        return branch(state) ? Math.max(1, radius(state) / 8.0) : 1;
    }

    public static Vec3 scale(BlockPos core, Vec3 point, double scale) {
        if (scale == 1) return point;
        double x = core.getX() + .5, z = core.getZ() + .5;
        return new Vec3(x + (point.x - x) * scale, point.y, z + (point.z - z) * scale);
    }
}
