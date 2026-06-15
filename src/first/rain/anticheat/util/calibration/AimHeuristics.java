package first.rain.anticheat.util.calibration;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure port of {@code KillauraCheck.analyzeWindow} — the AimBasicCheck-derived
 * rotation-window heuristics. Operates on a window of absolute yaw changes and a
 * carried snap streak, returning which VL components fired and the updated
 * streak, with no {@code net.minecraft} dependency.
 *
 * Extracting it here makes the heuristic unit-testable and lets {@link ReplayHarness}
 * run it over recorded streams offline; {@code KillauraCheck} delegates to it so
 * the live behavior is identical.
 */
public final class AimHeuristics {
   /** Quantization step of observed remote rotations (360 / 256). */
   public static final float QUANTUM = 1.40625F;

   // MX addLocalVl weights.
   public static final float AIM_VL = 100.0F;
   public static final float CONSTANT_VL = 65.0F;
   public static final float SYNC_VL = 50.0F;
   public static final float SNAP_VL = 55.0F;

   private AimHeuristics() {
   }

   public static final class Fire {
      public final String reason;
      public final float vl;

      Fire(String reason, float vl) {
         this.reason = reason;
         this.vl = vl;
      }
   }

   public static final class Result {
      public final int snapStreak;
      public final List<Fire> fires;

      Result(int snapStreak, List<Fire> fires) {
         this.snapStreak = snapStreak;
         this.fires = fires;
      }
   }

   /**
    * Analyze a window of absolute yaw changes.
    *
    * @param window         per-event absolute yaw deltas (length >= 1)
    * @param prevSnapStreak the carried snap-pattern streak from the previous window
    * @return which components fired and the new snap streak
    */
   public static Result analyze(float[] window, int prevSnapStreak) {
      List<Fire> fires = new ArrayList<Fire>();
      float yawChangeFirst = window[0];
      float oldYawChange = yawChangeFirst;
      int machineKnownMovement = 0;
      int constantRotations = 0;
      int robotizedAmount = 0;
      int bigSwingUp = 0;
      int bigSwingDown = 0;

      for (float yawChange : window) {
         float robotized = Math.abs(yawChange - yawChangeFirst);
         float diffBetweenYawChanges = yawChange - oldYawChange;
         if (robotized < QUANTUM * 1.5F && yawChange > QUANTUM * 2.0F) {
            ++robotizedAmount;
         }
         if (robotized < QUANTUM && yawChange > QUANTUM * 3.0F) {
            ++machineKnownMovement;
         }
         if (robotized < QUANTUM * 0.5F && yawChange > QUANTUM * 2.5F) {
            ++constantRotations;
         }
         if (diffBetweenYawChanges > 12.0F) {
            ++bigSwingUp;
         }
         if (diffBetweenYawChanges < -12.0F) {
            ++bigSwingDown;
         }
         oldYawChange = yawChange;
      }

      if (machineKnownMovement > 8) {
         fires.add(new Fire("heuristic(aim)", AIM_VL));
      }
      if (constantRotations > 6) {
         fires.add(new Fire("heuristic(constant)", CONSTANT_VL));
      }
      if (robotizedAmount > 8) {
         fires.add(new Fire("heuristic(sync)", SYNC_VL));
      }

      int snapStreak = prevSnapStreak;
      if (bigSwingUp > 1 && bigSwingDown > 1 && bigSwingUp + bigSwingDown > 4) {
         ++snapStreak;
         if (snapStreak > 2) {
            fires.add(new Fire("pattern(snap)", SNAP_VL));
         }
      } else {
         snapStreak = 0;
      }
      return new Result(snapStreak, fires);
   }
}
