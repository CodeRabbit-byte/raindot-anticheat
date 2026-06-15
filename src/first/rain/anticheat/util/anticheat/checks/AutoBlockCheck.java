package first.rain.anticheat.util.anticheat.checks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import first.rain.anticheat.Rain;
import first.rain.anticheat.config.cfg;
import first.rain.anticheat.util.anticheat.AlertManager;
import first.rain.anticheat.util.anticheat.PlayerEligibility;

/**
 * AutoBlock: a sword block held unbroken across multiple distinct attacks.
 *
 * The old check flagged any 10 ticks where a swing overlapped a block, which a
 * legit blockhitter (who taps block between hits) can incidentally trip. This
 * version requires the block state to stay continuously true (never dropping for
 * even one tick) while several separate swings land inside it — a human tapping
 * block between hits breaks the streak, so swings-per-unbroken-block stays low.
 *
 * Limitation: a player who literally holds block the whole time while spamming
 * attacks is indistinguishable observer-side; this trades that rare case for far
 * fewer false flags on normal blockhitting.
 */
public class AutoBlockCheck {
   /** The block must stay unbroken at least this long before it can flag. */
   private static final int MIN_BLOCK_TICKS = 18;
   /** Distinct swings that must occur inside one unbroken block. */
   private static final int MIN_SWINGS = 3;

   private static final class State {
      int blockTicks;
      int swingsInBlock;
      boolean wasSwinging;
      boolean flagged;
   }

   private final Map<UUID, State> states = new HashMap<UUID, State>();

   public void anticheatCheck(EntityPlayer player) {
      if (!cfg.v.detectAutoBlock) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player)) {
         this.forgetPlayer(player == null ? null : player.func_110124_au());
         return;
      }

      UUID uuid = player.func_110124_au();
      boolean blocking = player.func_70632_aY();
      boolean swinging = player.field_82175_bq;

      if (!blocking) {
         this.states.remove(uuid);
         return;
      }

      State st = this.states.computeIfAbsent(uuid, (k) -> new State());
      ++st.blockTicks;
      if (swinging && !st.wasSwinging) { // rising edge = a new attack inside this block
         ++st.swingsInBlock;
      }
      st.wasSwinging = swinging;

      if (cfg.v.debugMessages && st.blockTicks > 5) {
         Rain.addMessage(EnumChatFormatting.YELLOW + "[AntiCheat]: " + EnumChatFormatting.WHITE
            + player.func_70005_c_() + " AutoBlock block=" + st.blockTicks + " swings=" + st.swingsInBlock);
      }

      if (st.blockTicks >= MIN_BLOCK_TICKS && st.swingsInBlock >= MIN_SWINGS && !st.flagged) {
         st.flagged = true;
         AlertManager.flag(player, AlertManager.CheckType.AUTO_BLOCK, st.swingsInBlock);
      }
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
