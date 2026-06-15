package first.rain.anticheat.util.calibration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Pure-stream coverage for the extracted calibration components — the Phase 1b
 * "legit vs aimbot stream -> outcome" tests the {@code RotationMath} split
 * unlocked. Asserts the rotation heuristic fires on robotic input and stays
 * silent on human-like jitter, and that recorded samples round-trip exactly.
 */
public class CalibrationTest {

   private static Set<String> reasons(AimHeuristics.Result r) {
      Set<String> out = new HashSet<String>();
      for (AimHeuristics.Fire f : r.fires) {
         out.add(f.reason);
      }
      return out;
   }

   private static float[] fill(int n, float v) {
      float[] a = new float[n];
      for (int i = 0; i < n; ++i) {
         a[i] = v;
      }
      return a;
   }

   @Test
   void heuristic_constantRoboticWindowFiresAllThree() {
      // A perfectly constant large yaw delta is the textbook robotized signature.
      AimHeuristics.Result r = AimHeuristics.analyze(fill(10, 5.0F), 0);
      Set<String> fired = reasons(r);
      assertTrue(fired.contains("heuristic(aim)"), "aim should fire");
      assertTrue(fired.contains("heuristic(constant)"), "constant should fire");
      assertTrue(fired.contains("heuristic(sync)"), "sync should fire");
   }

   @Test
   void heuristic_humanJitterDoesNotFire() {
      // Small, varied, sub-threshold deltas — a human tracking target.
      float[] human = {1.0F, 2.0F, 1.0F, 3.0F, 2.0F, 1.0F, 2.0F, 1.0F, 2.0F, 1.0F};
      AimHeuristics.Result r = AimHeuristics.analyze(human, 0);
      assertTrue(r.fires.isEmpty(), "human jitter should not fire heuristics, got " + reasons(r));
      assertEquals(0, r.snapStreak);
   }

   @Test
   void heuristic_snapPatternNeedsPersistenceAcrossWindows() {
      // Both-direction big jumps each window; pattern(snap) only fires once the
      // streak exceeds 2 windows.
      float[] osc = {1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F};
      int streak = 0;
      boolean firedEarly = false;
      AimHeuristics.Result r1 = AimHeuristics.analyze(osc, streak);
      streak = r1.snapStreak;
      firedEarly |= reasons(r1).contains("pattern(snap)");
      AimHeuristics.Result r2 = AimHeuristics.analyze(osc, streak);
      streak = r2.snapStreak;
      firedEarly |= reasons(r2).contains("pattern(snap)");
      assertFalse(firedEarly, "snap must not fire in the first two windows");
      AimHeuristics.Result r3 = AimHeuristics.analyze(osc, streak);
      assertTrue(reasons(r3).contains("pattern(snap)"), "snap should fire on the third persistent window");
   }

   @Test
   void heuristic_brokenStreakResets() {
      float[] osc = {1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F, 1.0F, 20.0F};
      AimHeuristics.Result r = AimHeuristics.analyze(osc, 5);
      // calm window after a streak -> reset to 0
      AimHeuristics.Result calm = AimHeuristics.analyze(fill(10, 1.0F), r.snapStreak);
      assertEquals(0, calm.snapStreak);
   }

   @Test
   void rotationSample_roundTrips() {
      RotationSample s = new RotationSample(1234L, 10.5D, 64.0D, -20.25D, 88.5F, 12.0F,
         true, false, true, false, 3, true,
         new double[]{1.0D, 2.0D}, new double[]{64.0D, 65.0D}, new double[]{3.0D, -4.0D});
      RotationSample back = RotationSample.parse(s.toLine());
      assertNotNull(back);
      assertEquals(s.tick, back.tick);
      assertEquals(s.ax, back.ax, 1e-9);
      assertEquals(s.az, back.az, 1e-9);
      assertEquals(s.yaw, back.yaw, 1e-4);
      assertEquals(s.pitch, back.pitch, 1e-4);
      assertEquals(s.onGround, back.onGround);
      assertEquals(s.sprinting, back.sprinting);
      assertEquals(s.usingItem, back.usingItem);
      assertEquals(s.onIce, back.onIce);
      assertEquals(s.hurtTime, back.hurtTime);
      assertEquals(2, back.targetCount());
      assertEquals(2.0D, back.tx[1], 1e-9);
      assertEquals(-4.0D, back.tz[1], 1e-9);
   }

   @Test
   void rotationSample_roundTripsWithNoTargets() {
      RotationSample s = new RotationSample(7L, 0, 0, 0, 0, 0, false, false, false, false, 0, false,
         new double[0], new double[0], new double[0]);
      RotationSample back = RotationSample.parse(s.toLine());
      assertNotNull(back);
      assertEquals(0, back.targetCount());
   }

   @Test
   void rotationSample_parseRejectsGarbage() {
      assertEquals(null, RotationSample.parse("not a sample"));
      assertEquals(null, RotationSample.parse(null));
   }
}
