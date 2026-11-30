package dev.tonyd365.venuesound.client;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** What is on the screen this frame. Devices are drawn even when their own block isn't, as they reach further. */
final class Culling {
    private static Frustum frustum;

    private Culling() {
    }

    static void frame(Frustum f) {
        frustum = f;
    }

    /** Whether anything within {@code reach} blocks of the block may be seen. */
    static boolean visible(BlockPos pos, double reach) {
        return frustum == null || frustum.isVisible(new AABB(pos.getX() - reach, pos.getY() - reach, pos.getZ() - reach,
                pos.getX() + 1 + reach, pos.getY() + 1 + reach, pos.getZ() + 1 + reach));
    }
}
