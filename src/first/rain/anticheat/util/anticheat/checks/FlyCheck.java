package first.rain.anticheat.util.anticheat.checks;

import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import first.rain.anticheat.config.cfg;
import first.rain.anticheat.util.anticheat.AlertManager;
import first.rain.anticheat.util.anticheat.PlayerData;
import first.rain.anticheat.util.anticheat.PlayerEligibility;

/**
 * Fly/Glide: hovering in the air with near-zero vertical motion for longer than
 * a vanilla fall/jump arc allows. {@link PlayerData#hoverTicks} already excludes
 * water, ladders and vehicles; this check just gates on the streak length, which
 * a normal jump (always accelerating downward) can never reach.
 */
public class FlyCheck {
   private static final int FAIL_TICKS = 12;

   public void anticheatCheck(EntityPlayer player, PlayerData data) {
      if (!cfg.v.detectFly) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player) || data == null) {
         return;
      }
      if (data.hoverTicks > FAIL_TICKS) {
         AlertManager.flag(player, AlertManager.CheckType.FLY, data.hoverTicks);
      }
   }

   public void reset() {
   }

   public void forgetPlayer(UUID uuid) {
   }

   public void retainPlayers(Set<UUID> playerIds) {
   }
}
