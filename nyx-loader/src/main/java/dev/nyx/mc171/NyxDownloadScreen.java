package dev.nyx.mc171;

import dev.nyx.loader.HotLoader;
import dev.nyx.loader.NyxRuntime;
import dev.nyx.loader.launch.NyxLaunch;
import dev.nyx.loader.modrinth.Modrinth;
import dev.nyx.loader.modrinth.RichText;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.class_370;
import net.minecraft.class_388;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class NyxDownloadScreen extends class_388 {

    private static final int ROW = 36;
    private static final int MARGIN = 6;
    private static final int SEARCH_Y = 18;
    private static final int SEARCH_H = 18;
    private static final int COUNT_Y = 42;
    private static final int LIST_TOP = 54;
    private static final int BUTTON_H = 20;
    private static final int BAR_W = 6;
    private static final int BAR_HIT = 14;
    private static final int PAGE = 20;
    private static final int PAGER_H = 16;
    private static final int TAB_H = 16;
    private static final int VERSION_ROW = 40;
    private static final int KEY_LEFT = 203;
    private static final int KEY_RIGHT = 205;
    private static final Map<String, String[]> INSTALLED_MODS = new java.util.concurrent.ConcurrentHashMap<String, String[]>();
    private static final Map<String, String[]> INSTALLED_PACKS = new java.util.concurrent.ConcurrentHashMap<String, String[]>();
    private static final Map<String, String> HASHES = new java.util.concurrent.ConcurrentHashMap<String, String>();
    private static final long SEARCH_DELAY = 600L;
    private static final int KEY_ESCAPE = 1;
    private static final int KEY_BACKSPACE = 14;
    private static final Map<String, String> STATES = new java.util.concurrent.ConcurrentHashMap<String, String>();

    private static final class Detail {
        volatile List<RichText.Block> blocks;
        volatile Modrinth.Details meta;
        volatile List<Modrinth.Version> versions;
        volatile String error;
        volatile String versionsError;
        final java.util.Set<String> expanded = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    }

    private final class_388 parent;
    private final boolean packs;
    private final Map<String, Detail> details = new java.util.concurrent.ConcurrentHashMap<String, Detail>();
    private boolean installedPack;
    private String tipLabel;
    private int tipX;
    private final StringBuilder query = new StringBuilder();
    private final List<Modrinth.Project> results = Collections.synchronizedList(new ArrayList<Modrinth.Project>());

    private volatile String listStatus;
    private volatile int total;
    private volatile boolean searching;
    private volatile int generation;
    private long searchAt = 1L;
    private int filter;
    private Modrinth.Project selected;
    private int listScroll;
    private int detailScroll;
    private boolean barDragging;
    private boolean detailBarDragging;
    private int barGrab;
    private int pressedRow = -1;
    private int page;
    private int tab;
    private int lightbox = -1;
    private int contentHeight;
    private int contentTop;
    private long linkCopiedUntil;
    private final List<int[]> hits = new ArrayList<int[]>();
    private final List<int[]> pagerHits = new ArrayList<int[]>();
    private final List<String> hitLinks = new ArrayList<String>();
    private final List<String> hitVersions = new ArrayList<String>();

    private int listX;
    private int listW;
    private int listBottom;
    private int pagerY;
    private int rightX;
    private int rightW;
    private int buttonY;

    public NyxDownloadScreen(class_388 parent) {
        this(parent, false);
    }

    public NyxDownloadScreen(class_388 parent, boolean packs) {
        this.parent = parent;
        this.packs = packs;
        refreshInstalled();
    }

    private Map<String, String[]> installedMap() {
        return packs ? INSTALLED_PACKS : INSTALLED_MODS;
    }

    private void refreshInstalled() {
        final boolean forPacks = packs;
        final File directory = packs ? new File(NyxRuntime.getGameDirectory(), "resourcepacks")
                : NyxRuntime.getModsDirectory();
        Thread thread = new Thread(() -> {
            try {
                File[] files = directory.listFiles();
                if (files == null) {
                    return;
                }
                List<String> hashes = new ArrayList<String>();
                Map<String, File> byHash = new java.util.HashMap<String, File>();
                for (File file : files) {
                    String name = file.getName().toLowerCase(Locale.ROOT);
                    if (!file.isFile() || !(name.endsWith(".jar") || forPacks && name.endsWith(".zip"))) {
                        continue;
                    }
                    String cacheKey = file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
                    String hash = HASHES.get(cacheKey);
                    if (hash == null) {
                        hash = Modrinth.sha1(file);
                        HASHES.put(cacheKey, hash);
                    }
                    hashes.add(hash);
                    byHash.put(hash, file);
                }
                Map<String, Modrinth.Version> known = Modrinth.identify(hashes);
                Map<String, String[]> map = forPacks ? INSTALLED_PACKS : INSTALLED_MODS;
                map.clear();
                for (Map.Entry<String, Modrinth.Version> entry : known.entrySet()) {
                    File file = byHash.get(entry.getKey());
                    Modrinth.Version version = entry.getValue();
                    if (file != null && version.projectId != null) {
                        map.put(version.projectId, new String[] {version.id, file.getName(), version.number});
                    }
                }
            } catch (Throwable error) {
                NyxRuntime.log("Could not identify installed files: " + error);
            }
        }, "Nyx-Identify");
        thread.setDaemon(true);
        thread.start();
    }

    private static String key(Modrinth.Project project) {
        return project.id;
    }

    private void leave() {
        Gfx.releaseImages();
        class_388 target = parent;
        if (packs && installedPack) {
            target = NyxPackHook.refreshed(parent);
        }
        field_1229.method_2928(target);
    }

    private void layout() {
        listX = MARGIN;
        listW = (int) (field_1230 * 0.47D);
        rightX = listX + listW + 10;
        rightW = field_1230 - rightX - MARGIN;
        listBottom = field_1231 - 34 - PAGER_H - 4;
        pagerY = field_1231 - 30 - PAGER_H;
        buttonY = field_1231 - 26;
    }

    private List<String> loaders() {
        boolean forge = NyxLaunch.isForge();
        if (filter == 1 && forge) {
            return Collections.singletonList("forge");
        }
        if (filter == 2 || filter == 1) {
            return Arrays.asList("legacy-fabric", "fabric");
        }
        return forge ? Arrays.asList("forge", "legacy-fabric", "fabric") : Arrays.asList("legacy-fabric", "fabric");
    }

    private String filterLabel() {
        if (filter == 1 && NyxLaunch.isForge()) {
            return Lang.t("dl_filter_forge");
        }
        return Lang.t(filter == 0 ? "dl_filter_all" : "dl_filter_fabric");
    }

    private void search(int targetPage) {
        final int token = ++generation;
        final String text = query.toString();
        final List<String> loaders = loaders();
        page = Math.max(0, targetPage);
        final int offset = page * PAGE;
        results.clear();
        selected = null;
        listScroll = 0;
        searching = true;
        listStatus = Lang.t("dl_searching");
        Thread thread = new Thread(() -> {
            try {
                Modrinth.Page loaded = Modrinth.search(text, loaders, offset, PAGE, packs);
                if (token != generation) {
                    return;
                }
                results.addAll(loaded.projects);
                total = loaded.total;
                listStatus = null;
            } catch (Throwable error) {
                if (token == generation) {
                    listStatus = Lang.t("dl_error") + error.getMessage();
                }
                NyxRuntime.log("Search failed: " + error);
            } finally {
                if (token == generation) {
                    searching = false;
                }
            }
        }, "Nyx-Modrinth");
        thread.setDaemon(true);
        thread.start();
    }

    private int totalPages() {
        return Math.max(1, (total + PAGE - 1) / PAGE);
    }

    public void method_1025(int mouseX, int mouseY, float partialTicks) {
        layout();
        tipLabel = null;
        if (searchAt > 0L && System.currentTimeMillis() >= searchAt) {
            searchAt = 0L;
            search(0);
        }
        class_370 font = field_1229.field_3814;
        Gfx.gradient(0, 0, field_1230, field_1231, 0xFF2B0F3F, 0xFF0B0B10);
        String title = Lang.t(packs ? "dl_title_packs" : "dl_title");
        text(font, title, listX + (listW - font.method_954(title)) / 2, 6, 0xFFFFFFFF);
        drawSearch(font, mouseX, mouseY);
        String count = listStatus != null ? listStatus : String.format(Lang.t(packs ? "dl_count_packs" : "dl_count"), results.size(), total);
        text(font, font.method_955(count, listW), listX + 2, COUNT_Y, 0xFFB8B8B8);
        drawList(font, mouseX, mouseY);
        drawPager(font, mouseX, mouseY);
        drawDetails(font, mouseX, mouseY);
        button(font, Lang.t("dl_back"), listX, buttonY, listW, true, mouseX, mouseY);
        drawTip(font);
        if (lightbox >= 0) {
            drawLightbox(font, mouseX, mouseY);
        }
    }

    private List<Integer> pageTokens() {
        int last = totalPages() - 1;
        List<Integer> tokens = new ArrayList<Integer>();
        if (last <= 6) {
            for (int i = 0; i <= last; i++) {
                tokens.add(i);
            }
            return tokens;
        }
        tokens.add(0);
        int from = Math.max(1, page - 1);
        int to = Math.min(last - 1, page + 1);
        if (from > 1) {
            tokens.add(-1);
        }
        for (int i = from; i <= to; i++) {
            tokens.add(i);
        }
        if (to < last - 1) {
            tokens.add(-1);
        }
        tokens.add(last);
        return tokens;
    }

    private void drawPager(class_370 font, int mouseX, int mouseY) {
        pagerHits.clear();
        if (total <= 0 || listStatus != null && results.isEmpty()) {
            return;
        }
        List<Integer> tokens = pageTokens();
        int[] widths = new int[tokens.size()];
        int sum = 2 * 18 + 2 * (tokens.size() + 1);
        for (int i = 0; i < widths.length; i++) {
            widths[i] = Math.max(16, font.method_954(String.valueOf(tokens.get(i) + 1)) + 8);
            sum += widths[i];
        }
        int x = listX + Math.max(0, (listW - sum) / 2);
        x = pagerButton(font, "<", page - 1, page > 0, x, 18, mouseX, mouseY, false) + 2;
        for (int i = 0; i < widths.length; i++) {
            int token = tokens.get(i);
            if (token < 0) {
                text(font, "...", x + 2, pagerY + 5, 0xFF9A9A9A);
                x += widths[i] + 2;
            } else {
                x = pagerButton(font, String.valueOf(token + 1), token, token != page, x, widths[i], mouseX, mouseY,
                        token == page) + 2;
            }
        }
        pagerButton(font, ">", page + 1, page < totalPages() - 1, x, 18, mouseX, mouseY, false);
    }

    private int pagerButton(class_370 font, String label, int target, boolean enabled, int x, int width, int mouseX,
            int mouseY, boolean current) {
        boolean hover = enabled && in(mouseX, mouseY, x, pagerY, width, PAGER_H);
        if (current) {
            Gfx.rect(x, pagerY, width, PAGER_H, 0xFF57197F);
            Gfx.border(x, pagerY, width, PAGER_H, 0xFFFFFFFF);
        } else {
            Gfx.button(x, pagerY, width, PAGER_H, hover, enabled);
        }
        text(font, label, x + (width - font.method_954(label)) / 2, pagerY + 4, enabled || current ? 0xFFFFFFFF : 0xFF707070);
        if (enabled) {
            pagerHits.add(new int[] {x, width, target});
        }
        return x + width;
    }

    private void drawTip(class_370 font) {
        if (tipLabel == null) {
            return;
        }
        int width = font.method_954(tipLabel);
        int x = Math.min(tipX, field_1230 - width - 10);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        Gfx.rect(x, SEARCH_Y + SEARCH_H + 2, width + 6, 12, 0xF0100010);
        Gfx.border(x, SEARCH_Y + SEARCH_H + 2, width + 6, 12, 0xFF57197F);
        text(font, tipLabel, x + 3, SEARCH_Y + SEARCH_H + 4, 0xFFFFFFFF);
        tipLabel = null;
    }

    private void text(class_370 font, String value, int x, int y, int color) {
        font.method_956(value, x, y, color);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void button(class_370 font, String label, int x, int y, int width, boolean enabled, int mouseX, int mouseY) {
        boolean hover = enabled && in(mouseX, mouseY, x, y, width, BUTTON_H);
        Gfx.button(x, y, width, BUTTON_H, hover, enabled);
        String shown = font.method_955(label, width - 6);
        text(font, shown, x + (width - font.method_954(shown)) / 2, y + 6, enabled ? 0xFFFFFFFF : 0xFF707070);
    }

    private void drawSearch(class_370 font, int mouseX, int mouseY) {
        int searchW = searchWidth();
        Gfx.rect(listX, SEARCH_Y, searchW, SEARCH_H, 0xFFFFFFFF);
        Gfx.rect(listX + 1, SEARCH_Y + 1, searchW - 2, SEARCH_H - 2, 0xFF000000);
        String shown = query.toString();
        int textY = SEARCH_Y + (SEARCH_H - 8) / 2;
        if (shown.isEmpty()) {
            text(font, Lang.t(packs ? "dl_search_packs" : "dl_search"), listX + 5, textY, 0xFF707070);
        } else {
            text(font, font.method_955(shown, searchW - 14), listX + 5, textY, 0xFFFFFFFF);
        }
        if (System.currentTimeMillis() / 500L % 2L == 0L) {
            int caretX = listX + 5 + Math.min(font.method_954(shown), searchW - 14);
            Gfx.rect(caretX, textY + 8, 5, 1, 0xFFFFFFFF);
        }
        if (!packs) {
            int filterX = filterButtonX();
            boolean hover = in(mouseX, mouseY, filterX, SEARCH_Y, SEARCH_H, SEARCH_H);
            Gfx.button(filterX, SEARCH_Y, SEARCH_H, SEARCH_H, hover, true);
            int cx = filterX + SEARCH_H / 2;
            int top = SEARCH_Y + 4;
            Gfx.rect(cx - 5, top, 10, 2, 0xFFFFFFFF);
            Gfx.rect(cx - 4, top + 2, 8, 2, 0xFFFFFFFF);
            Gfx.rect(cx - 3, top + 4, 6, 2, 0xFFFFFFFF);
            Gfx.rect(cx - 1, top + 6, 2, 4, 0xFFFFFFFF);
            if (filter != 0) {
                Gfx.rect(filterX + SEARCH_H - 6, SEARCH_Y + 2, 4, 4, 0xFF55FF55);
            }
            if (hover) {
                tipLabel = filterLabel();
                tipX = filterX;
            }
        }
    }

    private int searchWidth() {
        return listW - (packs ? 0 : SEARCH_H + 4);
    }

    private int filterButtonX() {
        return listX + searchWidth() + 4;
    }

    private int rowCount() {
        return results.size();
    }

    private int maxListScroll() {
        return Math.max(0, rowCount() * ROW - (listBottom - LIST_TOP));
    }

    private void drawList(class_370 font, int mouseX, int mouseY) {
        int viewH = listBottom - LIST_TOP;
        listScroll = Math.max(0, Math.min(listScroll, maxListScroll()));
        Gfx.rect(listX, LIST_TOP, listW, viewH, 0x66000000);
        Gfx.scissor(field_1229.field_3801, field_1229.field_3802, field_1230, field_1231, listX, LIST_TOP, listW, viewH);
        List<Modrinth.Project> snapshot;
        synchronized (results) {
            snapshot = new ArrayList<Modrinth.Project>(results);
        }
        for (int i = 0; i < snapshot.size(); i++) {
            int y = LIST_TOP + i * ROW - listScroll;
            if (y + ROW < LIST_TOP || y > listBottom) {
                continue;
            }
            drawRow(font, snapshot.get(i), y, mouseX, mouseY);
        }
        Gfx.noScissor();
        if (maxListScroll() > 0) {
            int trackX = listX + listW - BAR_W;
            boolean active = barDragging || overBar(mouseX, mouseY);
            Gfx.rect(trackX, LIST_TOP, BAR_W, viewH, 0xFF000000);
            Gfx.rect(trackX, thumbY(), BAR_W, thumbHeight(), active ? 0xFF57197F : 0xFF808080);
            Gfx.rect(trackX, thumbY(), BAR_W - 1, thumbHeight() - 1, active ? 0xFF8A3FBF : 0xFFC0C0C0);
        }
    }

    private void drawRow(class_370 font, Modrinth.Project project, int y, int mouseX, int mouseY) {
        boolean isSelected = project == selected;
        boolean hover = in(mouseX, mouseY, listX, Math.max(y, LIST_TOP), listW, Math.min(y + ROW, listBottom) - Math.max(y, LIST_TOP));
        if (isSelected) {
            Gfx.rect(listX, y, listW, ROW, 0xFFFFFFFF);
            Gfx.rect(listX + 1, y + 1, listW - 2, ROW - 2, 0xFF000000);
        } else if (hover) {
            Gfx.rect(listX, y, listW, ROW, 0x33FFFFFF);
        }
        Gfx.texture(Gfx.remoteIcon(project.iconUrl), listX + 3, y + 2, 32);
        int textX = listX + 40;
        int maxW = listW - 46;
        text(font, font.method_955(project.title, maxW), textX, y + 3, 0xFFFFFFFF);
        String info = (project.author == null ? "" : project.author + " · ") + downloads(project.downloads);
        text(font, font.method_955(info, maxW), textX, y + 13, 0xFF9A9A9A);
        String state = STATES.get(key(project));
        boolean installed = installedMap().containsKey(project.id);
        String line = state != null ? state : installed ? Lang.t("dl_installed") : project.description == null ? "" : project.description;
        text(font, font.method_955(line, maxW), textX, y + 23, state != null || installed ? 0xFF8AE68A : 0xFFA0A0A0);
    }

    private static String downloads(long count) {
        if (count >= 1000000L) {
            return String.format(Locale.ROOT, "%.1fM", count / 1000000.0D) + " ↓";
        }
        if (count >= 1000L) {
            return String.format(Locale.ROOT, "%.1fk", count / 1000.0D) + " ↓";
        }
        return count + " ↓";
    }

    private int thumbHeight() {
        int view = listBottom - LIST_TOP;
        return Math.min(view, Math.max(16, view * view / Math.max(1, rowCount() * ROW)));
    }

    private int thumbY() {
        int max = maxListScroll();
        return LIST_TOP + (max <= 0 ? 0 : (listBottom - LIST_TOP - thumbHeight()) * listScroll / max);
    }

    private boolean overBar(int mouseX, int mouseY) {
        return maxListScroll() > 0 && in(mouseX, mouseY, listX + listW - BAR_HIT, LIST_TOP, BAR_HIT, listBottom - LIST_TOP);
    }

    private void dragBar(int mouseY) {
        int range = listBottom - LIST_TOP - thumbHeight();
        if (range > 0) {
            listScroll = Math.max(0, Math.min(maxListScroll(), (mouseY - barGrab - LIST_TOP) * maxListScroll() / range));
        }
    }

    private int installY() {
        return SEARCH_Y + 38;
    }

    private List<String> projectLoaders(Modrinth.Project project) {
        List<String> loaders = new ArrayList<String>(loaders());
        loaders.retainAll(project.loaders.isEmpty() ? loaders : project.loaders);
        if (loaders.isEmpty()) {
            loaders.addAll(loaders());
        }
        return loaders;
    }

    private static String tabLabel(int tab) {
        return Lang.t(tab == 0 ? "dl_tab_desc" : tab == 1 ? "dl_tab_gallery" : "dl_tab_versions");
    }

    private void drawDetails(class_370 font, int mouseX, int mouseY) {
        hits.clear();
        hitLinks.clear();
        Modrinth.Project project = selected;
        if (project == null) {
            String hint = Lang.t("dl_hint");
            List<?> lines = font.method_971(hint, rightW - 6);
            int y = LIST_TOP;
            for (Object line : lines) {
                text(font, String.valueOf(line), rightX + 3, y, 0xFF9A9A9A);
                y += 10;
            }
            return;
        }
        Gfx.texture(Gfx.remoteIcon(project.iconUrl), rightX, SEARCH_Y, 32);
        int textX = rightX + 36;
        text(font, font.method_955(project.title, rightW - 40), textX, SEARCH_Y + 1, 0xFFFFFFFF);
        if (project.author != null) {
            text(font, font.method_955(Lang.t("by") + project.author, rightW - 40), textX, SEARCH_Y + 12, 0xFF9A9A9A);
        }
        text(font, downloads(project.downloads), textX, SEARCH_Y + 23, 0xFF9A9A9A);
        String state = STATES.get(key(project));
        boolean busy = state != null && state.endsWith("...");
        boolean installed = installedMap().containsKey(project.id);
        button(font, installed ? Lang.t("dl_installed") : busy ? state : Lang.t("dl_install"), rightX, installY(),
                rightW, !busy && !installed, mouseX, mouseY);
        int tabsY = installY() + BUTTON_H + 4;
        int tabW = rightW / 3;
        for (int i = 0; i < 3; i++) {
            int x = rightX + i * tabW;
            boolean active = i == tab;
            boolean hover = in(mouseX, mouseY, x, tabsY, tabW, TAB_H);
            Gfx.rect(x, tabsY, tabW - 1, TAB_H, active ? 0xFF57197F : hover ? 0xFF3A1752 : 0xFF1E1028);
            String label = tabLabel(i);
            text(font, font.method_955(label, tabW - 4), x + (tabW - 1 - Math.min(font.method_954(label), tabW - 4)) / 2,
                    tabsY + 4, 0xFFFFFFFF);
        }
        contentTop = tabsY + TAB_H + 3;
        Gfx.rect(rightX, contentTop - 2, rightW, 1, 0xFF4A4A4A);
        int viewH = listBottom - contentTop;
        int width = rightW - BAR_W - 8;
        Detail detail = details.get(key(project));
        Gfx.scissor(field_1229.field_3801, field_1229.field_3802, field_1230, field_1231, rightX, contentTop, rightW,
                viewH);
        int y = contentTop + 2 - detailScroll;
        int start = y;
        if (state != null && !busy) {
            for (Object line : font.method_971(state, width)) {
                text(font, String.valueOf(line), rightX + 3, y, 0xFF8AE68A);
                y += 10;
            }
            y += 4;
        }
        if (detail == null || detail.error != null) {
            text(font, detail == null ? "" : font.method_955(Lang.t("dl_error") + detail.error, width), rightX + 3, y,
                    0xFFFF7777);
            y += 14;
        } else if (tab == 0) {
            y = drawDescription(font, project, detail, y, contentTop, listBottom, width, mouseX, mouseY);
        } else if (tab == 1) {
            y = drawGallery(font, detail, y, contentTop, listBottom, width);
        } else {
            y = drawVersions(font, project, detail, y, contentTop, listBottom, width, mouseX, mouseY);
        }
        contentHeight = y - start;
        detailScroll = Math.max(0, Math.min(detailScroll, Math.max(0, contentHeight - viewH)));
        Gfx.noScissor();
        if (contentHeight > viewH) {
            int trackX = rightX + rightW - BAR_W;
            boolean active = detailBarDragging || overDetailBar(mouseX, mouseY);
            Gfx.rect(trackX, contentTop, BAR_W, viewH, 0xFF000000);
            Gfx.rect(trackX, detailThumbY(), BAR_W, detailThumbHeight(), active ? 0xFF57197F : 0xFF808080);
            Gfx.rect(trackX, detailThumbY(), BAR_W - 1, detailThumbHeight() - 1, active ? 0xFF8A3FBF : 0xFFC0C0C0);
        }
    }

    private int detailViewHeight() {
        return listBottom - contentTop;
    }

    private int maxDetailScroll() {
        return Math.max(0, contentHeight - detailViewHeight());
    }

    private int detailThumbHeight() {
        int view = detailViewHeight();
        return Math.min(view, Math.max(16, view * view / Math.max(1, contentHeight)));
    }

    private int detailThumbY() {
        int max = maxDetailScroll();
        return contentTop + (max <= 0 ? 0 : (detailViewHeight() - detailThumbHeight()) * detailScroll / max);
    }

    private boolean overDetailBar(int mouseX, int mouseY) {
        return selected != null && maxDetailScroll() > 0
                && in(mouseX, mouseY, rightX + rightW - BAR_HIT, contentTop, BAR_HIT, detailViewHeight());
    }

    private void dragDetailBar(int mouseY) {
        int range = detailViewHeight() - detailThumbHeight();
        if (range > 0) {
            detailScroll = Math.max(0, Math.min(maxDetailScroll(),
                    (mouseY - barGrab - contentTop) * maxDetailScroll() / range));
        }
    }

    private static String side(String value) {
        if ("required".equals(value)) {
            return Lang.t("dl_side_required");
        }
        if ("optional".equals(value)) {
            return Lang.t("dl_side_optional");
        }
        if ("unsupported".equals(value)) {
            return Lang.t("dl_side_unsupported");
        }
        return value == null ? "?" : value;
    }

    private int line(class_370 font, String value, int x, int y, int color, int width, int top, int bottom) {
        for (Object row : font.method_971(value, width)) {
            if (y + 10 >= top && y <= bottom) {
                text(font, String.valueOf(row), x, y, color);
            }
            y += 10;
        }
        return y;
    }

    private int drawDescription(class_370 font, Modrinth.Project project, Detail detail, int y, int top, int bottom,
            int width, int mouseX, int mouseY) {
        int x = rightX + 3;
        StringBuilder tags = new StringBuilder();
        for (String loader : project.loaders) {
            tags.append(tags.length() == 0 ? "" : ", ").append(loaderName(loader));
        }
        if (tags.length() > 0) {
            y = line(font, Lang.t("dl_loaders") + " " + tags, x, y, 0xFFB8B8B8, width, top, bottom);
        }
        Modrinth.Details meta = detail.meta;
        if (meta != null) {
            if (!meta.categories.isEmpty()) {
                y = line(font, Lang.t("dl_categories") + " " + String.join(", ", meta.categories), x, y, 0xFFB8B8B8,
                        width, top, bottom);
            }
            if (!packs) {
                y = line(font, Lang.t("dl_client") + " " + side(meta.clientSide) + "  " + Lang.t("dl_server") + " "
                        + side(meta.serverSide), x, y, 0xFFB8B8B8, width, top, bottom);
            }
            if (meta.license != null) {
                y = line(font, Lang.t("license") + " " + meta.license, x, y, 0xFFB8B8B8, width, top, bottom);
            }
            if (!meta.updated.isEmpty()) {
                y = line(font, Lang.t("dl_updated") + " " + meta.updated + "  " + Lang.t("dl_followers") + " "
                        + meta.followers, x, y, 0xFFB8B8B8, width, top, bottom);
            }
            for (String[] link : meta.links) {
                boolean hover = in(mouseX, mouseY, x, y - 1, width, 11) && mouseY >= top && mouseY < bottom;
                hitLinks.add(link[1]);
                hits.add(new int[] {x, y - 1, width, 11, 4, hitLinks.size() - 1});
                if (y + 10 >= top && y <= bottom) {
                    text(font, font.method_955("> " + link[0] + ": " + link[1], width), x, y,
                            hover ? 0xFFFFFFFF : 0xFF7FB2FF);
                }
                y += 11;
            }
            if (System.currentTimeMillis() < linkCopiedUntil) {
                text(font, Lang.t("copied"), x, y, 0xFF8AE68A);
                y += 11;
            }
        }
        y += 4;
        if (project.description != null) {
            y = line(font, project.description, x, y, 0xFFFFFFFF, width, top, bottom);
        }
        y += 6;
        if (detail.blocks == null) {
            text(font, Lang.t("dl_details_loading"), x, y, 0xFF9A9A9A);
            y += 14;
        } else {
            for (RichText.Block block : detail.blocks) {
                if (block.image != null) {
                    y = drawImage(font, block.image, null, y, top, bottom, width, -1);
                } else {
                    y = line(font, block.text, x, y, 0xFFE0E0E0, width, top, bottom) + 4;
                }
            }
        }
        text(font, "modrinth.com/" + (packs ? "resourcepack/" : "mod/") + project.slug, x, y, 0xFF707070);
        return y + 12;
    }

    private int drawGallery(class_370 font, Detail detail, int y, int top, int bottom, int width) {
        Modrinth.Details meta = detail.meta;
        if (meta == null) {
            text(font, Lang.t("dl_details_loading"), rightX + 3, y, 0xFF9A9A9A);
            return y + 14;
        }
        if (meta.gallery.isEmpty()) {
            text(font, Lang.t("dl_no_gallery"), rightX + 3, y, 0xFF9A9A9A);
            return y + 14;
        }
        for (int i = 0; i < meta.gallery.size(); i++) {
            String[] item = meta.gallery.get(i);
            y = drawImage(font, item[0], item[1], y, top, bottom, width, i);
        }
        return y;
    }

    private int drawImage(class_370 font, String url, String caption, int y, int viewTop, int viewBottom, int width,
            int galleryIndex) {
        int estimate = 60;
        if (y > viewBottom + 300 || y < viewTop - 600) {
            return y + estimate + 4;
        }
        int[] image = Gfx.remoteImage(url);
        if (image == null) {
            text(font, Lang.t("dl_image_loading"), rightX + 3, y, 0xFF707070);
            return y + 14;
        }
        if (image[0] == 0) {
            return y;
        }
        int w = Math.min(width, image[1]);
        int h = Math.max(1, image[2] * w / image[1]);
        if (h > 180) {
            w = Math.max(1, w * 180 / h);
            h = 180;
        }
        if (y + h >= viewTop && y <= viewBottom) {
            Gfx.textureRect(image[0], rightX + 3, y, w, h);
        }
        if (galleryIndex >= 0) {
            hits.add(new int[] {rightX + 3, y, w, h, 3, galleryIndex});
        }
        y += h + 2;
        if (caption != null && !caption.isEmpty()) {
            if (y + 10 >= viewTop && y <= viewBottom) {
                text(font, font.method_955(caption, width), rightX + 3, y, 0xFF9A9A9A);
            }
            y += 10;
        }
        return y + 4;
    }

    private static int badgeColor(String type) {
        return "release".equals(type) ? 0xFF2E9E4F : "beta".equals(type) ? 0xFFC9962B : 0xFFC0392B;
    }

    private int drawVersions(class_370 font, Modrinth.Project project, Detail detail, int y, int top, int bottom,
            int width, int mouseX, int mouseY) {
        hitVersions.clear();
        List<Modrinth.Version> versions = detail.versions;
        if (detail.versionsError != null) {
            text(font, font.method_955(Lang.t("dl_error") + detail.versionsError, width), rightX + 3, y, 0xFFFF7777);
            return y + 14;
        }
        if (versions == null) {
            text(font, Lang.t("dl_versions_loading"), rightX + 3, y, 0xFF9A9A9A);
            return y + 14;
        }
        if (versions.isEmpty()) {
            text(font, Lang.t("dl_no_versions"), rightX + 3, y, 0xFF9A9A9A);
            return y + 14;
        }
        String[] current = installedMap().get(project.id);
        int buttonW = 54;
        for (Modrinth.Version version : versions) {
            boolean installed = current != null && version.id.equals(current[0]);
            String state = STATES.get("v:" + version.id);
            boolean busy = state != null && state.endsWith("...");
            int rowY = y;
            boolean visible = rowY + VERSION_ROW >= top && rowY <= bottom;
            if (visible) {
                Gfx.rect(rightX + 2, rowY, width - 2, VERSION_ROW - 3, installed ? 0x3355AA55 : 0x33FFFFFF);
                int badge = badgeColor(version.type);
                Gfx.rect(rightX + 5, rowY + 3, 10, 10, badge);
                String letter = version.type.isEmpty() ? "?" : version.type.substring(0, 1).toUpperCase(Locale.ROOT);
                text(font, letter, rightX + 8, rowY + 4, 0xFFFFFFFF);
                int nameW = width - buttonW - 26;
                String title = version.name != null && !version.name.isEmpty() ? version.name : version.number;
                text(font, font.method_955(title, nameW), rightX + 19, rowY + 3, 0xFFFFFFFF);
                StringBuilder info = new StringBuilder();
                info.append(version.number == null ? "" : version.number);
                if (!version.date.isEmpty()) {
                    info.append(" · ").append(version.date);
                }
                info.append(" · ").append(downloads(version.downloads));
                text(font, font.method_955(info.toString(), nameW), rightX + 19, rowY + 14, 0xFF9A9A9A);
                StringBuilder loaders = new StringBuilder();
                for (String loader : version.loaders) {
                    loaders.append(loaders.length() == 0 ? "" : ", ").append(loaderName(loader));
                }
                String third = state != null ? state : installed ? Lang.t("dl_installed") : loaders.toString();
                text(font, font.method_955(third, nameW), rightX + 19, rowY + 25, state != null || installed
                        ? 0xFF8AE68A : 0xFFB8B8B8);
                int bx = rightX + width - buttonW - 2;
                boolean enabled = !installed && !busy;
                boolean hover = enabled && in(mouseX, mouseY, bx, rowY + 8, buttonW, BUTTON_H);
                Gfx.button(bx, rowY + 8, buttonW, BUTTON_H, hover, enabled);
                String label = installed ? Lang.t("dl_installed_short") : Lang.t("dl_install");
                text(font, font.method_955(label, buttonW - 4), bx + (buttonW - Math.min(buttonW - 4,
                        font.method_954(label))) / 2, rowY + 14, enabled ? 0xFFFFFFFF : 0xFF707070);
                hitVersions.add(version.id);
                int index = hitVersions.size() - 1;
                if (enabled) {
                    hits.add(new int[] {bx, rowY + 8, buttonW, BUTTON_H, 1, index});
                }
                hits.add(new int[] {rightX + 2, rowY, width - buttonW - 6, VERSION_ROW - 3, 2, index});
            } else {
                hitVersions.add(version.id);
            }
            y += VERSION_ROW;
            if (detail.expanded.contains(version.id)) {
                String log = version.changelog == null || version.changelog.trim().isEmpty() ? Lang.t("dl_no_changelog")
                        : version.changelog.replaceAll("[#*`>]", "").trim();
                List<?> rows = font.method_971(log, width - 12);
                int shown = Math.min(rows.size(), 14);
                for (int i = 0; i < shown; i++) {
                    if (y + 10 >= top && y <= bottom) {
                        text(font, String.valueOf(rows.get(i)), rightX + 8, y, 0xFFC8C8C8);
                    }
                    y += 10;
                }
                if (rows.size() > shown) {
                    text(font, "...", rightX + 8, y, 0xFF9A9A9A);
                    y += 10;
                }
                y += 4;
            }
        }
        return y + 4;
    }

    private void drawLightbox(class_370 font, int mouseX, int mouseY) {
        Modrinth.Project project = selected;
        Detail detail = project == null ? null : details.get(key(project));
        Modrinth.Details meta = detail == null ? null : detail.meta;
        if (meta == null || lightbox >= meta.gallery.size()) {
            lightbox = -1;
            return;
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        Gfx.rect(0, 0, field_1230, field_1231, 0xF0000000);
        String[] item = meta.gallery.get(lightbox);
        int[] image = Gfx.remoteImage(item[0]);
        int maxW = field_1230 - 90;
        int maxH = field_1231 - 60;
        if (image == null) {
            text(font, Lang.t("dl_image_loading"), field_1230 / 2 - 40, field_1231 / 2, 0xFFB8B8B8);
        } else if (image[0] != 0) {
            int w = Math.min(maxW, Math.max(image[1], Math.min(maxW, image[1] * 2)));
            int h = Math.max(1, image[2] * w / image[1]);
            if (h > maxH) {
                w = Math.max(1, w * maxH / h);
                h = maxH;
            }
            Gfx.textureRect(image[0], (field_1230 - w) / 2, 24 + (maxH - h) / 2, w, h);
        }
        if (item[1] != null && !item[1].isEmpty()) {
            String caption = font.method_955(item[1], field_1230 - 20);
            text(font, caption, (field_1230 - font.method_954(caption)) / 2, field_1231 - 28, 0xFFFFFFFF);
        }
        String counter = (lightbox + 1) + " / " + meta.gallery.size();
        text(font, counter, (field_1230 - font.method_954(counter)) / 2, 8, 0xFFB8B8B8);
        int arrowY = field_1231 / 2 - 14;
        arrow(font, "<", 8, arrowY, mouseX, mouseY, lightbox > 0);
        arrow(font, ">", field_1230 - 38, arrowY, mouseX, mouseY, lightbox < meta.gallery.size() - 1);
        Gfx.button(field_1230 - 28, 4, 22, 20, in(mouseX, mouseY, field_1230 - 28, 4, 22, 20), true);
        text(font, "X", field_1230 - 20, 10, 0xFFFFFFFF);
    }

    private void arrow(class_370 font, String label, int x, int y, int mouseX, int mouseY, boolean enabled) {
        Gfx.button(x, y, 30, 28, enabled && in(mouseX, mouseY, x, y, 30, 28), enabled);
        text(font, label, x + 13, y + 10, enabled ? 0xFFFFFFFF : 0xFF707070);
    }

    private void loadDetails(Modrinth.Project project) {
        final String id = key(project);
        if (details.containsKey(id)) {
            return;
        }
        final Detail detail = new Detail();
        details.put(id, detail);
        final List<String> loaders = projectLoaders(project);
        Thread thread = new Thread(() -> {
            try {
                Modrinth.Details loaded = Modrinth.details(project.id);
                detail.blocks = RichText.parse(loaded.body);
                detail.meta = loaded;
            } catch (Throwable error) {
                NyxRuntime.log("Details of " + project.slug + " failed: " + error);
                detail.error = String.valueOf(error.getMessage());
            }
        }, "Nyx-Details");
        thread.setDaemon(true);
        thread.start();
        Thread versions = new Thread(() -> {
            try {
                detail.versions = Modrinth.versions(project.id, loaders, packs);
            } catch (Throwable error) {
                NyxRuntime.log("Versions of " + project.slug + " failed: " + error);
                detail.versionsError = String.valueOf(error.getMessage());
            }
        }, "Nyx-Versions");
        versions.setDaemon(true);
        versions.start();
    }

    private static String loaderName(String loader) {
        if ("forge".equals(loader)) {
            return "Forge";
        }
        if ("legacy-fabric".equals(loader)) {
            return "Legacy Fabric";
        }
        return "Fabric";
    }

    private static boolean in(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    protected void method_1024(char character, int keyCode) {
        if (lightbox >= 0) {
            if (keyCode == KEY_ESCAPE) {
                lightbox = -1;
            } else if (keyCode == KEY_LEFT) {
                lightbox = Math.max(0, lightbox - 1);
            } else if (keyCode == KEY_RIGHT) {
                lightbox = Math.min(galleryCount() - 1, lightbox + 1);
            }
            return;
        }
        if (keyCode == KEY_ESCAPE) {
            leave();
        } else if (keyCode == KEY_BACKSPACE) {
            if (query.length() > 0) {
                query.deleteCharAt(query.length() - 1);
                searchAt = System.currentTimeMillis() + SEARCH_DELAY;
            }
        } else if (character >= ' ' && character != 127 && query.length() < 48) {
            query.append(character);
            searchAt = System.currentTimeMillis() + SEARCH_DELAY;
        }
    }

    private int galleryCount() {
        Modrinth.Project project = selected;
        Detail detail = project == null ? null : details.get(key(project));
        return detail == null || detail.meta == null ? 0 : detail.meta.gallery.size();
    }

    protected void method_1026(int mouseX, int mouseY, int button) {
        if (button != 0) {
            return;
        }
        layout();
        if (lightbox >= 0) {
            int arrowY = field_1231 / 2 - 14;
            if (in(mouseX, mouseY, 8, arrowY, 30, 28)) {
                lightbox = Math.max(0, lightbox - 1);
            } else if (in(mouseX, mouseY, field_1230 - 38, arrowY, 30, 28)) {
                lightbox = Math.min(galleryCount() - 1, lightbox + 1);
            } else {
                lightbox = -1;
            }
            return;
        }
        if (!packs && in(mouseX, mouseY, filterButtonX(), SEARCH_Y, SEARCH_H, SEARCH_H)) {
            filter = NyxLaunch.isForge() ? (filter + 1) % 3 : filter == 0 ? 2 : 0;
            search(0);
            return;
        }
        if (in(mouseX, mouseY, listX, buttonY, listW, BUTTON_H)) {
            leave();
            return;
        }
        for (int[] hit : pagerHits) {
            if (in(mouseX, mouseY, hit[0], pagerY, hit[1], PAGER_H)) {
                search(hit[2]);
                return;
            }
        }
        Modrinth.Project project = selected;
        if (project != null) {
            if (in(mouseX, mouseY, rightX, installY(), rightW, BUTTON_H)) {
                String state = STATES.get(key(project));
                if (!installedMap().containsKey(project.id) && (state == null || !state.endsWith("..."))) {
                    install(project, null);
                }
                return;
            }
            int tabsY = installY() + BUTTON_H + 4;
            int tabW = rightW / 3;
            if (in(mouseX, mouseY, rightX, tabsY, rightW, TAB_H)) {
                int chosen = Math.min(2, (mouseX - rightX) / tabW);
                if (chosen != tab) {
                    tab = chosen;
                    detailScroll = 0;
                }
                return;
            }
            if (overDetailBar(mouseX, mouseY)) {
                int thumb = detailThumbHeight();
                int top = detailThumbY();
                barGrab = mouseY >= top && mouseY < top + thumb ? mouseY - top : thumb / 2;
                detailBarDragging = true;
                dragDetailBar(mouseY);
                return;
            }
            if (mouseY >= contentTop && mouseY < listBottom) {
                for (int[] hit : hits) {
                    if (in(mouseX, mouseY, hit[0], hit[1], hit[2], hit[3])) {
                        useHit(project, hit);
                        return;
                    }
                }
            }
        }
        if (overBar(mouseX, mouseY)) {
            int thumb = thumbHeight();
            int top = thumbY();
            barGrab = mouseY >= top && mouseY < top + thumb ? mouseY - top : thumb / 2;
            barDragging = true;
            dragBar(mouseY);
            return;
        }
        pressedRow = -1;
        if (in(mouseX, mouseY, listX, LIST_TOP, listW, listBottom - LIST_TOP)) {
            int row = (mouseY - LIST_TOP + listScroll) / ROW;
            if (row >= 0 && row < rowCount()) {
                pressedRow = row;
            }
        }
    }

    private void useHit(Modrinth.Project project, int[] hit) {
        Detail detail = details.get(key(project));
        if (hit[4] == 1 && hit[5] < hitVersions.size()) {
            String id = hitVersions.get(hit[5]);
            if (detail != null && detail.versions != null) {
                for (Modrinth.Version version : detail.versions) {
                    if (version.id.equals(id)) {
                        install(project, version);
                        return;
                    }
                }
            }
        } else if (hit[4] == 2 && hit[5] < hitVersions.size() && detail != null) {
            String id = hitVersions.get(hit[5]);
            if (!detail.expanded.remove(id)) {
                detail.expanded.add(id);
            }
        } else if (hit[4] == 3) {
            lightbox = hit[5];
        } else if (hit[4] == 4 && hit[5] < hitLinks.size()) {
            class_388.method_1036(hitLinks.get(hit[5]));
            linkCopiedUntil = System.currentTimeMillis() + 2500L;
        }
    }

    protected void method_4259(int mouseX, int mouseY, int button, long time) {
        if (barDragging) {
            dragBar(mouseY);
        }
        if (detailBarDragging) {
            dragDetailBar(mouseY);
        }
    }

    protected void method_1032(int mouseX, int mouseY, int button) {
        if (button == 0 && pressedRow >= 0 && !barDragging) {
            int row = (mouseY - LIST_TOP + listScroll) / ROW;
            if (row == pressedRow && row < results.size()) {
                selected = results.get(row);
                detailScroll = 0;
                tab = 0;
                loadDetails(selected);
            }
        }
        pressedRow = -1;
        barDragging = false;
        detailBarDragging = false;
    }

    public void method_1035() {
        super.method_1035();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || lightbox >= 0) {
            return;
        }
        int step = wheel > 0 ? -ROW / 2 : ROW / 2;
        int mouseX = Mouse.getEventX() * field_1230 / field_1229.field_3801;
        if (mouseX >= rightX) {
            detailScroll = Math.max(0, Math.min(maxDetailScroll(), detailScroll + step));
        } else {
            listScroll = Math.max(0, Math.min(maxListScroll(), listScroll + step));
        }
    }

    private static void state(String key, String text) {
        synchronized (STATES) {
            STATES.put(key, text);
        }
    }

    private static final java.util.Set<String> PROVIDED_PROJECTS = new java.util.HashSet<String>(
            java.util.Arrays.asList("ghjoiQAl", "8nh1ehhB", "lCPiV9SO"));
    private static final String[] PROVIDED_FILES = {
        "legacy-fabric-api", "+unimixins", "unimixins", "gtnhmixins", "spongemixins", "mixinbooterlegacy"
    };

    private static boolean providedByNyx(String filename) {
        String name = filename.toLowerCase(java.util.Locale.ROOT);
        for (String prefix : PROVIDED_FILES) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private void install(Modrinth.Project project, Modrinth.Version chosen) {
        final List<String> loaders = projectLoaders(project);
        final String projectKey = key(project);
        final String versionKey = chosen == null ? null : "v:" + chosen.id;
        final String[] previous = installedMap().get(project.id);
        state(projectKey, Lang.t("dl_resolving"));
        if (versionKey != null) {
            state(versionKey, Lang.t("dl_resolving"));
        }
        Thread thread = new Thread(() -> {
            try {
                Modrinth.Version version = chosen != null ? chosen : Modrinth.bestVersion(project.id, loaders, packs);
                if (version == null) {
                    state(projectKey, Lang.t("dl_no_version"));
                    clear(versionKey);
                    return;
                }
                File target = packs ? new File(NyxRuntime.getGameDirectory(), "resourcepacks") : NyxRuntime.getModsDirectory();
                List<File> downloaded = new ArrayList<File>();
                if (!packs && previous == null) {
                    for (String[] dependency : version.requiredDependencies) {
                        if (dependency[0] != null && PROVIDED_PROJECTS.contains(dependency[0])) {
                            continue;
                        }
                        Modrinth.Version required = dependency[1] != null ? Modrinth.versionById(dependency[1])
                                : dependency[0] != null ? Modrinth.bestVersion(dependency[0], loaders) : null;
                        if (required == null || providedByNyx(required.file.filename)
                                || new File(target, required.file.filename).isFile()) {
                            continue;
                        }
                        state(projectKey, Lang.t("dl_dependency") + " " + required.file.filename + "...");
                        downloaded.add(Modrinth.download(required.file, target, null));
                    }
                }
                if (previous == null && new File(target, version.file.filename).isFile()) {
                    state(projectKey, Lang.t("dl_already"));
                    clear(versionKey);
                    refreshInstalled();
                    return;
                }
                downloaded.add(Modrinth.download(version.file, target, (done, total) -> {
                    int percent = total > 0 ? (int) (done * 100L / total) : 0;
                    String text = Lang.t("dl_downloading") + " " + percent + "%...";
                    state(projectKey, text);
                    if (versionKey != null) {
                        state(versionKey, text);
                    }
                }));
                boolean replaced = false;
                if (previous != null && !previous[1].equals(version.file.filename)) {
                    File old = new File(target, previous[1]);
                    replaced = old.isFile() && old.delete();
                }
                clear(versionKey);
                if (packs) {
                    installedPack = true;
                    state(projectKey, Lang.t("dl_pack_done"));
                    refreshInstalled();
                    return;
                }
                if (replaced) {
                    state(projectKey, Lang.t("dl_replaced"));
                    refreshInstalled();
                    return;
                }
                state(projectKey, Lang.t("dl_loading"));
                NyxRuntime.runOnRenderThread(() -> {
                    finish(projectKey, downloaded);
                    refreshInstalled();
                });
            } catch (Throwable error) {
                NyxRuntime.log("Install of " + project.slug + " failed: " + error);
                state(projectKey, Lang.t("dl_error") + error.getMessage());
                clear(versionKey);
            }
        }, "Nyx-Install");
        thread.setDaemon(true);
        thread.start();
    }

    private static void clear(String key) {
        if (key != null) {
            STATES.remove(key);
        }
    }

    private static void finish(String projectKey, List<File> files) {
        List<String> restart = new ArrayList<String>();
        for (File file : files) {
            HotLoader.Result result = HotLoader.load(file);
            if (!result.loaded) {
                restart.add(file.getName() + " (" + reason(result.reason) + ")");
            }
        }
        if (restart.isEmpty()) {
            state(projectKey, Lang.t("dl_loaded"));
        } else {
            state(projectKey, Lang.t("dl_restart") + " " + String.join(", ", restart));
        }
    }

    private static String reason(String code) {
        if (code == null) {
            return "?";
        }
        if (code.equals("forge")) {
            return Lang.t("dl_reason_forge");
        }
        if (code.startsWith("mixin: ")) {
            return Lang.t("dl_reason_mixin") + " " + code.substring(7);
        }
        if (code.equals("mixins") || code.equals("access widener")) {
            return Lang.t("dl_reason_mixins");
        }
        if (code.startsWith("entrypoint")) {
            return Lang.t("dl_reason_content");
        }
        if (code.startsWith("missing ")) {
            return Lang.t("dl_reason_missing") + " " + code.substring(8);
        }
        if (code.equals("already loaded")) {
            return Lang.t("dl_reason_loaded");
        }
        return code;
    }
}
