package first.rain.anticheat.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;
import first.rain.anticheat.Rain;
import first.rain.anticheat.util.anticheat.AlertManager;

/**
 * Registers the ClickGUI open key (default: Right Shift) and the manual unmark
 * key (default: Backslash), both rebindable in vanilla Controls under the "Rain"
 * category. Call ClickGuiKeybind.register() once from your mod's init.
 */
public final class ClickGuiKeybind {
   public static final KeyBinding OPEN_GUI = new KeyBinding("Open AntiCheat GUI", Keyboard.KEY_RSHIFT, "Rain");
   public static final KeyBinding CLEAR_MARKS = new KeyBinding("Clear AntiCheat marks", Keyboard.KEY_BACKSLASH, "Rain");

   public static void register() {
      ClientRegistry.registerKeyBinding(OPEN_GUI);
      ClientRegistry.registerKeyBinding(CLEAR_MARKS);
      MinecraftForge.EVENT_BUS.register(new ClickGuiKeybind());
   }

   @SubscribeEvent
   public void onKeyInput(InputEvent.KeyInputEvent event) {
      if (OPEN_GUI.func_151468_f()) { // isPressed — consumes the press
         Minecraft mc = Minecraft.func_71410_x();
         if (mc.field_71462_r == null) { // no screen already open
            mc.func_147108_a(new ClickGui()); // displayGuiScreen
         }
      }
      if (CLEAR_MARKS.func_151468_f()) {
         int cleared = AlertManager.unmarkAll();
         Rain.addMessage(EnumChatFormatting.DARK_GRAY + "[" + EnumChatFormatting.WHITE + "AntiCheat"
            + EnumChatFormatting.DARK_GRAY + "] " + EnumChatFormatting.GRAY + "cleared "
            + EnumChatFormatting.WHITE + cleared + EnumChatFormatting.GRAY
            + (cleared == 1 ? " mark" : " marks"));
      }
   }
}
