package first.rain.anticheat.config;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Properties;

/**
 * Minimal config holder. Accessed everywhere as {@code cfg.v.<field>} — the
 * lowercase class name and the single static {@link Values} instance {@code v}
 * are an intentional convention that keeps call sites terse ({@code cfg.v.detectKillaura});
 * treat {@code cfg} as a namespace, not a normal class. Persists to
 * .minecraft/config/rain.properties; the ClickGUI calls save() on close.
 */
public class cfg {
   public static final Values v = new Values();
   private static final File FILE = new File("config", "rain.properties");

   public static class Values {
      public boolean detectAutoBlock = true;
      public boolean detectLegitScaffold = true;
      public boolean detectKillaura = true;
      public boolean detectNoSlow = true;
      public boolean detectSpeed = true;
      public boolean detectFly = true;
      public boolean debugMessages = false;
      public boolean recordSamples = false;

      public boolean markDecayEnabled = true;
      public int markDecayTicks = 600; // ticks since last violation before a mark clears (20 tps)

      public boolean flashEnabled = false;
      public int flashColor = 0xFF3B30;   // RGB, no alpha
      public int flashOpacity = 65;       // 0-100

      public boolean nametagEnabled = true;
      public int nametagColor = 0xFF3B30; // RGB, no alpha
      public int nametagOpacity = 100;    // 0-100
   }

   static {
      load();
   }

   public static void load() {
      if (!FILE.exists()) {
         return;
      }
      Properties props = new Properties();
      try (FileInputStream in = new FileInputStream(FILE)) {
         props.load(in);
      } catch (IOException ignored) {
         return;
      }
      v.detectAutoBlock = parseBool(props, "detectAutoBlock", v.detectAutoBlock);
      v.detectLegitScaffold = parseBool(props, "detectLegitScaffold", v.detectLegitScaffold);
      v.detectKillaura = parseBool(props, "detectKillaura", v.detectKillaura);
      v.detectNoSlow = parseBool(props, "detectNoSlow", v.detectNoSlow);
      v.detectSpeed = parseBool(props, "detectSpeed", v.detectSpeed);
      v.detectFly = parseBool(props, "detectFly", v.detectFly);
      v.debugMessages = parseBool(props, "debugMessages", v.debugMessages);
      v.recordSamples = parseBool(props, "recordSamples", v.recordSamples);
      v.markDecayEnabled = parseBool(props, "markDecayEnabled", v.markDecayEnabled);
      v.markDecayTicks = Math.max(0, parseInt(props, "markDecayTicks", v.markDecayTicks));
      v.flashEnabled = parseBool(props, "flashEnabled", v.flashEnabled);
      v.flashColor = parseHexColor(props, "flashColor", v.flashColor);
      v.flashOpacity = Math.max(0, Math.min(100, parseInt(props, "flashOpacity", v.flashOpacity)));
      v.nametagEnabled = parseBool(props, "nametagEnabled", v.nametagEnabled);
      v.nametagColor = parseHexColor(props, "nametagColor", v.nametagColor);
      v.nametagOpacity = Math.max(0, Math.min(100, parseInt(props, "nametagOpacity", v.nametagOpacity)));
   }

   public static void save() {
      Properties props = new Properties();
      props.setProperty("detectAutoBlock", Boolean.toString(v.detectAutoBlock));
      props.setProperty("detectLegitScaffold", Boolean.toString(v.detectLegitScaffold));
      props.setProperty("detectKillaura", Boolean.toString(v.detectKillaura));
      props.setProperty("detectNoSlow", Boolean.toString(v.detectNoSlow));
      props.setProperty("detectSpeed", Boolean.toString(v.detectSpeed));
      props.setProperty("detectFly", Boolean.toString(v.detectFly));
      props.setProperty("debugMessages", Boolean.toString(v.debugMessages));
      props.setProperty("recordSamples", Boolean.toString(v.recordSamples));
      props.setProperty("markDecayEnabled", Boolean.toString(v.markDecayEnabled));
      props.setProperty("markDecayTicks", Integer.toString(v.markDecayTicks));
      props.setProperty("flashEnabled", Boolean.toString(v.flashEnabled));
      props.setProperty("flashColor", String.format("%06X", v.flashColor & 0xFFFFFF));
      props.setProperty("flashOpacity", Integer.toString(v.flashOpacity));
      props.setProperty("nametagEnabled", Boolean.toString(v.nametagEnabled));
      props.setProperty("nametagColor", String.format("%06X", v.nametagColor & 0xFFFFFF));
      props.setProperty("nametagOpacity", Integer.toString(v.nametagOpacity));
      File parent = FILE.getParentFile();
      if (parent != null) {
         parent.mkdirs();
      }
      try (FileOutputStream out = new FileOutputStream(FILE)) {
         props.store(out, "Rain settings");
      } catch (IOException ignored) {
      }
   }

   private static boolean parseBool(Properties props, String key, boolean def) {
      String value = props.getProperty(key);
      if (value == null) {
         return def;
      }
      return Boolean.parseBoolean(value);
   }

   private static int parseInt(Properties props, String key, int def) {
      String value = props.getProperty(key);
      if (value == null) {
         return def;
      }
      try {
         return Integer.parseInt(value.trim());
      } catch (NumberFormatException e) {
         return def;
      }
   }

   private static int parseHexColor(Properties props, String key, int def) {
      String value = props.getProperty(key);
      if (value == null) {
         return def;
      }
      try {
         return Integer.parseInt(value.trim(), 16) & 0xFFFFFF;
      } catch (NumberFormatException e) {
         return def;
      }
   }
}
