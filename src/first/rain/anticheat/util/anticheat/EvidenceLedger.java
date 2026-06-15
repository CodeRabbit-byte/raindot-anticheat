package first.rain.anticheat.util.anticheat;

/**
 * Confidence model for the killaura components. Replaces the old "any single
 * component can drive the shared VL pool over the line" behavior, which let one
 * noisy signal (a laggy heuristic window, a coincidental flick) alert on its own.
 *
 * <p>Each component reports <em>evidence</em> tagged with the {@link Family} it
 * belongs to. Evidence decays linearly, so stale signals stop counting. An alert
 * is raised only when EITHER:
 * <ul>
 *   <li>a <b>standalone</b> family — one that is near-impossible to trip
 *       legitimately (a snap landing on a player who took a hit that same tick,
 *       rapid multi-target switching, swinging mid-consume) — reaches its bar; or
 *   <li>at least two <b>distinct</b> corroborating families are simultaneously
 *       active and their combined score clears {@link #CORROBORATION_BAR}.
 * </ul>
 * A single corroborating family, however hard it fires, never alerts alone. That
 * is the whole point: blatant cheats trip several independent families at once
 * and still flag instantly, while a lone false signal cannot.
 *
 * <p>Deliberately free of any {@code net.minecraft} type so it unit-tests with a
 * plain JDK; the caller passes the current tick.
 */
public final class EvidenceLedger {
   public enum Family {
      /** Windowed rotation heuristics (AimBasicCheck port) and the rotation snap pattern. */
      HEURISTIC(false, 0.0F),
      /** silent(snap): a flick that settled inside a target's hitbox bearing. */
      SNAP(false, 0.0F),
      /** silent(return): the mirror flick off the target after a snap. */
      RETURN(false, 0.0F),
      /** silent(track): yaw pinned inside a strafing target's span. */
      TRACK(false, 0.0F),
      /** movement(fix|lock|sprint): body/head desync from a movement-fix aura. */
      MOVEMENT(false, 0.0F),
      /** Pitch locked inside the target's vertical span at the same time as a snap. */
      PITCH(false, 0.0F),
      /** Aim switching fully between distinct players within a couple of ticks. */
      MULTI(true, 1.0F),
      /** A snap that landed on a player who took a hit that same tick. */
      HITCONFIRM(true, 1.0F),
      /** Swinging at an entity mid eat/drink (the old Killaura B). */
      CONSUME(true, 1.0F);

      final boolean standalone;
      final float bar;

      Family(boolean standalone, float bar) {
         this.standalone = standalone;
         this.bar = bar;
      }
   }

   /** One report adds this much to its family's score. */
   private static final float UNIT = 1.0F;
   /** A family's score is capped here so a spamming component can't dominate. */
   private static final float SCORE_CAP = 2.0F;
   /** Score lost per tick — a unit of evidence fully fades in ~50 ticks (2.5 s). */
   private static final float FADE_PER_TICK = 0.02F;
   /** A corroborating family counts as "active" only above this decayed score. */
   private static final float ACTIVE_FLOOR = 0.5F;
   /** Combined active-family score needed when relying on corroboration. */
   private static final float CORROBORATION_BAR = 1.6F;

   private final float[] score = new float[Family.values().length];
   private final long[] lastTick = new long[Family.values().length];

   public EvidenceLedger() {
      this.reset();
   }

   private float decayed(int i, long tick) {
      if (this.lastTick[i] == Long.MIN_VALUE) {
         return 0.0F;
      }
      float s = this.score[i] - FADE_PER_TICK * (float)(tick - this.lastTick[i]);
      return s > 0.0F ? s : 0.0F;
   }

   /** Record one observation of {@code family} at {@code tick}. */
   public void add(Family family, long tick) {
      int i = family.ordinal();
      this.score[i] = Math.min(SCORE_CAP, this.decayed(i, tick) + UNIT);
      this.lastTick[i] = tick;
   }

   /** True when the accumulated, decayed evidence warrants an alert this tick. */
   public boolean shouldAlert(long tick) {
      float total = 0.0F;
      int active = 0;
      Family[] families = Family.values();
      for (int i = 0; i < families.length; ++i) {
         float d = this.decayed(i, tick);
         if (families[i].standalone) {
            if (d >= families[i].bar) {
               return true;
            }
         } else if (d >= ACTIVE_FLOOR) {
            ++active;
            total += d;
         }
      }
      return active >= 2 && total >= CORROBORATION_BAR;
   }

   /** Combined decayed score across every family — a 0..N confidence proxy for the alert VL. */
   public float confidence(long tick) {
      float total = 0.0F;
      for (int i = 0; i < this.score.length; ++i) {
         total += this.decayed(i, tick);
      }
      return total;
   }

   public void reset() {
      for (int i = 0; i < this.score.length; ++i) {
         this.score[i] = 0.0F;
         this.lastTick[i] = Long.MIN_VALUE;
      }
   }
}
