package dev.tonyd365.venuesound.cable;

import net.minecraft.world.phys.Vec3;

/** Where a player's hand and a carried wired mic are, shared by the server simulation and the renderer. */
public final class CableMath {

    private CableMath() {
    }

    /** The point a dragged cable is held at: in front of the eyes, a little low and to the right. */
    public static Vec3 hold(Vec3 eye, float yawDeg, float pitchDeg) {
        double yaw = Math.toRadians(yawDeg), pitch = Math.toRadians(pitchDeg);
        Vec3 look = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return eye.add(look.scale(0.7)).add(right.scale(0.25)).subtract(0, 0.35, 0);
    }

    /** The bottom of a wired mic carried in the right hand (where its cable comes out). */
    public static Vec3 mic(Vec3 feet, float bodyYawDeg, boolean crouching) {
        double yaw = Math.toRadians(bodyYawDeg);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return feet.add(0, crouching ? 0.85 : 1.0, 0).add(forward.scale(0.32)).add(right.scale(0.36));
    }

    /** The mic's axis (bottom to grille), pointing up and forward toward the mouth. */
    public static Vec3 micAxis(float bodyYawDeg) {
        double yaw = Math.toRadians(bodyYawDeg);
        return new Vec3(-Math.sin(yaw) * 0.35, 1, Math.cos(yaw) * 0.35).normalize();
    }
}
