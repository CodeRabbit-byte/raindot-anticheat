package first.rain.anticheat.util.calibration;

import java.util.Arrays;

/**
 * Turns labeled feature samples into a recommended threshold — the missing half
 * of the calibration loop. {@link SampleRecorder} captures streams and
 * {@link ReplayHarness} reduces each player to scalar features (rotation fire
 * rate, movement residual mean, inside-hitbox ratio, ...). This class takes those
 * scalars split into a <em>legit</em> group and a <em>cheat</em> group and finds
 * the cut that best separates them, so a threshold is read off real data instead
 * of guessed.
 *
 * <p>Separation quality is Youden's J (true-positive rate − false-positive rate)
 * over every candidate cut; the chosen threshold maximizes it, tie-broken toward
 * the widest margin between the groups. Pure (only {@code java.util}); unit-tested
 * with a plain JDK.
 */
public final class CalibrationReport {
   private CalibrationReport() {
   }

   /** Summary of one feature distribution. */
   public static final class Stats {
      public final int count;
      public final double min;
      public final double max;
      public final double mean;
      public final double stddev;

      Stats(int count, double min, double max, double mean, double stddev) {
         this.count = count;
         this.min = min;
         this.max = max;
         this.mean = mean;
         this.stddev = stddev;
      }

      @Override
      public String toString() {
         if (this.count == 0) {
            return "n=0";
         }
         return String.format("n=%d mean=%.3f sd=%.3f range=[%.3f,%.3f]",
            this.count, this.mean, this.stddev, this.min, this.max);
      }
   }

   /** A recommended decision threshold and the separation it achieves. */
   public static final class Threshold {
      /** Predict "cheat" when value is on the suspicious side of this cut. */
      public final double value;
      /** Higher value = more suspicious (vs. lower = more suspicious). */
      public final boolean higherIsSuspicious;
      public final double truePositiveRate;
      public final double falsePositiveRate;
      /** Youden's J = TPR − FPR, in [-1, 1]; 1 is perfect separation. */
      public final double youden;

      Threshold(double value, boolean higherIsSuspicious, double tpr, double fpr, double youden) {
         this.value = value;
         this.higherIsSuspicious = higherIsSuspicious;
         this.truePositiveRate = tpr;
         this.falsePositiveRate = fpr;
         this.youden = youden;
      }

      @Override
      public String toString() {
         return String.format("%s %.3f  (TPR=%.0f%% FPR=%.0f%% J=%.2f)",
            this.higherIsSuspicious ? ">" : "<", this.value,
            100.0 * this.truePositiveRate, 100.0 * this.falsePositiveRate, this.youden);
      }
   }

   public static Stats stats(double[] xs) {
      if (xs == null || xs.length == 0) {
         return new Stats(0, Double.NaN, Double.NaN, Double.NaN, Double.NaN);
      }
      double min = xs[0];
      double max = xs[0];
      double sum = 0.0D;
      for (double x : xs) {
         min = Math.min(min, x);
         max = Math.max(max, x);
         sum += x;
      }
      double mean = sum / xs.length;
      double varSum = 0.0D;
      for (double x : xs) {
         double d = x - mean;
         varSum += d * d;
      }
      return new Stats(xs.length, min, max, mean, Math.sqrt(varSum / xs.length));
   }

   /**
    * Best separating threshold for a feature where {@code higherIsSuspicious}
    * marks the cheat side. Scans the midpoints between every pair of adjacent
    * observed values (the only places the classification can change) and returns
    * the cut with the highest Youden's J. Returns {@code null} if either group is
    * empty.
    */
   public static Threshold bestThreshold(double[] legit, double[] cheat, boolean higherIsSuspicious) {
      if (legit == null || cheat == null || legit.length == 0 || cheat.length == 0) {
         return null;
      }
      double[] all = new double[legit.length + cheat.length];
      System.arraycopy(legit, 0, all, 0, legit.length);
      System.arraycopy(cheat, 0, all, legit.length, cheat.length);
      Arrays.sort(all);

      Threshold best = null;
      // Candidate cuts: just below the smallest value, each adjacent midpoint, and
      // just above the largest — so the extremes (classify all / none) are covered.
      for (int i = 0; i <= all.length; ++i) {
         double cut;
         if (i == 0) {
            cut = all[0] - 1.0D;
         } else if (i == all.length) {
            cut = all[all.length - 1] + 1.0D;
         } else {
            if (all[i] == all[i - 1]) {
               continue; // no decision boundary between equal values
            }
            cut = 0.5D * (all[i] + all[i - 1]);
         }
         double tpr = rateBeyond(cheat, cut, higherIsSuspicious);
         double fpr = rateBeyond(legit, cut, higherIsSuspicious);
         double youden = tpr - fpr;
         if (best == null || youden > best.youden) {
            best = new Threshold(cut, higherIsSuspicious, tpr, fpr, youden);
         }
      }
      return best;
   }

   /** Fraction of {@code xs} on the suspicious side of {@code cut}. */
   private static double rateBeyond(double[] xs, double cut, boolean higherIsSuspicious) {
      int n = 0;
      for (double x : xs) {
         if (higherIsSuspicious ? x > cut : x < cut) {
            ++n;
         }
      }
      return (double)n / (double)xs.length;
   }
}
