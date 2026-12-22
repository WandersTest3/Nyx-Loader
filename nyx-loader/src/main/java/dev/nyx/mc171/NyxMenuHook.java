package dev.nyx.mc171;

import dev.nyx.loader.ModContainer;
import dev.nyx.loader.NyxRuntime;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_1600;
import net.minecraft.class_388;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

public final class NyxMenuHook {

    private static final int SIZE = 20;
    private static final int MARGIN = 4;
    private static final int PACK_BUTTON = 74;
    private static final String[] EXCLUDED = {
        "class_409", "class_359", "class_425", "class_410", "class_1328", "class_364", "class_483", "class_472",
        "class_430", "class_384", "class_1814"
    };

    private static boolean failed;
    private static List<Class<?>> excluded;

    private NyxMenuHook() {
    }

    private static boolean allowed(class_388 screen) {
        if (!screen.getClass().getName().startsWith("net.minecraft.")) {
            return false;
        }
        if (excluded == null) {
            List<Class<?>> list = new ArrayList<Class<?>>();
            for (String name : EXCLUDED) {
                try {
                    list.add(Mc.cls(name));
                } catch (Throwable ignored) {
                    continue;
                }
            }
            excluded = list;
        }
        for (Class<?> type : excluded) {
            if (type.isInstance(screen)) {
                return false;
            }
        }
        return true;
    }

    private static int x(class_388 screen, boolean inWorld) {
        if (inWorld) {
            return MARGIN;
        }
        int x = screen.field_1230 - SIZE - MARGIN;
        try {
            if (screen.getClass() == Mc.cls("class_617")) {
                x -= PACK_BUTTON + MARGIN;
            }
        } catch (Throwable ignored) {
            return x;
        }
        return x;
    }

    private static boolean inside(class_388 screen, boolean inWorld, int mouseX, int mouseY) {
        int x = x(screen, inWorld);
        return mouseX >= x && mouseX < x + SIZE && mouseY >= MARGIN && mouseY < MARGIN + SIZE;
    }

    public static void overlay(Object renderer) {
        if (failed) {
            return;
        }
        try {
            class_1600 minecraft = class_1600.method_2965();
            class_388 screen = minecraft == null ? null : minecraft.field_3816;
            if (screen == null || !NyxRuntime.isStarted() || !allowed(screen)) {
                return;
            }
            boolean inWorld = minecraft.field_3803 != null;
            int width = screen.field_1230;
            int height = screen.field_1231;
            int mouseX = Mouse.getX() * width / Math.max(1, Display.getWidth());
            int mouseY = height - Mouse.getY() * height / Math.max(1, Display.getHeight()) - 1;
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glOrtho(0.0D, width, height, 0.0D, 1000.0D, 3000.0D);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glTranslatef(0.0F, 0.0F, -2000.0F);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            try {
                draw(minecraft, screen, inWorld, mouseX, mouseY);
            } finally {
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
        } catch (Throwable error) {
            failed = true;
            NyxRuntime.log("Mod menu button disabled after error: " + error);
            error.printStackTrace();
        }
    }

    private static void draw(class_1600 minecraft, class_388 screen, boolean inWorld, int mouseX, int mouseY) {
        boolean hover = inside(screen, inWorld, mouseX, mouseY);
        int x = x(screen, inWorld);
        Gfx.button(x, MARGIN, SIZE, SIZE, hover, true);
        ModContainer nyx = NyxRuntime.getBuiltinEntries().get(0);
        Gfx.texture(Gfx.icon(nyx), x + 2, MARGIN + 2, 16);
        if (NyxLateUi.pending() > 0) {
            Gfx.rect(x + SIZE - 6, MARGIN - 1, 7, 7, 0xFF000000);
            Gfx.rect(x + SIZE - 5, MARGIN, 5, 5, 0xFF55FF55);
        }
        if (minecraft.field_3814 == null) {
            return;
        }
        if (hover) {
            String label = Lang.t("mods");
            int width = minecraft.field_3814.method_954(label);
            int labelX = inWorld ? x : x + SIZE - width - 6;
            Gfx.rect(labelX - 3, MARGIN + SIZE + 3, width + 6, 12, 0xF0100010);
            Gfx.border(labelX - 3, MARGIN + SIZE + 3, width + 6, 12, 0xFF57197F);
            minecraft.field_3814.method_956(label, labelX, MARGIN + SIZE + 5, 0xFFFFFFFF);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    public static boolean mouse(Object target) {
        if (failed || !(target instanceof class_388) || !Mouse.getEventButtonState() || Mouse.getEventButton() != 0) {
            return false;
        }
        try {
            class_388 screen = (class_388) target;
            class_1600 minecraft = class_1600.method_2965();
            if (minecraft == null || minecraft.field_3816 != screen || !NyxRuntime.isStarted() || !allowed(screen)) {
                return false;
            }
            int mouseX = Mouse.getEventX() * screen.field_1230 / Math.max(1, Display.getWidth());
            int mouseY = screen.field_1231 - Mouse.getEventY() * screen.field_1231 / Math.max(1, Display.getHeight()) - 1;
            if (!inside(screen, minecraft.field_3803 != null, mouseX, mouseY)) {
                return false;
            }
            minecraft.method_2928(new NyxModMenuScreen(screen));
            return true;
        } catch (Throwable error) {
            failed = true;
            NyxRuntime.log("Mod menu could not be opened: " + error);
            error.printStackTrace();
            return false;
        }
    }
}
