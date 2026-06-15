package first.rain.anticheat.util;

/**
 * Pure aim/rotation geometry, free of any {@code net.minecraft} dependency so
 * it can be unit-tested with plain {@code javac} (no remapped Minecraft jar on
 * the classpath). {@link first.rain.anticheat.util.anticheat.checks.KillauraCheck}
 * delegates its angle math here; behavior is identical.
 *
 * Angle conventions match vanilla 1.8.9: yaw in degrees, the bearing formula is
 * the {@code faceEntity} form {@code atan2(dz, dx) * 180/PI - 90}.
 */
public final class RotationMath {
   private RotationMath() {
   }

   /** Wrap an angle to (-180, 180]. */
   public static float wrapDegrees(float angle) {
      angle %= 360.0F;
      if (angle >= 180.0F) {
         angle -= 360.0F;
      }
      if (angle < -180.0F) {
         angle += 360.0F;
      }
      return angle;
   }

   /** Distance (deg) from an angle to the nearest multiple of 45 — the legal strafe offsets. */
   public static float bucketResidual(float offset) {
      float nearest = 45.0F * Math.round(offset / 45.0F);
      return Math.abs(wrapDegrees(offset - nearest));
   }

   /** Yaw bearing from an attacker position to a world position (vanilla faceEntity formula). */
   public static float bearingTo(double ax, double az, double x, double z) {
      double dx = x - ax;
      double dz = z - az;
      return (float)(Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
   }

   /**
    * Pitch (deg) needed to look from an eye at {@code dy} vertical offset and
    * {@code horizDist} horizontal distance onto a point. Vanilla convention:
    * negative pitch looks up, positive looks down, so a point above the eye
    * (dy &gt; 0) yields a negative pitch.
    */
   public static float pitchTo(double dy, double horizDist) {
      return (float)(-Math.toDegrees(Math.atan2(dy, horizDist)));
   }

   /**
    * Angular distance (deg) from {@code pitch} to the VERTICAL hitbox span of a
    * target — 0 when the pitch points somewhere between the target's feet and the
    * top of its head. Mirrors {@link #minInsideError} but for the pitch axis, so
    * a "silent" rotation can be tested for being locked in 2D (yaw inside the
    * horizontal span AND pitch inside the vertical span), not just in yaw.
    *
    * @param attackerEyeY eye height of the attacker (posY + eye offset)
    * @param horizDist    horizontal distance to the target (blocks); &lt;0.5 is meaningless
    * @param targetFeetY  the target's foot Y (posY)
    * @param targetHeight the target's bounding-box height (~1.8 standing)
    * @param pitch        the observed pitch (deg)
    * @return 0 inside the span, otherwise the distance to the nearer edge
    */
   public static float insidePitchError(double attackerEyeY, double horizDist,
      double targetFeetY, double targetHeight, float pitch) {
      if (horizDist < 0.5D) {
         return Float.MAX_VALUE;
      }
      float pBottom = pitchTo(targetFeetY - attackerEyeY, horizDist);
      float pTop = pitchTo(targetFeetY + targetHeight - attackerEyeY, horizDist);
      float lo = Math.min(pTop, pBottom);
      float hi = Math.max(pTop, pBottom);
      if (pitch < lo) {
         return lo - pitch;
      }
      if (pitch > hi) {
         return pitch - hi;
      }
      return 0.0F;
   }

   /**
    * Angular distance (deg) from the given yaw to the OUTSIDE of a target's
    * horizontal hitbox span — 0 means the yaw points inside the hitbox.
    * Minimized over the target's recent positions (tx/tz, valid for indices
    * 0..size-1) so network latency and the ~1-tick rotation interpolation lag
    * can't manufacture error. {@code halfWidth} is the half hitbox width plus
    * margin (blocks). Positions within 0.5 blocks horizontally are skipped
    * (bearing meaningless when overlapping). Returns {@link Float#MAX_VALUE}
    * when no position qualifies.
    */
   public static float minInsideError(double ax, double az, double[] tx, double[] tz, int size,
      float yaw, double halfWidth) {
      float best = Float.MAX_VALUE;
      for (int i = 0; i < size; ++i) {
         double dx = tx[i] - ax;
         double dz = tz[i] - az;
         double horizDist = Math.sqrt(dx * dx + dz * dz);
         if (horizDist < 0.5D) { // overlapping — bearing is meaningless
            continue;
         }
         float bearing = (float)(Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
         float err = Math.abs(wrapDegrees(yaw - bearing));
         float halfSpan = (float)Math.toDegrees(Math.atan2(halfWidth, horizDist));
         best = Math.min(best, Math.max(0.0F, err - halfSpan));
      }
      return best;
   }
}
