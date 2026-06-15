package first.rain.anticheat.util.anticheat;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import first.rain.anticheat.util.anticheat.checks.AutoBlockCheck;
import first.rain.anticheat.util.anticheat.checks.FlyCheck;
import first.rain.anticheat.util.anticheat.checks.KillauraCheck;
import first.rain.anticheat.util.anticheat.checks.LegitScaffoldCheck;
import first.rain.anticheat.util.anticheat.checks.NoSlowCheck;
import first.rain.anticheat.util.anticheat.checks.SpeedCheck;
import first.rain.anticheat.util.calibration.SampleRecorder;

public class AntiCheatData {
   /** Per-player movement signals, one instance per tracked UUID. */
   private final Map<UUID, PlayerData> playerData = new HashMap<UUID, PlayerData>();
   public AutoBlockCheck autoBlockCheck = new AutoBlockCheck();
   public LegitScaffoldCheck legitScaffoldCheck = new LegitScaffoldCheck();
   public KillauraCheck killauraCheck = new KillauraCheck();
   public NoSlowCheck noSlowCheck = new NoSlowCheck();
   public SpeedCheck speedCheck = new SpeedCheck();
   public FlyCheck flyCheck = new FlyCheck();

   public void anticheatCheck(EntityPlayer player) {
      if (!PlayerEligibility.shouldCheckPlayer(player)) {
         this.forgetPlayer(player);
         return;
      }
      PlayerData data = this.playerData.computeIfAbsent(player.func_110124_au(), (k) -> new PlayerData());
      data.update(player);
      this.autoBlockCheck.anticheatCheck(player);
      this.legitScaffoldCheck.anticheatCheck(player);
      this.killauraCheck.anticheatCheck(player);
      this.noSlowCheck.anticheatCheck(player, data);
      this.speedCheck.anticheatCheck(player, data);
      this.flyCheck.anticheatCheck(player, data);
   }

   /** Keep only currently eligible players in per-player anticheat state. */
   public void retainPlayers(Set<UUID> checkablePlayerIds, Set<UUID> realPlayerIds) {
      this.playerData.keySet().retainAll(checkablePlayerIds);
      this.autoBlockCheck.retainPlayers(checkablePlayerIds);
      this.legitScaffoldCheck.retainPlayers(checkablePlayerIds);
      this.killauraCheck.retainPlayers(checkablePlayerIds, realPlayerIds);
      this.noSlowCheck.retainPlayers(checkablePlayerIds);
      this.speedCheck.retainPlayers(checkablePlayerIds);
      this.flyCheck.retainPlayers(checkablePlayerIds);
      AlertManager.retainPlayers(checkablePlayerIds);
   }

   /** Drop all state for a player that is no longer eligible. */
   public void forgetPlayer(EntityPlayer player) {
      if (player == null) {
         return;
      }
      UUID uuid = player.func_110124_au();
      this.playerData.remove(uuid);
      this.autoBlockCheck.forgetPlayer(uuid);
      this.legitScaffoldCheck.forgetPlayer(uuid);
      this.killauraCheck.forgetPlayer(uuid);
      this.noSlowCheck.forgetPlayer(uuid);
      this.speedCheck.forgetPlayer(uuid);
      this.flyCheck.forgetPlayer(uuid);
      AlertManager.forgetPlayer(uuid);
   }

   /** Drop all per-player tracking and alert cooldowns. Call on world change / disconnect. */
   public void clearAll() {
      this.playerData.clear();
      this.autoBlockCheck.reset();
      this.legitScaffoldCheck.reset();
      this.killauraCheck.reset();
      this.noSlowCheck.reset();
      this.speedCheck.reset();
      this.flyCheck.reset();
      AlertManager.clear();
      SampleRecorder.close();
   }
}
