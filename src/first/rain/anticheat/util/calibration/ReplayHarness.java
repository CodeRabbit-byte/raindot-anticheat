package first.rain.anticheat.util.calibration;

import first.rain.anticheat.util.RotationMath;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Offline replay of recorded captures (see {@link SampleRecorder}). Runs the pure
 * detection signals — the {@link AimHeuristics} rotation window analysis and the
 * movement bucket-residual statistic ({@link RotationMath#bucketResidual}) — over
 * each player's stream and reduces them to a small set of scalar features, so
 * thresholds can be read off real data instead of guessed.
 *
 * <p>Two modes:
 * <pre>
 *   java ... ReplayHarness [recording.txt]   per-player feature dump (default)
 *   java ... ReplayHarness calibrate          labeled threshold recommendations
 * </pre>
 *
 * <h2>Calibrate mode (the ground-truth loop)</h2>
 * Put captures from known-legit play under {@code config/rain-recordings/legit/}
 * and captures from known-cheating play under {@code config/rain-recordings/cheat/}
 * (capture with {@code cfg.recordSamples=true}; one player per fight is cleanest).
 * The harness extracts each player's features, then for every feature prints the
 * two distributions and the cut that best separates them
 * ({@link CalibrationReport}). Those cuts are what the live constants in
 * {@code KillauraCheck}/{@code SpeedCheck} should be set to — measured, not felt.
 *
 * <p>Pure (java.io + the calibration/math utilities only); no Minecraft.
 */
public final class ReplayHarness {
   private static final int WINDOW_SIZE = 10;
   private static final double MOVE_MIN_SPEED = 0.15D;
   private static final double MOVE_MAX_SPEED = 0.45D;
   private static final double HITBOX_HALF_WIDTH = 0.4D;
   private static final File RECORDINGS = new File("config", "rain-recordings");

   private ReplayHarness() {
   }

   /** Scalar features extracted from one player's stream — the calibration inputs. */
   public static final class Features {
      public final int samples;
      /** Rotation-heuristic fires per analyzed window (higher = more robotic). */
      public final double heuristicFireRate;
      /** Mean bucket residual over flat-run ticks (higher = movement-fix desync). */
      public final double moveResidualMean;
      /** Fraction of target ticks where yaw sat inside a hitbox (higher = lock-on). */
      public final double insideHitRatio;

      Features(int samples, double heuristicFireRate, double moveResidualMean, double insideHitRatio) {
         this.samples = samples;
         this.heuristicFireRate = heuristicFireRate;
         this.moveResidualMean = moveResidualMean;
         this.insideHitRatio = insideHitRatio;
      }
   }

   public static void main(String[] args) throws IOException {
      if (args.length > 0 && args[0].equalsIgnoreCase("calibrate")) {
         calibrate();
         return;
      }
      File file = args.length > 0 ? new File(args[0]) : newestRecording();
      if (file == null || !file.isFile()) {
         System.out.println("no recording found (pass a path, or capture one with cfg recordSamples)");
         return;
      }
      System.out.println("replaying: " + file.getPath());
      Map<String, List<RotationSample>> byPlayer = load(file);
      if (byPlayer.isEmpty()) {
         System.out.println("no parseable samples");
         return;
      }
      for (Map.Entry<String, List<RotationSample>> e : byPlayer.entrySet()) {
         Features f = extract(e.getValue());
         System.out.println();
         System.out.println("player " + e.getKey() + "  (" + f.samples + " samples)");
         System.out.printf("  heuristic fire rate: %.3f / window%n", f.heuristicFireRate);
         System.out.printf("  move residual mean : %.2f%s%n", f.moveResidualMean, (char)176);
         System.out.printf("  inside-hitbox ratio: %.0f%%%n", 100.0 * f.insideHitRatio);
      }
   }

   /** Reduce one player's recorded stream to the scalar calibration features. */
   public static Features extract(List<RotationSample> samples) {
      float lastYaw = 0.0F;
      boolean hasLast = false;
      int snapStreak = 0;
      List<Float> window = new ArrayList<Float>();
      int windows = 0;
      int fires = 0;

      double residualSum = 0.0D;
      int residualSamples = 0;
      int insideSamples = 0;
      int insideHits = 0;

      RotationSample prev = null;
      for (RotationSample s : samples) {
         if (hasLast) {
            float yawChange = Math.abs(RotationMath.wrapDegrees(s.yaw - lastYaw));
            if (yawChange != 0.0F) {
               window.add(yawChange);
               if (window.size() >= WINDOW_SIZE) {
                  float[] arr = new float[window.size()];
                  for (int i = 0; i < arr.length; ++i) {
                     arr[i] = window.get(i);
                  }
                  AimHeuristics.Result r = AimHeuristics.analyze(arr, snapStreak);
                  snapStreak = r.snapStreak;
                  fires += r.fires.size();
                  ++windows;
                  window.clear();
               }
            }
         }
         lastYaw = s.yaw;
         hasLast = true;

         if (prev != null && prev.tick + 1 == s.tick && !s.onIce && s.hurtTime == 0) {
            double dx = s.ax - prev.ax;
            double dz = s.az - prev.az;
            double speed = Math.sqrt(dx * dx + dz * dz);
            boolean flat = Math.abs(s.ay - prev.ay) < 0.001D;
            if (flat && speed >= MOVE_MIN_SPEED && speed <= MOVE_MAX_SPEED) {
               float moveBearing = (float)Math.toDegrees(Math.atan2(-dx, dz));
               float offset = RotationMath.wrapDegrees(moveBearing - s.yaw);
               residualSum += RotationMath.bucketResidual(offset);
               ++residualSamples;
            }
         }

         if (s.targetCount() > 0) {
            float err = RotationMath.minInsideError(s.ax, s.az, s.tx, s.tz, s.targetCount(), s.yaw, HITBOX_HALF_WIDTH);
            if (err != Float.MAX_VALUE) {
               ++insideSamples;
               if (err <= AimHeuristics.QUANTUM) {
                  ++insideHits;
               }
            }
         }
         prev = s;
      }

      double fireRate = windows > 0 ? (double)fires / windows : 0.0D;
      double residualMean = residualSamples > 0 ? residualSum / residualSamples : 0.0D;
      double insideRatio = insideSamples > 0 ? (double)insideHits / insideSamples : 0.0D;
      return new Features(samples.size(), fireRate, residualMean, insideRatio);
   }

   /** Labeled mode: compare legit/ vs cheat/ captures and recommend thresholds. */
   private static void calibrate() throws IOException {
      List<Features> legit = featuresFromDir(new File(RECORDINGS, "legit"));
      List<Features> cheat = featuresFromDir(new File(RECORDINGS, "cheat"));
      System.out.println("calibration: " + legit.size() + " legit player-streams, "
         + cheat.size() + " cheat player-streams");
      if (legit.isEmpty() || cheat.isEmpty()) {
         System.out.println("need captures under both " + RECORDINGS.getPath()
            + "/legit/ and /cheat/ — capture with cfg.recordSamples=true, then sort by hand.");
         return;
      }
      reportFeature("heuristic fire rate", legit, cheat, (f) -> f.heuristicFireRate);
      reportFeature("move residual mean", legit, cheat, (f) -> f.moveResidualMean);
      reportFeature("inside-hitbox ratio", legit, cheat, (f) -> f.insideHitRatio);
   }

   private interface Selector {
      double get(Features f);
   }

   private static void reportFeature(String name, List<Features> legit, List<Features> cheat, Selector sel) {
      double[] l = column(legit, sel);
      double[] c = column(cheat, sel);
      CalibrationReport.Threshold t = CalibrationReport.bestThreshold(l, c, true);
      System.out.println();
      System.out.println(name + ":");
      System.out.println("  legit  " + CalibrationReport.stats(l));
      System.out.println("  cheat  " + CalibrationReport.stats(c));
      System.out.println("  recommend flag when value " + (t == null ? "(insufficient data)" : t));
   }

   private static double[] column(List<Features> rows, Selector sel) {
      double[] out = new double[rows.size()];
      for (int i = 0; i < rows.size(); ++i) {
         out[i] = sel.get(rows.get(i));
      }
      return out;
   }

   private static List<Features> featuresFromDir(File dir) throws IOException {
      List<Features> out = new ArrayList<Features>();
      File[] files = dir.listFiles();
      if (files == null) {
         return out;
      }
      for (File f : files) {
         if (!f.isFile()) {
            continue;
         }
         for (List<RotationSample> stream : load(f).values()) {
            if (!stream.isEmpty()) {
               out.add(extract(stream));
            }
         }
      }
      return out;
   }

   private static Map<String, List<RotationSample>> load(File file) throws IOException {
      Map<String, List<RotationSample>> byPlayer = new LinkedHashMap<String, List<RotationSample>>();
      try (BufferedReader in = new BufferedReader(new FileReader(file))) {
         String line;
         while ((line = in.readLine()) != null) {
            int colon = line.indexOf(':');
            if (colon < 0) {
               continue;
            }
            String playerId = line.substring(0, colon);
            RotationSample sample = RotationSample.parse(line.substring(colon + 1));
            if (sample == null) {
               continue;
            }
            byPlayer.computeIfAbsent(playerId, (k) -> new ArrayList<RotationSample>()).add(sample);
         }
      }
      return byPlayer;
   }

   private static File newestRecording() {
      File[] files = RECORDINGS.listFiles();
      if (files == null) {
         return null;
      }
      File newest = null;
      for (File f : files) {
         if (f.isFile() && (newest == null || f.lastModified() > newest.lastModified())) {
            newest = f;
         }
      }
      return newest;
   }
}
