package first.rain.anticheat.util.anticheat;

import first.rain.anticheat.Rain;
import first.rain.anticheat.config.cfg;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;

/**
 * Central sink for check flags. The first flag marks a player and emits one
 * chat/flash alert. Later failures are intentionally silent; the Tab-list
 * marker becomes the reminder.
 */
public final class AlertManager {
   public enum CheckType {
      AUTO_BLOCK("AutoBlock"),
      LEGIT_SCAFFOLD("LegitScaffold"),
      KILLAURA("Killaura"),
      NO_SLOW("NoSlow"),
      SPEED("Speed"),
      FLY("Fly");

      private final String displayName;

      CheckType(String displayName) {
         this.displayName = displayName;
      }

      public String displayName() {
         return this.displayName;
      }
   }

   public static final class MarkedPlayer {
      public final UUID uuid;
      public final String name;
      public final CheckType check;
      public final int vl;
      public final long tick;
      /** Tick of the most recent violation; refreshed on re-flag, used for decay. */
      public long lastViolationTick;

      private MarkedPlayer(UUID uuid, String name, CheckType check, int vl, long tick) {
         this.uuid = uuid;
         this.name = name;
         this.check = check;
         this.vl = vl;
         this.tick = tick;
         this.lastViolationTick = tick;
      }
   }

   private static final Map<UUID, MarkedPlayer> markedPlayers = new HashMap<UUID, MarkedPlayer>();

   private AlertManager() {
   }

   public static void flag(EntityPlayer player, CheckType check, int vl) {
      Minecraft mc = Minecraft.func_71410_x();
      if (player == null || mc.field_71441_e == null) {
         return;
      }
      if (!PlayerEligibility.shouldCheckPlayer(player)) {
         forgetPlayer(player.func_110124_au());
         return;
      }

      UUID uuid = player.func_110124_au();
      long now = mc.field_71441_e.func_82737_E();
      MarkedPlayer existing = markedPlayers.get(uuid);
      if (existing != null) {
         // Already marked: keep the original alert, just refresh the decay clock
         // so an actively-cheating player's mark never expires.
         existing.lastViolationTick = now;
         return;
      }

      markedPlayers.put(uuid, new MarkedPlayer(uuid, player.func_70005_c_(), check, vl, now));
      Rain.addMessage(
         EnumChatFormatting.DARK_GRAY + "[" + EnumChatFormatting.WHITE + "AntiCheat" + EnumChatFormatting.DARK_GRAY + "] "
            + EnumChatFormatting.WHITE + player.func_70005_c_()
            + EnumChatFormatting.GRAY + " flagged "
            + EnumChatFormatting.AQUA + check.displayName()
            + EnumChatFormatting.GRAY + " (VL: " + EnumChatFormatting.WHITE + vl + EnumChatFormatting.GRAY + ")");
      FlashNotification.trigger();
   }

   public static boolean isMarked(UUID uuid) {
      return uuid != null && markedPlayers.containsKey(uuid);
   }

   public static boolean hasMarkedPlayers() {
      return !markedPlayers.isEmpty();
   }

   public static Set<UUID> markedPlayerIds() {
      return Collections.unmodifiableSet(new HashSet<UUID>(markedPlayers.keySet()));
   }

   /**
    * Drop marks whose last violation is older than the configured decay window,
    * so a transient false positive (or a player who stopped cheating) clears
    * itself and becomes checkable again. No-op when decay is disabled.
    */
   public static void expire(long currentTick) {
      if (!cfg.v.markDecayEnabled || markedPlayers.isEmpty()) {
         return;
      }
      long maxAge = cfg.v.markDecayTicks;
      Iterator<MarkedPlayer> it = markedPlayers.values().iterator();
      while (it.hasNext()) {
         MarkedPlayer m = it.next();
         if (currentTick - m.lastViolationTick > maxAge) {
            it.remove();
         }
      }
   }

   /** Manual unmark of every player (keybind). Returns how many were cleared. */
   public static int unmarkAll() {
      int n = markedPlayers.size();
      markedPlayers.clear();
      return n;
   }

   /** Drop all marked players. Call on world change / disconnect. */
   public static void clear() {
      markedPlayers.clear();
   }

   public static void forgetPlayer(UUID uuid) {
      if (uuid != null) {
         markedPlayers.remove(uuid);
      }
   }

   public static void retainPlayers(Set<UUID> playerIds) {
      // Marked players intentionally survive until world unload, even if they
      // temporarily leave tab or stop being checkable.
   }
}
