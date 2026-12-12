package com.zerotheabsolute.realisticfirephysics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;

import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;

import org.lwjgl.opengl.GL11;

public final class FireRenderTypes extends RenderStateShard {
    private FireRenderTypes() {
        super("realisticfirephysics", () -> {}, () -> {});
    }

    static ShaderInstance ground, flame, surfaceFlame, smoke, torch;
    static final RenderType GROUND = make("realisticfirephysics_ground", () -> ground, true);
    static final RenderType FLAME = make("realisticfirephysics_flame", () -> flame, true);
    // Screen blending is order independent. A new flame can illuminate only the remaining
    // headroom of each channel, so layers under a canopy keep their warm color.
    private static final TransparencyStateShard SCREEN =
            new TransparencyStateShard(
                    "realisticfirephysics_screen",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(
                                GL11.GL_ONE,
                                GL11.GL_ONE_MINUS_SRC_COLOR,
                                GL11.GL_ONE,
                                GL11.GL_ONE_MINUS_SRC_ALPHA);
                    },
                    () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    });
    static final RenderType SURFACE_FLAME =
            RenderType.create(
                    "realisticfirephysics_surface_flame",
                    DefaultVertexFormat.POSITION_TEX_COLOR,
                    VertexFormat.Mode.QUADS,
                    65536,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(new ShaderStateShard(() -> surfaceFlame))
                            .setTextureState(
                                    new TextureStateShard(
                                            ShaderPackRendering.texture("surface_flame"),
                                            true,
                                            false))
                            .setTransparencyState(SCREEN)
                            .setDepthTestState(LEQUAL_DEPTH_TEST)
                            .setCullState(NO_CULL)
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));
    static final RenderType TORCH = make("realisticfirephysics_torch", () -> torch, true);
    static final RenderType SMOKE = make("realisticfirephysics_smoke", () -> smoke, false);
    static final RenderType GRASS_RECOVERY =
            RenderType.create(
                    "realisticfirephysics_grass_recovery",
                    DefaultVertexFormat.NEW_ENTITY,
                    VertexFormat.Mode.QUADS,
                    65536,
                    false,
                    false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_CUTOUT_SHADER)
                            .setTextureState(
                                    new TextureStateShard(
                                            TextureAtlas.LOCATION_BLOCKS, false, true))
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                            // Terrain already supplies depth; a decal must not create false edges.
                            .setWriteMaskState(COLOR_WRITE)
                            .createCompositeState(false));

    private static RenderType make(
            String name, java.util.function.Supplier<ShaderInstance> shader, boolean additive) {
        return RenderType.create(
                name,
                DefaultVertexFormat.POSITION_TEX_COLOR,
                VertexFormat.Mode.QUADS,
                65536,
                false,
                false,
                RenderType.CompositeState.builder()
                        .setShaderState(new ShaderStateShard(shader))
                        .setTransparencyState(
                                additive ? ADDITIVE_TRANSPARENCY : TRANSLUCENT_TRANSPARENCY)
                        .setDepthTestState(LEQUAL_DEPTH_TEST)
                        .setCullState(NO_CULL)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));
    }
}
