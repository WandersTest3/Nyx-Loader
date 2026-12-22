package dev.nyx.mc171;

import java.util.List;
import net.minecraft.class_370;
import net.minecraft.class_388;
import org.lwjgl.opengl.GL11;

public class NyxLateApplyScreen extends class_388 {

    private static final int BUTTON_H = 20;
    private static final int KEY_ESCAPE = 1;

    private final class_388 parent;
    private int frames;
    private boolean applying;
    private List<NyxLateUi.Job> result;

    public NyxLateApplyScreen(class_388 parent) {
        this.parent = parent;
    }

    boolean shouldApply() {
        if (applying || frames < 3) {
            return false;
        }
        applying = true;
        return true;
    }

    void finished(List<NyxLateUi.Job> jobs) {
        result = jobs;
    }

    private static void text(class_370 font, String value, int x, int y, int color) {
        font.method_956(value, x, y, color);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void centered(class_370 font, String value, int y, int color) {
        String shown = font.method_955(value, field_1230 - 20);
        text(font, shown, (field_1230 - font.method_954(shown)) / 2, y, color);
    }

    public void method_1025(int mouseX, int mouseY, float partialTicks) {
        frames++;
        class_370 font = field_1229.field_3814;
        Gfx.gradient(0, 0, field_1230, field_1231, 0xFF2B0F3F, 0xFF0B0B10);
        if (result == null) {
            centered(font, Lang.t("late_applying"), field_1231 / 2 - 14, 0xFFFFFFFF);
            centered(font, Lang.t("late_applying_hint"), field_1231 / 2 + 2, 0xFFB8B8B8);
            return;
        }
        centered(font, Lang.t("late_done"), 24, 0xFFFFFFFF);
        int y = 46;
        int width = Math.min(360, field_1230 - 20);
        int x = (field_1230 - width) / 2;
        for (NyxLateUi.Job job : result) {
            if (y > field_1231 - 60) {
                text(font, "...", x, y, 0xFFB8B8B8);
                break;
            }
            boolean good = job.error == null;
            Gfx.rect(x, y + 1, 6, 6, good ? 0xFF3DBE5B : 0xFFD0402F);
            text(font, font.method_955(job.item.name(), width - 12), x + 11, y, good ? 0xFF8AE68A : 0xFFFF8080);
            y += 11;
            if (!good) {
                List<?> lines = font.method_971(NyxLateUi.reason(job.error) + ". " + Lang.t("late_failed_hint"),
                        width - 12);
                for (int i = 0; i < lines.size() && i < 3; i++) {
                    text(font, String.valueOf(lines.get(i)), x + 11, y, 0xFFB8B8B8);
                    y += 10;
                }
            }
            y += 3;
        }
        boolean hover = inButton(mouseX, mouseY);
        Gfx.button(field_1230 / 2 - 75, field_1231 - 34, 150, BUTTON_H, hover, true);
        centered(font, Lang.t("done"), field_1231 - 28, 0xFFFFFFFF);
    }

    private boolean inButton(int mouseX, int mouseY) {
        int x = field_1230 / 2 - 75;
        int y = field_1231 - 34;
        return mouseX >= x && mouseX < x + 150 && mouseY >= y && mouseY < y + BUTTON_H;
    }

    protected void method_1024(char character, int keyCode) {
        if (keyCode == KEY_ESCAPE && result != null) {
            field_1229.method_2928(parent);
        }
    }

    protected void method_1026(int mouseX, int mouseY, int button) {
        if (button == 0 && result != null && inButton(mouseX, mouseY)) {
            field_1229.method_2928(parent);
        }
    }
}
