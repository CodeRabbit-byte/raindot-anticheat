package first.rain.anticheat.util;

/**
 * Pure helpers for the LegitScaffold timing analysis (no {@code net.minecraft}
 * dependency, so they unit-test with a plain JDK). A robotic scaffold places
 * blocks on a near-fixed cadence; humans vary. Coefficient of variation (stddev
 * / mean) of the inter-placement intervals separates the two.
 */
public final class ScaffoldStats {
   private ScaffoldStats() {
   }

   /** Population coefficient of variation of the first {@code count} values; 0 if too few or mean==0. */
   public static double coefficientOfVariation(int[] values, int count) {
      if (values == null || count < 2) {
         return Double.MAX_VALUE; // not enough data to judge -> treat as irregular
      }
      double sum = 0.0D;
      for (int i = 0; i < count; ++i) {
         sum += values[i];
      }
      double mean = sum / count;
      if (mean <= 0.0D) {
         return Double.MAX_VALUE;
      }
      double varSum = 0.0D;
      for (int i = 0; i < count; ++i) {
         double d = values[i] - mean;
         varSum += d * d;
      }
      double stddev = Math.sqrt(varSum / count);
      return stddev / mean;
   }

   /** True when the intervals are regular enough to look machine-timed. */
   public static boolean isRobotic(int[] intervals, int count, double maxCv) {
      return count >= 3 && coefficientOfVariation(intervals, count) <= maxCv;
   }
}
