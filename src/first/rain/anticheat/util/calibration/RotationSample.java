package first.rain.anticheat.util.calibration;

import java.util.ArrayList;
import java.util.List;

/**
 * One tick of observable state for a single watched player, plus the positions
 * of the players that were in aura range. This is the unit the {@link SampleRecorder}
 * dumps to disk and the {@link ReplayHarness} reads back, so threshold tuning can
 * run offline against real captures instead of by feel.
 *
 * Deliberately free of any {@code net.minecraft} type so it compiles and parses
 * with a plain JDK (same constraint as {@link first.rain.anticheat.util.RotationMath}).
 *
 * Line format (one sample per line):
 * <pre>tick;ax;ay;az;yaw;pitch;onGround;sprinting;usingItem;swinging;hurtTime;onIce|tx,ty,tz tx,ty,tz ...</pre>
 * The target section after {@code |} may be empty.
 */
public final class RotationSample {
   public final long tick;
   public final double ax;
   public final double ay;
   public final double az;
   public final float yaw;
   public final float pitch;
   public final boolean onGround;
   public final boolean sprinting;
   public final boolean usingItem;
   public final boolean swinging;
   public final int hurtTime;
   public final boolean onIce;
   public final double[] tx;
   public final double[] ty;
   public final double[] tz;

   public RotationSample(long tick, double ax, double ay, double az, float yaw, float pitch,
      boolean onGround, boolean sprinting, boolean usingItem, boolean swinging, int hurtTime,
      boolean onIce, double[] tx, double[] ty, double[] tz) {
      this.tick = tick;
      this.ax = ax;
      this.ay = ay;
      this.az = az;
      this.yaw = yaw;
      this.pitch = pitch;
      this.onGround = onGround;
      this.sprinting = sprinting;
      this.usingItem = usingItem;
      this.swinging = swinging;
      this.hurtTime = hurtTime;
      this.onIce = onIce;
      this.tx = tx;
      this.ty = ty;
      this.tz = tz;
   }

   public int targetCount() {
      return this.tx.length;
   }

   public String toLine() {
      StringBuilder sb = new StringBuilder(96);
      sb.append(this.tick).append(';')
        .append(this.ax).append(';').append(this.ay).append(';').append(this.az).append(';')
        .append(this.yaw).append(';').append(this.pitch).append(';')
        .append(this.onGround ? 1 : 0).append(';')
        .append(this.sprinting ? 1 : 0).append(';')
        .append(this.usingItem ? 1 : 0).append(';')
        .append(this.swinging ? 1 : 0).append(';')
        .append(this.hurtTime).append(';')
        .append(this.onIce ? 1 : 0).append('|');
      for (int i = 0; i < this.tx.length; ++i) {
         if (i > 0) {
            sb.append(' ');
         }
         sb.append(this.tx[i]).append(',').append(this.ty[i]).append(',').append(this.tz[i]);
      }
      return sb.toString();
   }

   /** Inverse of {@link #toLine()}. Returns null on a malformed line. */
   public static RotationSample parse(String line) {
      if (line == null) {
         return null;
      }
      int bar = line.indexOf('|');
      if (bar < 0) {
         return null;
      }
      String[] f = line.substring(0, bar).split(";");
      if (f.length < 12) {
         return null;
      }
      try {
         long tick = Long.parseLong(f[0]);
         double ax = Double.parseDouble(f[1]);
         double ay = Double.parseDouble(f[2]);
         double az = Double.parseDouble(f[3]);
         float yaw = Float.parseFloat(f[4]);
         float pitch = Float.parseFloat(f[5]);
         boolean onGround = "1".equals(f[6]);
         boolean sprinting = "1".equals(f[7]);
         boolean usingItem = "1".equals(f[8]);
         boolean swinging = "1".equals(f[9]);
         int hurtTime = Integer.parseInt(f[10]);
         boolean onIce = "1".equals(f[11]);

         String targets = line.substring(bar + 1).trim();
         List<double[]> pts = new ArrayList<double[]>();
         if (!targets.isEmpty()) {
            for (String t : targets.split(" ")) {
               String[] c = t.split(",");
               if (c.length == 3) {
                  pts.add(new double[]{Double.parseDouble(c[0]), Double.parseDouble(c[1]), Double.parseDouble(c[2])});
               }
            }
         }
         double[] tx = new double[pts.size()];
         double[] ty = new double[pts.size()];
         double[] tz = new double[pts.size()];
         for (int i = 0; i < pts.size(); ++i) {
            tx[i] = pts.get(i)[0];
            ty[i] = pts.get(i)[1];
            tz[i] = pts.get(i)[2];
         }
         return new RotationSample(tick, ax, ay, az, yaw, pitch, onGround, sprinting, usingItem,
            swinging, hurtTime, onIce, tx, ty, tz);
      } catch (NumberFormatException e) {
         return null;
      }
   }
}
