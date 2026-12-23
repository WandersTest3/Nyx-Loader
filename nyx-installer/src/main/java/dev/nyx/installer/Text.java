package dev.nyx.installer;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class Text {

    private static final Map<String, String[]> TEXTS = new HashMap<String, String[]>();
    private static boolean portuguese = "pt".equals(Locale.getDefault().getLanguage());

    static {
        put("title", "Instalador do Nyx Loader", "Nyx Loader Installer");
        put("subtitle", "Forge e Fabric juntos", "Forge and Fabric together");
        put("minecraft", "Vers\u00e3o do Minecraft", "Minecraft version");
        put("loader", "Vers\u00e3o do Nyx Loader", "Nyx Loader version");
        put("launcher", "Launcher", "Launcher");
        put("folder", "Pasta do launcher", "Launcher folder");
        put("folder_json", "Salvar em", "Save to");
        put("browse", "Procurar", "Browse");
        put("forge", "Incluir Forge (mods Forge e Fabric)", "Include Forge (Forge and Fabric mods)");
        put("forge_install", "Incluir Forge %s (instale o Forge antes)", "Include Forge %s (install Forge first)");
        put("forge_auto", "Incluir Forge %s (mods Forge e Fabric)", "Include Forge %s (Forge and Fabric mods)");
        put("forge_only", "Incluir Forge %s (s\u00f3 mods Forge)", "Include Forge %s (Forge mods only)");
        put("forge_first", "O Forge %s \u00e9 preparado na primeira abertura, com internet.", "Forge %s is prepared on the first launch, with internet.");
        put("forge_note", "Requer o Forge %s j\u00e1 instalado neste launcher.", "Requires Forge %s already installed in this launcher.");
        put("error_forge_instances", "Forge 1.13+ com o Nyx ainda n\u00e3o funciona em Prism/MultiMC.", "Forge 1.13+ with Nyx does not work on Prism/MultiMC yet.");
        put("separate", "Usar pasta separada para mods e mundos", "Use a separate folder for mods and worlds");
        put("install", "Instalar", "Install");
        put("installing", "Instalando...", "Installing...");
        put("close", "Fechar", "Close");
        put("retry", "Tentar de novo", "Try again");
        put("open_mods", "Abrir pasta de mods", "Open mods folder");
        put("open_folder", "Abrir pasta", "Open folder");
        put("loading", "Carregando vers\u00f5es...", "Loading versions...");
        put("ready", "Escolha as op\u00e7\u00f5es e clique em Instalar.", "Choose the options and click Install.");
        put("latest", "(mais recente)", "(latest)");
        put("detected", "(encontrado)", "(found)");
        put("official", "Minecraft Launcher (oficial)", "Minecraft Launcher (official)");
        put("prism", "Prism Launcher", "Prism Launcher");
        put("multimc", "MultiMC", "MultiMC");
        put("hmcl", "HMCL", "HMCL");
        put("other", "Outro (pasta .minecraft)", "Other (.minecraft folder)");
        put("json", "Android / FCL (salvar o JSON)", "Android / FCL (save the JSON)");
        put("step_version", "Baixando a vers\u00e3o...", "Downloading the version...");
        put("step_files", "Gravando os arquivos...", "Writing the files...");
        put("step_library", "Baixando bibliotecas", "Downloading libraries");
        put("step_done", "Conclu\u00eddo.", "Done.");
        put("done_official", "Nyx instalado. Feche e abra o Minecraft Launcher e escolha o perfil", "Nyx installed. Close and reopen the Minecraft Launcher and pick the profile");
        put("done_instance", "Nyx instalado. Feche e abra o launcher e inicie a inst\u00e2ncia", "Nyx installed. Close and reopen the launcher and start the instance");
        put("done_version", "Nyx instalado. Atualize a lista do launcher, inicie a vers\u00e3o", "Nyx installed. Refresh the launcher list and start the version");
        put("done_json", "Arquivo salvo. Copie para versions/Nyx-<Minecraft> no celular:", "File saved. Copy it to versions/Nyx-<Minecraft> on the phone:");
        put("error_index", "N\u00e3o foi poss\u00edvel carregar as vers\u00f5es. Verifique a internet.", "Could not load the versions. Check your internet connection.");
        put("error_install", "A instala\u00e7\u00e3o falhou:", "Installation failed:");
        put("error_variant", "Esta vers\u00e3o n\u00e3o tem essa op\u00e7\u00e3o.", "This version does not have that option.");
        put("error_folder", "Pasta n\u00e3o encontrada:", "Folder not found:");
        put("error_official", "Abra o Minecraft Launcher uma vez antes de instalar. N\u00e3o h\u00e1 perfis em", "Open the Minecraft Launcher once before installing. No profiles in");
        put("error_instances", "Esta pasta n\u00e3o \u00e9 do launcher. N\u00e3o existe", "This is not the launcher folder. Missing");
        put("error_profiles", "N\u00e3o foi poss\u00edvel ler", "Could not read");
    }

    private Text() {
    }

    private static void put(String key, String pt, String en) {
        TEXTS.put(key, new String[] {pt, en});
    }

    static void language(String code) {
        portuguese = code.toLowerCase(Locale.ROOT).startsWith("pt");
    }

    static String get(String key) {
        String[] pair = TEXTS.get(key);
        return pair == null ? key : pair[portuguese ? 0 : 1];
    }
}
