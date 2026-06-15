package first.rain.anticheat.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Coverage for the LegitScaffold interval-regularity helper. */
public class ScaffoldStatsTest {

   @Test
   void cv_constantIntervalsIsZero() {
      assertEquals(0.0D, ScaffoldStats.coefficientOfVariation(new int[]{5, 5, 5, 5}, 4), 1e-9);
   }

   @Test
   void cv_tooFewValuesIsMax() {
      assertEquals(Double.MAX_VALUE, ScaffoldStats.coefficientOfVariation(new int[]{5}, 1), 0.0D);
      assertEquals(Double.MAX_VALUE, ScaffoldStats.coefficientOfVariation(null, 0), 0.0D);
   }

   @Test
   void cv_growsWithSpread() {
      double tight = ScaffoldStats.coefficientOfVariation(new int[]{5, 6, 5, 6}, 4);
      double loose = ScaffoldStats.coefficientOfVariation(new int[]{2, 9, 4, 11}, 4);
      assertTrue(loose > tight, "looser spread should have higher CV: " + tight + " vs " + loose);
   }

   @Test
   void robotic_regularCadenceFlags() {
      // A scaffold placing every ~5 ticks with tiny jitter.
      assertTrue(ScaffoldStats.isRobotic(new int[]{5, 5, 6, 5}, 4, 0.18D));
   }

   @Test
   void robotic_humanVarianceDoesNotFlag() {
      // Irregular human placement.
      assertFalse(ScaffoldStats.isRobotic(new int[]{3, 9, 4, 12}, 4, 0.18D));
   }

   @Test
   void robotic_needsEnoughSamples() {
      assertFalse(ScaffoldStats.isRobotic(new int[]{5, 5}, 2, 0.18D));
   }
}
