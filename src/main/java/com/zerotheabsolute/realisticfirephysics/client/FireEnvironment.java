package com.zerotheabsolute.realisticfirephysics.client;

import com.zerotheabsolute.realisticfirephysics.RealisticFirePhysics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Combustion density is refreshed at four hertz, independently of audio mute and visibility. */
@EventBusSubscriber(modid = RealisticFirePhysics.MOD_ID, value = Dist.CLIENT)
public final class FireEnvironment {
    static final FireActivity ACTIVITY = new FireActivity();
    static final int UPDATE_TICKS = 5;
    private static ClientLevel owner;
    private static int remaining;

    private FireEnvironment() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (owner != mc.level) {
            owner = mc.level;
            reset();
        }
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        if (remaining-- > 0) return;
        remaining = UPDATE_TICKS - 1;
        var listener = mc.gameRenderer.getMainCamera().getPosition();
        ACTIVITY.begin(listener.x, listener.y, listener.z, mc.level.getGameTime() / 20.0);
        FireClient.collectActivity(ACTIVITY);
        StructureFireClient.collectActivity(ACTIVITY);
        TimberAudioSources.collect(mc.level, ACTIVITY);
        ACTIVITY.finish();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        owner = null;
        reset();
    }

    static void reset() {
        ACTIVITY.clear();
        remaining = 0;
    }
}
