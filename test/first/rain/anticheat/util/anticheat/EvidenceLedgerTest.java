package first.rain.anticheat.util.anticheat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import first.rain.anticheat.util.anticheat.EvidenceLedger.Family;
import org.junit.jupiter.api.Test;

/**
 * Behavioral coverage for the corroboration model. The whole reason this class
 * exists is to stop a single noisy component from alerting, so the central tests
 * are: one corroborating family never fires alone; two distinct ones do; the
 * standalone families fire by themselves; and stale evidence decays out.
 */
public class EvidenceLedgerTest {

   @Test
   void singleCorroboratingFamilyNeverAlerts() {
      EvidenceLedger l = new EvidenceLedger();
      // Hammer one family many times — it must never alert on its own.
      for (int i = 0; i < 20; ++i) {
         l.add(Family.HEURISTIC, 0L);
      }
      assertFalse(l.shouldAlert(0L), "one family alone must not alert no matter how hard it fires");
   }

   @Test
   void twoDistinctFamiliesCorroborateAndAlert() {
      EvidenceLedger l = new EvidenceLedger();
      l.add(Family.HEURISTIC, 0L);
      assertFalse(l.shouldAlert(0L), "one family is not enough");
      l.add(Family.MOVEMENT, 0L);
      assertTrue(l.shouldAlert(0L), "two independent families together should alert");
   }

   @Test
   void standaloneFamiliesAlertAlone() {
      for (Family f : new Family[]{Family.HITCONFIRM, Family.MULTI, Family.CONSUME}) {
         EvidenceLedger l = new EvidenceLedger();
         l.add(f, 0L);
         assertTrue(l.shouldAlert(0L), f + " is standalone and should alert on a single report");
      }
   }

   @Test
   void corroboratingFamiliesAreNotStandalone() {
      for (Family f : new Family[]{Family.SNAP, Family.TRACK, Family.PITCH, Family.RETURN}) {
         EvidenceLedger l = new EvidenceLedger();
         l.add(f, 0L);
         assertFalse(l.shouldAlert(0L), f + " should require corroboration, not alert alone");
      }
   }

   @Test
   void staleEvidenceDecaysSoFarApartFiresDoNotCorroborate() {
      EvidenceLedger l = new EvidenceLedger();
      l.add(Family.HEURISTIC, 0L);
      // ~2.5s later the first family has fully faded; a lone fresh family is not enough.
      l.add(Family.SNAP, 100L);
      assertFalse(l.shouldAlert(100L), "evidence 100 ticks old should no longer corroborate");
   }

   @Test
   void resetClearsEverything() {
      EvidenceLedger l = new EvidenceLedger();
      l.add(Family.HEURISTIC, 0L);
      l.add(Family.MOVEMENT, 0L);
      assertTrue(l.shouldAlert(0L));
      l.reset();
      assertFalse(l.shouldAlert(0L), "reset should drop all accumulated evidence");
   }
}
