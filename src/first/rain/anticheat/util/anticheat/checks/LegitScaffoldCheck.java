package first.rain.anticheat.util.anticheat.checks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import first.rain.anticheat.config.cfg;
import first.rain.anticheat.util.RotationMath;
import first.rain.anticheat.util.ScaffoldStats;
import first.rain.anticheat.util.anticheat.AlertManager;
import first.rain.anticheat.util.anticheat.PlayerEligibility;

/**
 * LegitScaffold: bridging that is too rhythmic to be hand-placed. Two
 * independent signatures feed one cooldown-gated alert:
 *
 *  - crouch rhythm: the classic 1-2 tick crouch pulse synced to each block
 *    swing, repeated with consistent duration (the original check).
 *  - backward bridging: holding a block at a steep downward pitch while walking
 *    backward over the edge, placing on a near-fixed cadence. Caught by the
 *    coefficient of variation of the inter-placement intervals
 *    ({@link ScaffoldStats}); humans vary, scaffolds don't. This covers scaffolds
 *    that never crouch.
 *
 * Per-UUID state (previously a tangle of static maps plus an instance flag).
 */
public class LegitScaffoldCheck {
   private static final long COOLDOWN_TICKS = 60L;
   private static final float PITCH_MIN = 60.0F;

   // backward-bridging signature
   private static final float BACKWARD_OFFSET = 135.0F;
   private static final double MIN_PLACE_SPEED = 0.08D;
   private static final int INTERVAL_BUF = 6;
   private static final int BACKWARD_MIN_PLACES = 4;
   private static final double BACKWARD_MAX_CV = 0.18D;

   private static final class State {
      // crouch-rhythm signature
      long lastCrouchStart;
      long lastCrouchEnd;
      boolean wasSneaking;
      long lastSwingTick = Long.MIN_VALUE;
      final int[] crouchDurations = new int[5];
      int crouchCount;
      // backward-bridging signature
      long lastPlaceTick = Long.MIN_VALUE;
      final int[] intervals = new int[INTERVAL_BUF];
      int intervalCount;
      boolean wasSwinging;
      // shared
      long lastFlagTick = Long.MIN_VALUE;
      int vl;
   }

   private final Map<UUID, State> states = new HashMap<UUID, State>();

   public void anticheatCheck(EntityPlayer player) {
      if (!cfg.v.detectLegitScaffold) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player)) {
         this.forgetPlayer(player == null ? null : player.func_110124_au());
         return;
      }

      UUID uuid = player.func_110124_au();
      State st = this.states.computeIfAbsent(uuid, (k) -> new State());
      long tick = player.field_70173_aa;

      boolean currSneak = player.func_70093_af();
      if (currSneak && !st.wasSneaking) {
         st.lastCrouchStart = tick;
      } else if (!currSneak && st.wasSneaking) {
         st.lastCrouchEnd = tick;
         int duration = (int)(tick - st.lastCrouchStart);
         System.arraycopy(st.crouchDurations, 0, st.crouchDurations, 1, st.crouchDurations.length - 1);
         st.crouchDurations[0] = duration;
         if (st.crouchCount < st.crouchDurations.length) {
            ++st.crouchCount;
         }
      }
      st.wasSneaking = currSneak;

      boolean swinging = player.field_82175_bq && player.field_70732_aI != player.field_70733_aJ;
      if (swinging) {
         st.lastSwingTick = tick;
      }

      boolean holdingBlock = player.func_70694_bm() != null && player.func_70694_bm().func_77973_b() instanceof ItemBlock;
      boolean bridgingPose = player.field_70125_A >= PITCH_MIN && holdingBlock && player.field_70122_E;

      if (this.crouchSignature(st, tick, bridgingPose) || this.backwardSignature(player, st, tick, bridgingPose)) {
         if (tick - st.lastFlagTick >= COOLDOWN_TICKS) {
            st.lastFlagTick = tick;
            AlertManager.flag(player, AlertManager.CheckType.LEGIT_SCAFFOLD, ++st.vl);
         }
      }
   }

   /** Original signature: a quick, consistent crouch pulse synced to each swing. */
   private boolean crouchSignature(State st, long tick, boolean bridgingPose) {
      if (!bridgingPose) {
         return false;
      }
      int crouchDuration = (int)(st.lastCrouchEnd - st.lastCrouchStart);
      boolean quickCrouch = crouchDuration >= 1 && crouchDuration <= 2;
      boolean swingTiming = st.lastSwingTick >= st.lastCrouchEnd && st.lastSwingTick <= st.lastCrouchEnd + 1L;
      boolean consistent = st.crouchCount >= 3
         && st.crouchDurations[0] <= 2 && st.crouchDurations[1] <= 2 && st.crouchDurations[2] <= 2;
      return quickCrouch && swingTiming && consistent;
   }

   /** New signature: walking backward over an edge, placing on a robotic cadence. */
   private boolean backwardSignature(EntityPlayer player, State st, long tick, boolean bridgingPose) {
      boolean swinging = player.field_82175_bq && player.field_70732_aI != player.field_70733_aJ;
      boolean placeEdge = swinging && !st.wasSwinging;
      st.wasSwinging = swinging;
      if (!bridgingPose || !placeEdge) {
         return false;
      }

      double dx = player.field_70165_t - player.field_70142_S;
      double dz = player.field_70161_v - player.field_70136_U;
      double speed = Math.sqrt(dx * dx + dz * dz);
      if (speed < MIN_PLACE_SPEED) {
         return false;
      }
      float moveBearing = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float offset = RotationMath.wrapDegrees(moveBearing - player.field_70177_z);
      if (Math.abs(offset) < BACKWARD_OFFSET) { // not moving away from where they look
         return false;
      }

      if (st.lastPlaceTick != Long.MIN_VALUE) {
         int interval = (int)(tick - st.lastPlaceTick);
         if (interval > 0 && interval < 40) { // ignore long gaps between bridging bursts
            System.arraycopy(st.intervals, 0, st.intervals, 1, st.intervals.length - 1);
            st.intervals[0] = interval;
            if (st.intervalCount < st.intervals.length) {
               ++st.intervalCount;
            }
         } else {
            st.intervalCount = 0;
         }
      }
      st.lastPlaceTick = tick;

      return st.intervalCount >= BACKWARD_MIN_PLACES
         && ScaffoldStats.isRobotic(st.intervals, st.intervalCount, BACKWARD_MAX_CV);
   }

   public void reset() {
      this.states.clear();
   }

   public void forgetPlayer(UUID uuid) {
      if (uuid != null) {
         this.states.remove(uuid);
      }
   }

   public void retainPlayers(Set<UUID> playerIds) {
      this.states.keySet().retainAll(playerIds);
   }
}
