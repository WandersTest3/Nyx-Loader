package dev.nyx.mc171;

import dev.nyx.loader.NyxRuntime;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public final class Lang {

    private static final Map<String, String[]> TEXTS = new HashMap<String, String[]>();

    private static boolean loaded;
    private static boolean portuguese;
    private static int guiScale;

    static {
        put("mods", "Mods", "Mods");
        put("search", "Pesquisar...", "Search...");
        put("showing", "Exibindo %d mods e %d bibliotecas", "Showing %d mods and %d libraries");
        put("folder", "Abrir pasta de mods", "Open mods folder");
        put("done", "Conclu\u00eddo", "Done");
        put("site", "Site", "Website");
        put("issues", "Issues", "Issues");
        put("license", "Licen\u00e7a:", "License:");
        put("credits", "Cr\u00e9ditos:", "Credits:");
        put("authors", "Autores:", "Authors:");
        put("client", "Nyx", "Nyx");
        put("fabric", "Fabric", "Fabric");
        put("forge", "Forge", "Forge");
        put("library", "Biblioteca", "Library");
        put("empty", "Nenhum mod encontrado", "No mods found");
        put("hint", "Coloque arquivos .jar na pasta mods", "Put .jar files in the mods folder");
        put("copied", "Link copiado: ", "Link copied: ");
        put("folder_path", "Pasta de mods: ", "Mods folder: ");
        put("filter_all", "Filtro: tudo", "Filter: all");
        put("filter_mods", "Filtro: mods", "Filter: mods");
        put("filter_libs", "Filtro: bibliotecas", "Filter: libraries");
        put("by", "Por ", "By ");
        put("file", "Arquivo:", "File:");
        put("no_description", "Sem descri\u00e7\u00e3o.", "No description.");
        put("on", "Ligado", "On");
        put("off", "Desligado", "Off");
        put("config", "Configura\u00e7\u00f5es", "Settings");
        put("config_none", "Este mod n\u00e3o tem tela de configura\u00e7\u00e3o", "This mod has no settings screen");
        put("config_failed", "N\u00e3o foi poss\u00edvel abrir as configura\u00e7\u00f5es: ", "Could not open the settings: ");
        put("dl_tab_desc", "Descri\u00e7\u00e3o", "Description");
        put("dl_tab_gallery", "Galeria", "Gallery");
        put("dl_tab_versions", "Vers\u00f5es", "Versions");
        put("dl_versions_loading", "Carregando vers\u00f5es...", "Loading versions...");
        put("dl_no_versions", "Nenhuma vers\u00e3o para 1.7.10.", "No versions for 1.7.10.");
        put("dl_no_gallery", "Sem imagens na galeria.", "No gallery images.");
        put("dl_no_changelog", "Sem notas da vers\u00e3o.", "No changelog.");
        put("dl_installed_short", "Instalado", "Installed");
        put("dl_replaced", "Vers\u00e3o trocada. Reinicie o Minecraft para aplicar.", "Version replaced. Restart Minecraft to apply.");
        put("dl_categories", "Categorias:", "Categories:");
        put("dl_client", "Cliente:", "Client:");
        put("dl_server", "Servidor:", "Server:");
        put("dl_updated", "Atualizado:", "Updated:");
        put("dl_followers", "Seguidores:", "Followers:");
        put("dl_side_required", "obrigat\u00f3rio", "required");
        put("dl_side_optional", "opcional", "optional");
        put("dl_side_unsupported", "n\u00e3o suportado", "unsupported");
        put("late_button", "Novos mods (%d)", "New mods (%d)");
        put("late_progress", "Carregando %d%%", "Loading %d%%");
        put("late_waiting", "Aguardando carregamento.", "Waiting to be loaded.");
        put("late_ask_title", "Carregar mods novos?", "Load new mods?");
        put("late_ask_text", "Estes mods adicionam conte\u00fado ao jogo. Se carregar agora, voc\u00ea pode continuar jogando enquanto eles s\u00e3o preparados. Se deixar para depois, use o bot\u00e3o Novos mods na tela de mods.", "These mods add content to the game. If you load them now you can keep playing while they are prepared. If you leave it for later, use the New mods button on the mods screen.");
        put("late_ask_yes", "Carregar agora", "Load now");
        put("late_ask_no", "Mais tarde", "Later");
        put("late_leave_title", "Mods prontos", "Mods ready");
        put("late_leave_text", "Para aplicar os mods \u00e9 preciso sair do mundo e voltar ao menu. O jogo n\u00e3o ser\u00e1 fechado.", "To apply the mods you need to leave the world and return to the menu. The game will not be closed.");
        put("late_leave_yes", "Salvar e ir para o menu", "Save and go to the menu");
        put("late_leave_no", "Continuar jogando", "Keep playing");
        put("late_applying", "Aplicando mods...", "Applying mods...");
        put("late_applying_hint", "O jogo pode ficar parado por alguns segundos.", "The game may freeze for a few seconds.");
        put("late_done", "Mods aplicados", "Mods applied");
        put("late_failed_hint", "Reinicie o Minecraft para tentar carregar normalmente.", "Restart Minecraft to load it normally.");
        put("late_reason_coremod", "altera o jogo antes de iniciar", "changes the game before it starts");
        put("late_reason_nested", "traz bibliotecas dentro do arquivo", "ships libraries inside the file");
        put("late_reason_language", "usa outra linguagem de mod", "uses another mod language");
        put("late_reason_server", "s\u00f3 funciona em servidor", "only works on a server");
        put("late_reason_at", "muda acessos do jogo antes de iniciar", "changes game access before it starts");
        put("dl_open", "Baixar mods", "Get mods");
        put("dl_folder", "Pasta", "Folder");
        put("dl_title", "Baixar mods", "Get mods");
        put("dl_search", "Pesquisar...", "Search...");
        put("dl_searching", "Pesquisando...", "Searching...");
        put("dl_count", "%d de %d mods para 1.7.10", "%d of %d mods for 1.7.10");
        put("dl_error", "Erro: ", "Error: ");
        put("dl_more", "Mais resultados", "More results");
        put("dl_back", "Voltar", "Back");
        put("dl_hint", "Escolha um item na lista. S\u00f3 aparecem itens com vers\u00e3o para 1.7.10.",
                "Pick an item from the list. Only items with a 1.7.10 version are shown.");
        put("dl_install", "Baixar", "Download");
        put("dl_installed", "Instalado", "Installed");
        put("dl_loaders", "Loaders:", "Loaders:");
        put("dl_filter_all", "Filtro: todos", "Filter: all");
        put("dl_filter_forge", "Filtro: Forge", "Filter: Forge");
        put("dl_filter_fabric", "Filtro: Fabric", "Filter: Fabric");
        put("dl_resolving", "Procurando vers\u00e3o...", "Finding a version...");
        put("dl_no_version", "Nenhuma vers\u00e3o para 1.7.10 com Forge ou Fabric.", "No 1.7.10 version for Forge or Fabric.");
        put("dl_dependency", "Baixando depend\u00eancia", "Downloading dependency");
        put("dl_downloading", "Baixando", "Downloading");
        put("dl_loading", "Carregando...", "Loading...");
        put("dl_already", "J\u00e1 est\u00e1 na pasta de mods.", "Already in the mods folder.");
        put("dl_loaded", "Instalado e carregado sem reiniciar.", "Installed and loaded without restarting.");
        put("dl_restart", "Instalado. Reinicie o Minecraft para carregar:", "Installed. Restart Minecraft to load:");
        put("dl_reason_forge", "mod Forge", "Forge mod");
        put("dl_reason_mixins", "usa mixins", "uses mixins");
        put("dl_reason_content", "registra conte\u00fado na inicializa\u00e7\u00e3o", "registers content at startup");
        put("dl_reason_missing", "precisa de", "needs");
        put("dl_reason_loaded", "j\u00e1 carregado", "already loaded");
        put("dl_title_packs", "Baixar texturas", "Get resource packs");
        put("dl_search_packs", "Pesquisar texturas...", "Search resource packs...");
        put("dl_count_packs", "%d de %d texturas para 1.7.10", "%d of %d resource packs for 1.7.10");
        put("dl_pack_done", "Textura instalada. Ative na lista de resource packs.", "Resource pack installed. Enable it in the pack list.");
        put("dl_gallery", "Galeria", "Gallery");
        put("dl_image_loading", "Carregando imagem...", "Loading image...");
        put("dl_details_loading", "Carregando descri\u00e7\u00e3o...", "Loading description...");
        put("dl_reason_mixin", "mixin n\u00e3o aplic\u00e1vel ao vivo:", "mixin cannot be applied live:");
        put("update", "Atualizar", "Update");
        put("update_checking", "Procurando atualiza\u00e7\u00e3o...", "Checking for updates...");
        put("update_latest", "J\u00e1 est\u00e1 na vers\u00e3o mais recente.", "Already up to date.");
        put("update_unknown", "Este mod n\u00e3o foi encontrado no Modrinth.", "This mod was not found on Modrinth.");
        put("update_done", "Atualizado para %s. Reinicie o Minecraft para usar a nova vers\u00e3o.", "Updated to %s. Restart Minecraft to use the new version.");
        put("update_failed", "Falha ao atualizar: ", "Update failed: ");
        put("dl_packs", "Baixar", "Download");
        put("crash_title", "O Minecraft crashou", "Minecraft crashed");
        put("crash_saved", "O Nyx evitou que o jogo fechasse.", "Nyx kept the game from closing.");
        put("crash_chat_stay", "O jogo crashou e foi recuperado.", "The game crashed and was recovered.");
        put("crash_chat_left", "O jogo crashou e voc\u00ea saiu do mundo para evitar o fechamento.",
                "The game crashed and you left the world to keep it running.");
        put("crash_suspect", "Prov\u00e1vel culpado:", "Likely culprit:");
        put("crash_unknown", "n\u00e3o identificado", "not identified");
        put("crash_shaders_off", "Shaders desativados:", "Shaders disabled:");
        put("crash_report", "Relat\u00f3rio:", "Report:");
        put("crash_error", "Erro:", "Error:");
        put("crash_menu", "Menu principal", "Main menu");
        put("crash_copy_error", "Copiar erro", "Copy error");
        put("crash_copy_full", "Copiar completo", "Copy full");
        put("sum_title", "Resumo do crash (Nyx)", "Crash summary (Nyx)");
        put("sum_culprit", "Causa prov\u00e1vel:", "Likely cause:");
        put("sum_original", "Erro original (antes do crash):", "Original error (before the crash):");
        put("sum_also", "Outros erros registrados:", "Other logged errors:");
        put("sum_consequence", "Crash final (consequ\u00eancia do erro acima):", "Final crash (consequence of the error above):");
        put("sum_crash", "Crash:", "Crash:");
        put("notice_error", "Erro grave registrado por", "Serious error logged by");
        put("crash_copy", "Copiar relat\u00f3rio", "Copy report");
        put("crash_copied", "Relat\u00f3rio copiado", "Report copied");
    }

    private Lang() {
    }

    private static void put(String key, String pt, String en) {
        TEXTS.put(key, new String[] {pt, en});
    }

    public static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        File options = new File(NyxRuntime.getGameDirectory(), "options.txt");
        if (!options.isFile()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(options), "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("lang:")) {
                    portuguese = line.substring(5).trim().toLowerCase().startsWith("pt");
                } else if (line.startsWith("guiScale:")) {
                    try {
                        guiScale = Integer.parseInt(line.substring(9).trim());
                    } catch (NumberFormatException ignored) {
                        guiScale = 0;
                    }
                }
            }
        } catch (IOException error) {
            NyxRuntime.log("Could not read options.txt: " + error);
        }
    }

    public static int guiScale() {
        load();
        return guiScale;
    }

    public static String t(String key) {
        load();
        String[] pair = TEXTS.get(key);
        if (pair == null) {
            return key;
        }
        return portuguese ? pair[0] : pair[1];
    }
}
