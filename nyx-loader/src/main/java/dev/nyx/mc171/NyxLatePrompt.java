package dev.nyx.mc171;

import java.util.List;
import net.minecraft.class_370;
import net.minecraft.class_388;
import org.lwjgl.opengl.GL11;

public class NyxLatePrompt extends class_388 {

    private static final int BUTTON_H = 20;
    private static final int KEY_ESCAPE = 1;
    private static final int MAX_NAMES = 5;

    private final class_388 parent;
    private final boolean leave;
    private int boxX;
    private int boxY;
    private int boxW;
    private int boxH;

    public NyxLatePrompt(class_388 parent, boolean leave) {
        this.parent = parent instanceof NyxLatePrompt ? ((NyxLatePrompt) parent).parent : parent;
        this.leave = leave;
    }

    private void close() {
        field_1229.method_2928(parent);
    }

    private static void text(class_370 font, String value, int x, int y, int color) {
        font.method_956(value, x, y, color);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public void method_1025(int mouseX, int mouseY, float partialTicks) {
        class_370 font = field_1229.field_3814;
        Gfx.gradient(0, 0, field_1230, field_1231, 0xE02B0F3F, 0xE00B0B10);
        List<NyxLateUi.Job> jobs = NyxLateUi.jobs(leave ? NyxLateUi.State.READY : NyxLateUi.State.WAITING);
        boxW = Math.min(300, field_1230 - 20);
        List<?> body = font.method_971(Lang.t(leave ? "late_leave_text" : "late_ask_text"), boxW - 20);
        int names = Math.min(MAX_NAMES, jobs.size()) + (jobs.size() > MAX_NAMES ? 1 : 0);
        boxH = 26 + body.size() * 10 + 6 + names * 11 + 12 + BUTTON_H + 8;
        boxX = (field_1230 - boxW) / 2;
        boxY = Math.max(4, (field_1231 - boxH) / 2);
        Gfx.rect(boxX, boxY, boxW, boxH, 0xF0140A1C);
        Gfx.border(boxX, boxY, boxW, boxH, 0xFF57197F);
        String title = Lang.t(leave ? "late_leave_title" : "late_ask_title");
        text(font, title, boxX + (boxW - font.method_954(title)) / 2, boxY + 8, 0xFFFFFFFF);
        int y = boxY + 26;
        for (Object line : body) {
            text(font, String.valueOf(line), boxX + 10, y, 0xFFC8C8C8);
            y += 10;
        }
        y += 6;
        for (int i = 0; i < jobs.size() && i < MAX_NAMES; i++) {
            text(font, font.method_955("- " + jobs.get(i).item.name(), boxW - 24), boxX + 12, y, 0xFFD9B3FF);
            y += 11;
        }
        if (jobs.size() > MAX_NAMES) {
            text(font, "+" + (jobs.size() - MAX_NAMES), boxX + 12, y, 0xFFD9B3FF);
        }
        int half = (boxW - 26) / 2;
        button(font, Lang.t(leave ? "late_leave_yes" : "late_ask_yes"), boxX + 10, half, mouseX, mouseY);
        button(font, Lang.t(leave ? "late_leave_no" : "late_ask_no"), boxX + 16 + half, half, mouseX, mouseY);
    }

    private int buttonY() {
        return boxY + boxH - BUTTON_H - 8;
    }

    private void button(class_370 font, String label, int x, int width, int mouseX, int mouseY) {
        Gfx.button(x, buttonY(), width, BUTTON_H, in(mouseX, mouseY, x, width), true);
        String shown = font.method_955(label, width - 4);
        text(font, shown, x + (width - font.method_954(shown)) / 2, buttonY() + 6, 0xFFFFFFFF);
    }

    private boolean in(int mouseX, int mouseY, int x, int width) {
        return mouseX >= x && mouseX < x + width && mouseY >= buttonY() && mouseY < buttonY() + BUTTON_H;
    }

    protected void method_1024(char character, int keyCode) {
        if (keyCode == KEY_ESCAPE) {
            close();
        }
    }

    protected void method_1026(int mouseX, int mouseY, int button) {
        if (button != 0 || boxH == 0) {
            return;
        }
        int half = (boxW - 26) / 2;
        if (in(mouseX, mouseY, boxX + 10, half)) {
            if (leave) {
                NyxLateUi.leaveWorld();
            } else {
                NyxLateUi.loadNow();
                close();
            }
        } else if (in(mouseX, mouseY, boxX + 16 + half, half)) {
            close();
        }
    }
}
