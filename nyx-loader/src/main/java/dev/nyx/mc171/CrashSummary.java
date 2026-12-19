package dev.nyx.mc171;

import dev.nyx.api.Nyx;
import dev.nyx.loader.CrashAnalyzer;
import dev.nyx.loader.ErrorJournal;
import dev.nyx.loader.ModContainer;
import java.text.SimpleDateFormat;
import java.util.Date;

public final class CrashSummary {

    private CrashSummary() {
    }

    public static String build(CrashAnalyzer.Result result, String file, String shaderPack) {
        StringBuilder text = new StringBuilder();
        text.append("==== ").append(Lang.t("sum_title")).append(" ====\n");
        text.append("Nyx ").append(Nyx.VERSION).append(" | Minecraft 1.7.10 | Java ")
                .append(System.getProperty("java.version")).append(" | ").append(System.getProperty("os.name"))
                .append(' ').append(System.getProperty("os.arch")).append('\n');
        text.append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date())).append('\n');
        String suspects = result.suspectNames();
        text.append(Lang.t("sum_culprit")).append(' ').append(suspects == null ? Lang.t("crash_unknown") : suspects)
                .append('\n');
        for (ModContainer mod : result.suspects) {
            text.append("  - ").append(mod.name).append(' ').append(mod.version == null ? "" : mod.version);
            if (mod.file != null) {
                text.append(" (").append(mod.file.getName()).append(')');
            }
            text.append('\n');
        }
        if (shaderPack != null) {
            text.append(Lang.t("crash_shaders_off")).append(' ').append(shaderPack).append('\n');
        }
        if (!result.earlier.isEmpty()) {
            text.append('\n').append(Lang.t(result.consequence ? "sum_original" : "sum_also")).append('\n');
            for (CrashAnalyzer.Finding finding : result.earlier) {
                ErrorJournal.Entry entry = finding.entry;
                text.append("[").append(entry.level).append("] [").append(entry.thread).append("] ")
                        .append(entry.logger).append(": ").append(entry.message);
                if (entry.count > 1) {
                    text.append(" (x").append(entry.count).append(')');
                }
                text.append('\n');
                if (finding.mod != null) {
                    text.append("  [").append(finding.mod.name).append("] ").append(finding.title()).append('\n');
                } else {
                    text.append("  ").append(finding.title()).append('\n');
                }
                for (String frame : finding.frames) {
                    text.append("    at ").append(frame).append('\n');
                }
            }
        }
        text.append('\n').append(Lang.t(result.consequence ? "sum_consequence" : "sum_crash")).append('\n');
        for (String line : result.excerpt) {
            text.append(line).append('\n');
        }
        if (file != null) {
            text.append('\n').append(Lang.t("crash_report")).append(' ').append(file).append('\n');
        }
        return text.toString();
    }
}
