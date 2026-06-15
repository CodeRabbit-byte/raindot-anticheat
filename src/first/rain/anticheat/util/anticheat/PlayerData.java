package first.rain.anticheat.util.anticheat;

import net.minecraft.entity.player.EntityPlayer;

/**
 * Per-player movement signals, recomputed once per tick. One instance is kept
 * per tracked UUID (see {@link AntiCheatData}); the NoSlow/Speed/Fly checks read
 * these counters rather than recomputing the same deltas. Earlier this was a
 * single shared instance whose fields were never read — it now carries real,
 * per-player state.
 *
 * <h2>Cadence normalization</h2>
 * Remote player motion is observer-side: positions only advance when a movement
 * packet arrives, and {@link net.minecraft.client.entity.EntityOtherPlayerMP}
 * interpolates each one over ~3 client ticks. On a lagging or batching server
 * that produces a 3-ticks-of-motion / N-ticks-of-stillness sawtooth, so a single
 * client tick's delta is meaningless — it is either a spike (false Speed flag) or
 * a zero (broken Speed streak, false Fly hover). The fix is to measure over a
 * fixed window of <em>client</em> ticks, which run at a stable 20 Hz wall-clock
 * regardless of server TPS: the windowed mean horizontal distance is the true
 * ground speed in blocks/tick, and the windowed net vertical displacement tells
 * real hovering apart from a fall that merely looks still between packets.
 */
public class PlayerData {
   /** An air tick counts toward hovering only if per-tick vertical motion is below this. */
   private static final double HOVER_DY = 0.08D;
   /** Client ticks averaged for cadence-normalized speed / vertical displacement. */
   private static final int WINDOW = 10;
   /** Max net vertical travel over the window for an air streak to still count as a hover. */
   private static final double HOVER_NET_DY = 0.30D;

   /** Instantaneous horizontal speed this tick (blocks/tick) — noisy under lag. */
   public double horizontalSpeed;
   /** Cadence-normalized horizontal speed: mean per-tick distance over {@link #WINDOW}. */
   public double avgHorizontalSpeed;
   /** Vertical delta this tick. */
   public double verticalDelta;
   /** On the ground this tick. */
   public boolean onGround;
   /** Consecutive ticks sprinting while using an item (vanilla cancels this). */
   public int noSlowTicks;
   /** Consecutive ticks off the ground. */
   public int airTicks;
   /** Consecutive air ticks with ~zero vertical motion, not in water/on a ladder. */
   public int hoverTicks;

   // cadence ring buffers (newest written at index `head`)
   private final double[] horizWindow = new double[WINDOW];
   private final double[] yWindow = new double[WINDOW];
   private int head;
   private int filled;

   public void update(EntityPlayer p) {
      double dx = p.field_70165_t - p.field_70142_S;
      double dy = p.field_70163_u - p.field_70137_T;
      double dz = p.field_70161_v - p.field_70136_U;
      this.horizontalSpeed = Math.sqrt(dx * dx + dz * dz);
      this.verticalDelta = dy;
      this.onGround = p.field_70122_E;

      // push this tick into the cadence window and recompute the normalized speed
      // plus the net vertical displacement across the window.
      this.horizWindow[this.head] = this.horizontalSpeed;
      this.yWindow[this.head] = p.field_70163_u;
      int newest = this.head;
      this.head = (this.head + 1) % WINDOW;
      if (this.filled < WINDOW) {
         ++this.filled;
      }
      double sum = 0.0D;
      for (int i = 0; i < this.filled; ++i) {
         sum += this.horizWindow[i];
      }
      this.avgHorizontalSpeed = sum / this.filled;
      int oldest = (newest - this.filled + 1 + WINDOW) % WINDOW;
      double netVertical = Math.abs(this.yWindow[newest] - this.yWindow[oldest]);

      boolean sprinting = p.func_70051_ag();
      boolean usingItem = p.func_71039_bw();
      if (sprinting && usingItem) {
         ++this.noSlowTicks;
      } else {
         this.noSlowTicks = 0;
      }

      if (!this.onGround) {
         ++this.airTicks;
      } else {
         this.airTicks = 0;
      }

      boolean inWater = p.func_70090_H();
      boolean onLadder = p.func_70617_f_();
      // A real hover holds still across the whole window; a fall that only looks
      // frozen between packets still nets a vertical drop over the window, so the
      // windowed gate rejects it where the per-tick gate alone would not.
      boolean held = !this.onGround && Math.abs(dy) < HOVER_DY && !inWater && !onLadder
         && p.field_70154_o == null && netVertical < HOVER_NET_DY;
      if (held) {
         ++this.hoverTicks;
      } else {
         this.hoverTicks = 0;
      }
   }
}
