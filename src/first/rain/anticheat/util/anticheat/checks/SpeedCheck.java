package first.rain.anticheat.util.anticheat.checks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import first.rain.anticheat.config.cfg;
import first.rain.anticheat.util.anticheat.AlertManager;
import first.rain.anticheat.util.anticheat.PlayerData;
import first.rain.anticheat.util.anticheat.PlayerEligibility;

/**
 * Speed: horizontal ground speed sustained above what a vanilla sprint can
 * produce. Deliberately conservative — observer-side speed is noisy (server
 * position correction, lag, knockback, ice), so it requires many consecutive
 * flat, non-knockback, non-ice ground ticks over the cap before flagging.
 *
 * Reads {@link PlayerData#avgHorizontalSpeed} — the cadence-normalized speed,
 * averaged over a window of client ticks — rather than the raw per-tick delta.
 * That removes the packet-batching sawtooth (interpolation spikes that tripped
 * the cap, and stale-tick zeros that broke the streak), so the same cap and
 * streak length behave consistently across server TPS. Thresholds remain
 * calibration candidates (see ReplayHarness).
 */
public class SpeedCheck {
   /** Vanilla sprint tops out near 0.28 b/t on flat ground; allow margin for lag. */
   private static final double SPEED_CAP = 0.36D;
   private static final int FAIL_TICKS = 8;
   private static final int DECAY = 2;

   private final Map<UUID, Integer> overTicks = new HashMap<UUID, Integer>();

   public void anticheatCheck(EntityPlayer player, PlayerData data) {
      if (!cfg.v.detectSpeed) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player) || data == null) {
         this.forgetPlayer(player == null ? null : player.func_110124_au());
         return;
      }

      UUID uuid = player.func_110124_au();
      boolean clean = data.onGround && player.field_70737_aN == 0 && player.field_70154_o == null
         && !onIce(player) && data.avgHorizontalSpeed > SPEED_CAP;
      if (clean) {
         int ticks = this.overTicks.getOrDefault(uuid, 0) + 1;
         this.overTicks.put(uuid, ticks);
         if (ticks >= FAIL_TICKS) {
            AlertManager.flag(player, AlertManager.CheckType.SPEED, ticks);
         }
      } else {
         int ticks = this.overTicks.getOrDefault(uuid, 0) - DECAY;
         if (ticks <= 0) {
            this.overTicks.remove(uuid);
         } else {
            this.overTicks.put(uuid, ticks);
         }
      }
   }

   private static boolean onIce(EntityPlayer player) {
      Minecraft mc = Minecraft.func_71410_x();
      if (mc.field_71441_e == null) {
         return false;
      }
      Block ground = mc.field_71441_e.func_180495_p(
         new BlockPos(player.field_70165_t, player.field_70163_u - 0.5D, player.field_70161_v)).func_177230_c();
      return ground == Blocks.field_150432_aD || ground == Blocks.field_150403_cj;
   }

   public void reset() {
      this.overTicks.clear();
   }

   public void forgetPlayer(UUID uuid) {
      if (uuid != null) {
         this.overTicks.remove(uuid);
      }
   }

   public void retainPlayers(Set<UUID> playerIds) {
      this.overTicks.keySet().retainAll(playerIds);
   }
}
