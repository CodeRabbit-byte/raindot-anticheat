package first.rain.anticheat.util.calibration;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Appends {@link RotationSample}s to a per-session capture file under
 * {@code config/rain-recordings/} so detection thresholds can be tuned and
 * regression-tested offline by {@link ReplayHarness}. Writing is gated by the
 * caller on {@code cfg.v.recordSamples}; this class only touches {@code java.io}
 * and stays Minecraft-free.
 *
 * Line format: {@code <playerId>:<RotationSample.toLine()>}.
 */
public final class SampleRecorder {
   private static final File DIR = new File("config", "rain-recordings");
   private static final int FLUSH_EVERY = 40;

   private static BufferedWriter writer;
   private static int sinceFlush;

   private SampleRecorder() {
   }

   public static synchronized void record(String playerId, RotationSample sample) {
      if (sample == null || playerId == null) {
         return;
      }
      try {
         if (writer == null) {
            open();
         }
         if (writer == null) {
            return;
         }
         writer.write(playerId);
         writer.write(':');
         writer.write(sample.toLine());
         writer.newLine();
         if (++sinceFlush >= FLUSH_EVERY) {
            writer.flush();
            sinceFlush = 0;
         }
      } catch (IOException e) {
         close();
      }
   }

   private static void open() {
      try {
         DIR.mkdirs();
         File file = new File(DIR, "rec-" + System.currentTimeMillis() + ".txt");
         writer = new BufferedWriter(new FileWriter(file));
      } catch (IOException e) {
         writer = null;
      }
   }

   /** Flush and close the current capture. Call on world unload / disconnect. */
   public static synchronized void close() {
      if (writer != null) {
         try {
            writer.flush();
            writer.close();
         } catch (IOException ignored) {
         }
         writer = null;
         sinceFlush = 0;
      }
   }
}
