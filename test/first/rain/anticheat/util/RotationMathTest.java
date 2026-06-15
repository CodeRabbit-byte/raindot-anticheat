package first.rain.anticheat.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Boundary coverage for the pure aim geometry. These are the functions the
 * Killaura heuristics depend on; a silent regression in any of them poisons
 * every rotation/movement component, so the edges (angle wrap-around, the
 * 45-degree strafe buckets, hitbox-span inclusion) are pinned explicitly.
 */
public class RotationMathTest {
   private static final float EPS = 1.0e-4F;

   // ---- wrapDegrees: result is in [-180, 180) ----

   @Test
   void wrapDegrees_identityInsideRange() {
      assertEquals(0.0F, RotationMath.wrapDegrees(0.0F), EPS);
      assertEquals(170.0F, RotationMath.wrapDegrees(170.0F), EPS);
      assertEquals(-170.0F, RotationMath.wrapDegrees(-170.0F), EPS);
   }

   @Test
   void wrapDegrees_boundariesNormalizeTo180Negative() {
      // +180 and -180 both collapse to -180 (the range is [-180, 180)).
      assertEquals(-180.0F, RotationMath.wrapDegrees(180.0F), EPS);
      assertEquals(-180.0F, RotationMath.wrapDegrees(-180.0F), EPS);
      assertEquals(-180.0F, RotationMath.wrapDegrees(540.0F), EPS);
   }

   @Test
   void wrapDegrees_fullTurnsCancel() {
      assertEquals(0.0F, RotationMath.wrapDegrees(360.0F), EPS);
      assertEquals(10.0F, RotationMath.wrapDegrees(370.0F), EPS);
      assertEquals(-10.0F, RotationMath.wrapDegrees(-370.0F), EPS);
      assertEquals(-170.0F, RotationMath.wrapDegrees(190.0F), EPS);
      assertEquals(170.0F, RotationMath.wrapDegrees(-190.0F), EPS);
   }

   @Test
   void wrapDegrees_alwaysInRangeOverSweep() {
      for (float a = -1000.0F; a <= 1000.0F; a += 0.5F) {
         float w = RotationMath.wrapDegrees(a);
         assertTrue(w >= -180.0F && w < 180.0F, "wrap(" + a + ")=" + w + " out of [-180,180)");
      }
   }

   // ---- bucketResidual: distance to nearest 45-degree bucket, max 22.5 ----

   @Test
   void bucketResidual_onBucketsIsZero() {
      for (float k = -360.0F; k <= 360.0F; k += 45.0F) {
         assertEquals(0.0F, RotationMath.bucketResidual(k), EPS, "bucket " + k);
      }
   }

   @Test
   void bucketResidual_halfwayIsMax() {
      assertEquals(22.5F, RotationMath.bucketResidual(22.5F), EPS);
      assertEquals(22.5F, RotationMath.bucketResidual(-22.5F), EPS);
      assertEquals(22.5F, RotationMath.bucketResidual(67.5F), EPS);
   }

   @Test
   void bucketResidual_isSymmetric() {
      for (float x = 0.0F; x <= 90.0F; x += 3.0F) {
         assertEquals(RotationMath.bucketResidual(x), RotationMath.bucketResidual(-x), EPS, "x=" + x);
      }
   }

   @Test
   void bucketResidual_neverExceeds22Point5() {
      for (float a = -400.0F; a <= 400.0F; a += 0.25F) {
         float r = RotationMath.bucketResidual(a);
         assertTrue(r >= 0.0F && r <= 22.5F + EPS, "residual(" + a + ")=" + r);
      }
   }

   // ---- bearingTo: vanilla yaw convention (0=+Z south, -90=+X east, 90=-X west, -180=-Z north) ----

   @Test
   void bearingTo_cardinalDirections() {
      assertEquals(0.0F, RotationMath.bearingTo(0, 0, 0, 1), EPS);     // +Z south
      assertEquals(-90.0F, RotationMath.bearingTo(0, 0, 1, 0), EPS);   // +X east
      assertEquals(90.0F, RotationMath.bearingTo(0, 0, -1, 0), EPS);   // -X west
      assertEquals(-180.0F, RotationMath.bearingTo(0, 0, 0, -1), EPS); // -Z north
   }

   @Test
   void bearingTo_isTranslationInvariant() {
      // Same relative offset from a shifted attacker yields the same bearing.
      assertEquals(RotationMath.bearingTo(0, 0, 0, 1), RotationMath.bearingTo(5, 5, 5, 6), EPS);
      assertEquals(RotationMath.bearingTo(0, 0, 1, 0), RotationMath.bearingTo(-3, 8, -2, 8), EPS);
   }

   // ---- minInsideError: 0 when yaw points inside the hitbox span, grows outside ----

   private static final double HALF = 0.4D;

   @Test
   void minInsideError_zeroWhenPointingInside() {
      // Target 5 blocks +Z; bearing is 0, half-span ~4.57 deg at that range.
      double[] tx = {0.0D};
      double[] tz = {5.0D};
      assertEquals(0.0F, RotationMath.minInsideError(0, 0, tx, tz, 1, 0.0F, HALF), EPS);
      assertEquals(0.0F, RotationMath.minInsideError(0, 0, tx, tz, 1, 4.0F, HALF), EPS); // inside span
   }

   @Test
   void minInsideError_positiveAndGrowsOutsideSpan() {
      double[] tx = {0.0D};
      double[] tz = {5.0D};
      float at10 = RotationMath.minInsideError(0, 0, tx, tz, 1, 10.0F, HALF);
      float at20 = RotationMath.minInsideError(0, 0, tx, tz, 1, 20.0F, HALF);
      assertTrue(at10 > 0.0F, "expected positive error at 10deg, got " + at10);
      assertTrue(at20 > at10, "error should grow with yaw offset: " + at10 + " -> " + at20);
   }

   @Test
   void minInsideError_growsWithDistanceForFixedOffset() {
      // Same yaw offset reads as a larger error when the target is farther
      // (its hitbox subtends a smaller angle).
      float near = RotationMath.minInsideError(0, 0, new double[]{0}, new double[]{2}, 1, 15.0F, HALF);
      float far = RotationMath.minInsideError(0, 0, new double[]{0}, new double[]{10}, 1, 15.0F, HALF);
      assertTrue(far > near, "far (" + far + ") should exceed near (" + near + ")");
   }

   @Test
   void minInsideError_skipsOverlappingPositions() {
      // Everything within 0.5 blocks horizontally -> bearing meaningless -> MAX_VALUE.
      double[] tx = {0.3D};
      double[] tz = {0.3D};
      assertEquals(Float.MAX_VALUE, RotationMath.minInsideError(0, 0, tx, tz, 1, 0.0F, HALF), 0.0F);
   }

   @Test
   void minInsideError_minimizedOverTrail() {
      // One trail entry points inside, the other does not; the min wins -> 0.
      double[] tx = {5.0D, 0.0D};
      double[] tz = {5.0D, 5.0D}; // index 1 is dead ahead (bearing 0)
      assertEquals(0.0F, RotationMath.minInsideError(0, 0, tx, tz, 2, 0.0F, HALF), EPS);
   }

   @Test
   void minInsideError_respectsSizeBound() {
      // size=1 reads only index 0 (the farther target); index 1 must be ignored.
      double[] tx = {0.0D, 0.0D};
      double[] tz = {10.0D, 5.0D};
      float size1 = RotationMath.minInsideError(0, 0, tx, tz, 1, 20.0F, HALF);
      float size2 = RotationMath.minInsideError(0, 0, tx, tz, 2, 20.0F, HALF);
      assertTrue(size1 > size2, "size=1 (" + size1 + ") should ignore the closer index-1 target (" + size2 + ")");
   }

   // ---- pitchTo: negative looks up, positive looks down ----

   @Test
   void pitchTo_signAndLevel() {
      assertEquals(0.0F, RotationMath.pitchTo(0.0D, 5.0D), EPS);     // level
      assertEquals(-45.0F, RotationMath.pitchTo(5.0D, 5.0D), EPS);   // point above eye -> look up
      assertEquals(45.0F, RotationMath.pitchTo(-5.0D, 5.0D), EPS);   // point below eye -> look down
      assertEquals(-90.0F, RotationMath.pitchTo(5.0D, 0.0D), EPS);   // straight up
   }

   // ---- insidePitchError: 0 inside the vertical hitbox span ----

   private static final double EYE = 1.62D;
   private static final double TALL = 1.8D;

   @Test
   void insidePitchError_zeroWhenAimedAtBody() {
      // Attacker eye 1.62, target standing at feetY=0 five blocks away. The body
      // spans from below (feet) to above (head) the eye, so a level pitch is inside.
      float err = RotationMath.insidePitchError(EYE, 5.0D, 0.0D, TALL, 0.0F);
      assertEquals(0.0F, err, EPS);
   }

   @Test
   void insidePitchError_positiveOutsideSpanBothEnds() {
      // Pitch far up (target is roughly level) -> outside the top edge -> positive.
      float up = RotationMath.insidePitchError(EYE, 5.0D, 0.0D, TALL, -80.0F);
      float down = RotationMath.insidePitchError(EYE, 5.0D, 0.0D, TALL, 80.0F);
      assertTrue(up > 0.0F, "looking far up should miss the body, got " + up);
      assertTrue(down > 0.0F, "looking far down should miss the body, got " + down);
   }

   @Test
   void insidePitchError_spanShrinksWithDistance() {
      // Same on-the-ground body, same pitch looking well above the head: the body
      // subtends a smaller pitch span when farther, so the fixed off-body pitch
      // reads as a larger error (the head edge approaches level as distance grows).
      float near = RotationMath.insidePitchError(EYE, 2.0D, 0.0D, TALL, -30.0F);
      float far = RotationMath.insidePitchError(EYE, 20.0D, 0.0D, TALL, -30.0F);
      assertTrue(far >= near, "far error (" + far + ") should be >= near (" + near + ")");
   }

   @Test
   void insidePitchError_overlappingIsMaxValue() {
      assertEquals(Float.MAX_VALUE, RotationMath.insidePitchError(EYE, 0.3D, 0.0D, TALL, 0.0F), 0.0F);
   }
}
