package first.rain.anticheat.util.anticheat.checks;

import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import first.rain.anticheat.config.cfg;
import first.rain.anticheat.util.anticheat.AlertManager;
import first.rain.anticheat.util.anticheat.PlayerData;
import first.rain.anticheat.util.anticheat.PlayerEligibility;

/**
 * NoSlow: sustained sprinting while using an item. Vanilla cancels sprint the
 * moment an item starts being used (eating/blocking/drawing a bow), so a player
 * that keeps the sprint flag set across many use-ticks is running a NoSlow.
 * Reads {@link PlayerData#noSlowTicks}.
 */
public class NoSlowCheck {
   private static final int FAIL_TICKS = 7;

   public void anticheatCheck(EntityPlayer player, PlayerData data) {
      if (!cfg.v.detectNoSlow) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player) || data == null) {
         return;
      }
      if (data.noSlowTicks > FAIL_TICKS) {
         AlertManager.flag(player, AlertManager.CheckType.NO_SLOW, data.noSlowTicks);
      }
   }

   public void reset() {
   }

   public void forgetPlayer(UUID uuid) {
   }

   public void retainPlayers(Set<UUID> playerIds) {
   }
}
