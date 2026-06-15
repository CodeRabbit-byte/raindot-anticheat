package first.rain.anticheat.util.calibration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Coverage for the threshold finder — the piece that turns labeled legit/cheat
 * feature samples into a recommended cut. Pins perfect separation, the
 * higher/lower direction, overlap behavior, and the empty-input guard.
 */
public class CalibrationReportTest {
   private static final double EPS = 1.0e-9D;

   @Test
   void stats_basic() {
      CalibrationReport.Stats s = CalibrationReport.stats(new double[]{2.0D, 4.0D, 6.0D});
      assertEquals(3, s.count);
      assertEquals(2.0D, s.min, EPS);
      assertEquals(6.0D, s.max, EPS);
      assertEquals(4.0D, s.mean, EPS);
   }

   @Test
   void stats_emptyIsCountZero() {
      assertEquals(0, CalibrationReport.stats(new double[0]).count);
      assertEquals(0, CalibrationReport.stats(null).count);
   }

   @Test
   void bestThreshold_perfectSeparationHigherSuspicious() {
      double[] legit = {1.0D, 2.0D, 3.0D};
      double[] cheat = {10.0D, 11.0D, 12.0D};
      CalibrationReport.Threshold t = CalibrationReport.bestThreshold(legit, cheat, true);
      assertTrue(t.value > 3.0D && t.value < 10.0D, "cut should land in the gap, got " + t.value);
      assertEquals(1.0D, t.truePositiveRate, EPS);
      assertEquals(0.0D, t.falsePositiveRate, EPS);
      assertEquals(1.0D, t.youden, EPS);
   }

   @Test
   void bestThreshold_perfectSeparationLowerSuspicious() {
      // Cheat values are LOWER here (e.g. a feature where small = robotic).
      double[] legit = {10.0D, 11.0D, 12.0D};
      double[] cheat = {1.0D, 2.0D, 3.0D};
      CalibrationReport.Threshold t = CalibrationReport.bestThreshold(legit, cheat, false);
      assertTrue(t.value > 3.0D && t.value < 10.0D, "cut should land in the gap, got " + t.value);
      assertEquals(1.0D, t.youden, EPS);
   }

   @Test
   void bestThreshold_overlapDoesNotReachPerfect() {
      double[] legit = {1.0D, 2.0D, 3.0D, 8.0D};
      double[] cheat = {4.0D, 5.0D, 6.0D, 2.0D};
      CalibrationReport.Threshold t = CalibrationReport.bestThreshold(legit, cheat, true);
      assertTrue(t.youden > 0.0D && t.youden < 1.0D, "overlapping groups can't separate perfectly: " + t.youden);
   }

   @Test
   void bestThreshold_emptyGroupIsNull() {
      assertNull(CalibrationReport.bestThreshold(new double[0], new double[]{1.0D}, true));
      assertNull(CalibrationReport.bestThreshold(new double[]{1.0D}, new double[0], true));
      assertNull(CalibrationReport.bestThreshold(null, null, true));
   }
}
