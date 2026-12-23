<p align="center"><img src="assets/icon.png" width="128" alt="Nyx"></p>

# Nyx Loader

Mod loader client-side para Minecraft Java Edition. Em desenvolvimento.

**Versão atual: 0.0.21**: um único loader para várias versões do Minecraft, da **1.6.1** à **26.3**. Há mods Forge na **1.7.10** e da **1.13.2** à **26.3**; mods **Fabric** em todas as versões listadas sem Forge.

## Como funciona

Desde a 0.0.4 o Nyx tem lançador próprio e não usa mais o LaunchWrapper.

1. O launcher inicia `dev.nyx.loader.launch.NyxMain` com Java 21.
2. Na primeira vez, o Nyx remapeia o `client.jar` dos nomes ofuscados para os nomes **intermediary** do Legacy Fabric (`net.minecraft.class_1600`, `method_2921`...). O resultado fica em `<pasta do jogo>/.nyx/remapped/` e é reutilizado.
3. Um classloader próprio (`NyxClassLoader`) carrega o jogo remapeado e os mods. Cada classe passa por: patches do Nyx (ASM), access wideners, remoção de código `@Environment(SERVER)` e Mixin.
4. Patches do Nyx no jogo:
   - `class_1600.method_2921` (inicialização): entrypoints Fabric `main`/`client` antes da criação da janela e mods do Nyx no fim;
   - `class_1600.method_2954` (tick) e `method_6648` (antes de `Display.update()`, HUD, teclas e FPS);
   - `EntityRenderer.updateCameraAndRender` e `GuiScreen.handleMouseInput`: botão Mods sobre as telas do jogo;
   - `ClientBrandRetriever`: marca `nyx`.

## Forge + Fabric juntos

Desde a 0.0.10, quando o Forge 1.7.10 (10.13.4.1614) está nas bibliotecas, o Nyx roda o **Forge original** e os mods Fabric na mesma partida:

- O Nyx tem uma implementação própria do LaunchWrapper (`net.minecraft.launchwrapper`) que funciona no Java 21 e executa o `FMLTweaker` do Forge.
- Correções aplicadas ao Forge durante o carregamento: sem `SecurityManager` (removido do Java 21), `EnumHelper` e object holders via `Unsafe`/MethodHandles, Pack200 do Commons Compress para os binpatches, adaptadores `RemappingClassAdapter`/`RemappingMethodAdapter` para o ASM 9, visitantes ASM5 promovidos para ASM9, emulação de `Field.modifiers` para mods antigos e campos `static final` do Minecraft liberados para reflexão.
- Com o Forge, o jogo usa os nomes SRG/MCP do Forge. Classes dos mods Fabric (e do próprio Nyx) são convertidas de intermediary para SRG ao carregar, incluindo strings de anotações e constantes, refmaps do Mixin e access wideners.
- Mixins Fabric que não encaixam no código alterado pelo Forge não derrubam o jogo: o injetor é ignorado e o handler não usado é removido. A lista `config/nyx/forge-disabled-mixins.txt` desliga mixins específicos.
- A Legacy Fabric API é do próprio Nyx (ver 0.0.13 e 0.0.14) e funciona igual com e sem Forge. Módulos do jar oficial que substituem registros (registry-sync, block, item, entity, biome, effect, enchantment) não existem no Nyx; mods Fabric que dependem deles mostram o motivo no log.
- Sem o Forge nas bibliotecas, o Nyx volta ao modo só Fabric da 0.0.4 e avisa no log quando encontra um mod Forge.
- O ModMenu lista mods Forge (tag verde), Fabric (laranja) e Nyx (azul).
- Na primeira execução com Forge, o Nyx cria `config/splash.properties` com `enabled=false`, porque a tela de splash do Forge costuma travar em launchers Android.

## Novidades da 0.0.21

- Corrigido o conflito de MixinExtras quando o próprio Forge já traz o MixinExtras.
- Corrigido o erro `compatibility level JAVA_25 which is not recognised` em mods Fabric sobre o Forge.

## Novidades da 0.0.20

- Instalador Android: botão **Atualizar Nyx instalado**. Atualiza as versões do Nyx encontradas na pasta do launcher e guarda o JSON anterior como `.json.bak`. Os mods não são alterados.

## Novidades da 0.0.19

- Corrigido o erro `Modules ... export package com.llamalad7.mixinextras` ao abrir com Forge e mods Fabric.
- A Fabric API colocada em `mods/` passa a ser ignorada no Forge, com aviso no log. O Nyx não inclui a Fabric API.
- Mods NeoForge não funcionam no Forge: use a versão Forge do mod.

## Novidades da 0.0.18

- **Forge 1.13+ sem instalação prévia**: na primeira abertura o Nyx baixa o instalador oficial do Forge e gera os arquivos dentro do próprio jogo. Precisa de internet e demora mais só nessa vez.
- Se a geração for interrompida, ela recomeça na próxima abertura.
- Testado em Linux, partindo de uma pasta sem Forge. Não testado em celular.

## Novidades da 0.0.17

- **Forge 1.13+**: o Nyx abre o Forge original (ModLauncher, BootstrapLauncher e ForgeBootstrap). JSON em `launcher/versions/<Minecraft>/0.0.17-forge.json`.
- Só na 0.0.17: instale antes no launcher a mesma versão do Forge. A 0.0.18 não precisa.
- Versões: 1.13.2, 1.14.2 a 1.14.4, 1.15 a 1.15.2, 1.16.1 a 1.16.3, 1.16.5, 1.17.1, 1.18 a 1.18.2, 1.19 a 1.19.4, 1.20 a 1.20.4, 1.20.6, 1.21, 1.21.1, 1.21.3 a 1.21.11, 26.1 a 26.3.
- **Java** com Forge: 8 até a 1.16.5, 17 da 1.17 à 1.20.4, 21 da 1.20.6 à 1.21.11, 25 na 26.x.
- **Forge + Fabric juntos** na 1.21.1, 1.21.3 a 1.21.11 e 26.1 a 26.3: o Nyx converte os mods Fabric de `mods/` em `mods/nyx-fabric.jar` antes de o Forge carregar. Nas outras versões com Forge, não coloque mods Fabric na pasta.
- Limites do Fabric sobre o Forge: a Fabric API não funciona (mods que dependem dela são ignorados, com aviso no log) e alguns mixins que mexem em construtores não são aplicados.
- Instalador: `installer/NyxInstaller-0.0.17.apk`, `.exe` e `.jar` oferecem o Forge 1.13+ (desmarcado por padrão).
- Sem botão Mods nem tela de crash do Nyx no Forge 1.13+.
- 1.16.4 ficou de fora: o próprio Forge dela quebra no Java 8 atual.
- Fabric adicionado na 1.14.4, que faltava na 0.0.16.
- Testado em Linux: cada versão com Forge abriu até o menu com um mod Forge de teste. Forge com mods Fabric abriu até o menu; entrada em mundo testada na 1.21.1. Não testado em celular.

## Novidades da 0.0.16

- **Um jar para todas as versões**: a versão do jogo é detectada ao iniciar. Há um JSON por versão do Minecraft em `launcher/versions/`.
- Versões: 1.6.1, 1.6.2, 1.6.4, 1.7.2 a 1.7.10, 1.8 a 1.8.9, 1.9.4, 1.10.2, 1.11.2, 1.12.2, 1.13.2, 1.14 a 1.21.11, 26.1 a 26.3.
- **Java 21** até a 1.21.11 e **Java 25** na 26.x.
- Sem Forge, fora da 1.7.10: só mods Fabric. A Fabric API (ou Legacy Fabric API) vai na pasta `mods/`. Ainda não há botão Mods, download do Modrinth nem tela de crash do Nyx.
- Forge 1.8.9 e 1.12.2 ainda não foi implementado.
- Testado em Linux: cada versão listada abriu até o menu com um mod de teste (entrypoint e mixin). Entrada em mundo testada na 1.21.1. Não testado em celular.
- 26.4 e 26.4.1 ficaram de fora: não abrem no ambiente de teste, com ou sem o Nyx.

## Novidades da 0.0.15

- **Diagnóstico de crash**: o Nyx guarda os erros graves do log (FATAL e bibliotecas nativas que não abrem) e, quando o jogo cai, mostra o **erro original** e o mod dono dele, separado do crash final, que muitas vezes é só consequência. A tela tem **Copiar erro** (resumo) e **Copiar completo** (relatório inteiro), e o arquivo em `crash-reports/` começa com o mesmo resumo. Se um mod derruba o servidor interno antes de o mundo abrir, o Nyx fecha a conexão pendente e volta para essa tela em vez de fechar o jogo.
- **Página de mods**: páginas de 20 com anterior/próxima, abas Descrição, Galeria e Versões, qualquer versão antiga para 1.7.10 pode ser baixada, notas de cada versão, galeria ampliada, links, barras de rolagem e aviso de instalado (por SHA-1). Trocar de versão apaga o arquivo anterior.
- **Carregar mods com o jogo aberto**: mods Forge e Fabric só de cliente entram na hora, até dentro do mundo. Mods que adicionam blocos, itens ou biomas perguntam **Carregar agora** ou **Mais tarde**; o preparo acontece enquanto se joga, depois o Nyx pede para voltar ao menu e aplica sem fechar o jogo. Arquivos novos colocados em `mods/` aparecem no botão **Novos mods** da tela de mods. Coremods, mixins de mods Forge, access transformers e bibliotecas embutidas continuam exigindo reinício, e a tela diz o motivo.
- **Botão Mods** em todas as telas do jogo (menus, opções, pausa), menos em telas de outros mods e nas interfaces do jogo (inventário, baús, chat, placas).
- **Instalador**: app Android (`installer/NyxInstaller-0.0.15.apk`) e janela para PC (`.exe` e `.jar`).

## Novidades da 0.0.14

- **Mods do Ornithe (OSL)**: mods que usam os nomes do Ornithe (`net.minecraft.unmapped.C_...`, `m_...`, `f_...`) são convertidos ao carregar para os nomes do Nyx (classes, métodos, campos, strings de anotações, refmaps e configs de mixin), com a tabela Calamus 1.7.10 embutida no jar. O resultado fica em `.nyx/nested/ornithe/`. O Nyx fornece os módulos `osl-entrypoints` (`init`, `client-init`, `server-init`: `ModInitializer`, `ClientModInitializer`, `ServerModInitializer`) e `osl-resource-loader` (texturas e traduções do mod são carregadas automaticamente). Na conversão, `Logger.info/debug/...(String, Object...)` do log4j recente são trocados pela forma com array que o log4j 2.0-beta9 do 1.7.10 tem, e `Int2ObjectOpenHashMap`, `Object2ObjectOpenHashMap`, `ObjectArrayList` e `ObjectOpenHashSet` do fastutil viram as classes equivalentes de `java.util`.
- **Rede do cliente** (Legacy Fabric API): `ClientPlayNetworking`, `ClientPlayConnectionEvents` (`INIT`, `JOIN`, `DISCONNECT`) e `C2SPlayChannelEvents`, com e sem Forge.
- **Permissões** (Legacy Fabric API): `PermissionsApiHolder`, `PlayerPermissionsApi` e `PermissibleCommandSource` (o jogador implementa a interface; sem API registrada vale o nível de operador 2).

## Novidades da 0.0.13

- **CurseForge removido**: a tela de download, o botão Atualizar e a tela de texturas usam só o Modrinth. A chave `nyx/curseforge.key` não é mais lida.
- **Mixin para mods Forge sem UniMixins**: o Nyx aplica sozinho os mixins dos mods Forge (manifesto `MixinConfigs`/`MixinConnector`, coremods com `IEarlyMixinLoader` e `@LateMixin`). As APIs do GTNHMixins, MixinBooterLegacy, SpongeMixins e os builders da UniMixins estão dentro do Nyx, e o FML vê os mods `unimixins`, `gtnhmixins`, `spongemixins`, `mixinbooterlegacy` e `mixinextras` como presentes. Jars da UniMixins, GTNHMixins, SpongeMixins e MixinBooterLegacy colocados em `mods/` são ignorados. Classes que usam o ASM realocado (`org.spongepowered.asm.lib`) são convertidas para o ASM normal.
- **Legacy Fabric API nativa**: o Nyx fornece o mod `legacy-fabric-api` 1.13.5 e os módulos usados pelos mods 1.7.10 do Modrinth: eventos (`Event`, `EventFactory`), `ClientTickEvents`, `ServerTickEvents`, `ServerLifecycleEvents`, teclas (`KeyBindingHelper`), comandos v1 (`CommandRegistry`, `CommandRegistrationCallback`), rede do servidor (`ServerPlayConnectionEvents`, `ServerPlayNetworking`, `PacketByteBufs`, `PacketSender`), logger, utilitários (`Identifier`, `TriState`, `ServerUtils`...) e o carregamento de texturas, traduções e sons dos mods Fabric. Não precisa baixar a Legacy Fabric API; se o jar oficial estiver em `mods/`, ele é substituído pela do Nyx.
- **Sem bibliotecas extras de imagem**: o decodificador WebP (ícones e galeria do Modrinth) agora é do Nyx, sem TwelveMonkeys. O JSON ficou só com o Nyx, ASM, Mixin, mapeamentos e, no JSON com Forge, as bibliotecas do Forge.
- O download do Modrinth não baixa mais dependências que o Nyx já fornece (Legacy Fabric API, UniMixins, GTNHMixins, SpongeMixins).
- Correções: classes carregadas de novo durante a própria transformação (Crash Assistant) e mods com métodos duplicados para os dois ASM (Omnilook com Forge).

## Novidades da 0.0.12

- **Mixin sem reiniciar**: mods com mixins agora carregam ao vivo. O Nyx aplica o mixin e redefine a classe já carregada com `Instrumentation.redefineClasses` (o agente se anexa ao próprio processo). Métodos novos, campos `@Unique`, lambdas e interfaces (accessors/duck) são tratados movendo o código novo para uma classe auxiliar. Não dá para aplicar ao vivo: mudança em `<clinit>`, na superclasse ou nos modificadores da classe, chamadas `super` em handlers, e access wideners em classes já carregadas. Nesses casos o mod pede reinício e diz o motivo. Instâncias já criadas não recebem o valor inicial de campos novos. Depende de a JVM permitir o auto-anexo (`jdk.attach`); sem isso o mod pede reinício.
- **CurseForge** (removido na 0.0.13).
- **Atualizar mod**: botão **Atualizar** no ModMenu. Procura a versão mais nova pelo SHA-1 (Modrinth) ou pela impressão digital do arquivo (CurseForge), baixa a nova e apaga a antiga. A nova versão vale depois de reiniciar.
- **Descrição e galeria**: ao selecionar um mod, a descrição mostra as imagens e a galeria do projeto (WebP incluído).
- **Texturas**: a tela de resource packs ganhou o botão **Baixar**, que busca texturas no Modrinth e no CurseForge e salva em `resourcepacks/`.

## Novidades da 0.0.11

- **Cache de classes**: o resultado das transformações (Forge, OptiFine, remapeamento, patches do Nyx) fica em `.nyx/class-cache/` e é reaproveitado na próxima abertura. Classes alteradas por Mixin não entram no cache. O cache é descartado quando muda algum arquivo em `mods/`, o classpath, a configuração em `config/` ou a versão do Nyx, e também quando a abertura anterior não chegou ao menu principal. Desligue com `class-cache=false` em `config/nyx/loader.properties`.
- **Recuperação de crash**: quando o jogo crasha no cliente, o Nyx salva o relatório em `crash-reports/`, aponta o provável mod culpado (pela pilha do erro e pelos handlers de Mixin) e mantém o jogo aberto. Dentro do mundo, a tela é fechada e a mensagem aparece no chat. Fora do mundo, ou se o servidor integrado crashar, o mundo é fechado e uma tela mostra o culpado e o trecho do erro. Se o crash envolver shaders do OptiFine (ou acontecer até 60 s depois de trocar de shader), o shader é desativado e salvo como `OFF`. Depois de 3 crashes em 30 s o Nyx desiste e o jogo fecha como antes. Desligue com `crash-recovery=false` em `config/nyx/loader.properties`.
- **Configurações no ModMenu**: ao passar o mouse no ícone de um mod que tem tela de configuração, o ícone escurece 25% e mostra três barras; clicar abre as configurações. O mod selecionado também ganha um botão no canto superior direito dos detalhes. Funciona com `guiFactory` do Forge, entrypoint `modmenu` de mods Fabric, OptiFine (abre as configurações de vídeo) e mods do Nyx.
- **Baixar mods do Modrinth**: o botão **Baixar mods** no ModMenu pesquisa mods com versão para 1.7.10 (Forge e Fabric/Legacy Fabric), baixa a versão mais nova com dependências obrigatórias e confere o SHA-1. Mods do Nyx sem mixins e mods Fabric só de cliente (apenas entrypoints `client`/`modmenu`, sem mixins, access widener ou jar-in-jar) carregam na hora, sem reiniciar. Mods Forge pedem reinício; mods com mixins carregam ao vivo quando o mixin permite (ver 0.0.12).

## Compatibilidade com Fabric

- Lê `fabric.mod.json` (schema 1): entrypoints `preLaunch`, `main`, `client` (classe, `Classe::campo` ou `Classe::método`), `languageAdapters`, `mixins`, `accessWidener`, `jars` (jar-in-jar), `depends`/`recommends`/`suggests`/`breaks`/`conflicts`, `provides`, `environment`, `icon`, `contact`, `custom`.
- API `net.fabricmc.loader.api` (`FabricLoader`, `ModContainer`, `ModMetadata`, `Version`, `SemanticVersion`, `VersionPredicate`, `MappingResolver`, `ObjectShare`, entrypoints) e `net.fabricmc.api`. A implementação é do Nyx, com as mesmas assinaturas.
- Mixin: Fabric Mixin 0.17.5 (Mixin 0.8.7) e MixinExtras 0.5.5 (embutido no jar do Nyx). O Nyx se apresenta como `fabricloader` 0.20.1.
- Mods suportados: os feitos para **Minecraft 1.7.10 com Legacy Fabric** (mesmos nomes intermediary). A Legacy Fabric API vem dentro do Nyx. Mods Fabric de versões modernas não funcionam, porque as classes do jogo são outras.
- Se faltar uma dependência, o jogo não abre e o log mostra a lista dos problemas, por exemplo `keyyyyyyyy 3.2.0 requires java >=25, but found 21`.

## Criando um mod

Estrutura mínima do `.jar`:

```
nyx.mod.properties
seu/pacote/MeuMod.class
```

`nyx.mod.properties`:

```
id=meu-mod
name=Meu Mod
version=0.0.1
entrypoint=seu.pacote.MeuMod
```

`id` aceita apenas `a-z`, `0-9`, `_` e `-`. Todo o resto é opcional e aparece no ModMenu:

```
name=Meu Mod
version=0.0.1
description=O que o mod faz.
authors=Autor 1, Autor 2
license=MIT
website=https://exemplo.com
issues=https://exemplo.com/issues
icon=assets/meumod/icon.png
```

`icon` é o caminho de um PNG dentro do `.jar`.

```java
public class MeuMod implements NyxMod {

    @Override
    public void onInitialize() {
        Nyx.onClientTick(this::tick);
    }

    private void tick() {
    }
}
```

API do Nyx (`dev.nyx.api.Nyx`):

| Método | O que faz |
| --- | --- |
| `onClientTick(Runnable)` | roda a cada tick do cliente |
| `onHud(HudRenderer)` | desenha por cima do jogo a cada frame (`NyxGraphics`: `fillRect`, `drawString`, `stringWidth`, `width`, `height`, `fps`, `frameTimeMillis`, `inGame`, `screenOpen`) |
| `registerKey(modId, nome, tecla, Runnable)` | atalho de teclado; a tecla pode ser trocada em `config/nyx/keys.properties` |
| `getConfig(modId)` | `NyxConfig` em `config/nyx/<id>.properties` (`get`, `getInt`, `getBoolean`, `set`, `setDefault`, `save`) |
| `getFps()` | FPS atual |
| `getGameDirectory()`, `getModsDirectory()`, `getConfigDirectory()` | pastas |
| `isModLoaded(String)`, `log(String)` | utilidades |
| `onFrame(Runnable)` | roda no começo de cada frame, na thread de renderização |
| `onWorldJoin(Runnable)`, `onWorldLeave(Runnable)` | entrar e sair de um mundo |
| `onScreenChange(ScreenListener)` | troca de tela (recebe a anterior e a nova, ou `null`) |
| `runOnRenderThread(Runnable)`, `isRenderThread()` | executa na thread do OpenGL; use para qualquer chamada de renderização feita fora dela |
| `sendClientMessage(String)` | mensagem local no chat (aceita códigos `§`) |
| `getMinecraft()`, `getFrameTimeMillis()` | instância do jogo e tempo do último frame |
| `registerConfigScreen(modId, ConfigScreenFactory)` | tela de configuração própria (`create(parent)` devolve um `GuiScreen`) |

`NyxOptions` cria uma tela de configuração pronta, salva em `config/nyx/<id>.properties`:

```java
NyxOptions.of("meu-mod")
        .title("Meu Mod")
        .toggle("ativo", "Ativado", true)
        .cycle("modo", "Modo", "rapido", "rapido", "bonito")
        .slider("distancia", "Distância", 8, 2, 32)
        .onSave(this::recarregar)
        .register();
```

Para liberdade total, `nyx.mod.properties` aceita `mixins=` (configs Mixin separadas por vírgula) e `accessWidener=`, como um mod Fabric. As classes do Minecraft são as **intermediary** do Legacy Fabric (`net.minecraft.class_1600`...) e o Nyx converte para os nomes do Forge quando ele está presente.

Ações de teclas só disparam sem nenhuma tela aberta.

Classes do LWJGL 2 (`Display`, `Keyboard`, `Mouse`, `GL11`) podem ser usadas diretamente.

Dependências do mod (escopo `provided`): `dev.nyx:nyx-loader` e `org.lwjgl.lwjgl:lwjgl:2.9.1`. Veja `examples/`.

## ModMenu

O Nyx adiciona um botão com o ícone do osso no canto superior das telas do jogo (à esquerda dentro do mundo). Dentro do jogo, **Shift direito** abre o mesmo menu. A tela mostra só os mods da pasta `mods` e tem barra de pesquisa, filtro (tudo, mods, bibliotecas), lista de mods à esquerda (rolada pela barra do meio) e os detalhes do mod selecionado à direita (ícone, versão, autores, descrição, licença, arquivo, Site, Issues e configurações). Nesta versão o botão de abrir a pasta e os links tentam o navegador do sistema; se ele não existir (Android), o endereço aparece na tela e é copiado para a área de transferência. A tela segue o idioma de `options.txt` (português ou inglês).

## Exemplos

- `examples/hello-nyx`: escreve no log e muda o título da janela.
- `examples/session-timer`: mostra o tempo de sessão no título da janela, atualizado pelo hook de tick.
- `examples/fps-counter`: mostra FPS e tempo do quadro no canto da tela com `onHud`. **F6** liga e desliga; a tela de configuração (`NyxOptions`) no ModMenu define o canto, o fundo e o tempo do quadro.
- `examples/log-probe`: cria `logs/nyx-probe.log` na pasta do jogo (versão, Java, pasta e ticks), útil para confirmar que o Nyx está rodando.
- `examples/fabric-example`: mod **Fabric** com `ClientModInitializer`, um Mixin no menu principal (`class_624.method_1025`) e um access widener (`class_1600.field_3787`, o FPS interno do jogo). Serve de modelo para mods Fabric no Nyx.

## Compilar

Requer JDK 21 ou superior, Maven e Python 3.

```
mvn package
bash scripts/package-release.sh 0.0.4
```

A saída fica em `dist/`. O GitHub Actions faz o mesmo a cada push e, ao enviar uma tag `v*`, publica um Release.

## Instalar no Fold Craft Launcher (FCL)

O jeito mais fácil é o app `installer/NyxInstaller-0.0.15.apk`. Para fazer à mão:

1. No FCL, instale o Minecraft **1.7.10** normal com o nome **Nyx-1.7.10** e abra-o uma vez.
2. Copie `Nyx-1.7.10.json` (pasta `dist/`, com Forge) ou `Nyx-1.7.10-fabric-only.json` (sem Forge) para `versions/Nyx-1.7.10/` com o nome `Nyx-1.7.10.json`.
3. Nas configurações da versão, escolha **Java 21**.
4. Coloque mods do Nyx e mods Fabric (Legacy Fabric 1.7.10) em `versions/Nyx-1.7.10/mods` (versão isolada).
5. O FCL baixa sozinho `nyx-loader`, ASM 9.8, Fabric Mixin, os mapeamentos intermediary 1.7.10 do Legacy Fabric e, no JSON com Forge, o Forge 10.13.4.1614 e as bibliotecas dele.
6. No log procure `[Nyx] Nyx Loader 0.0.13` e a lista de mods carregados.

O `Nyx-1.7.10.json` tem a versão vanilla no patch `game` e o Nyx no patch `nyx` (`mainClass` `dev.nyx.loader.launch.NyxMain`, `javaVersion` 21).

## Limitações da 0.0.15

- Somente Minecraft 1.7.10 e somente cliente.
- Forge: testado com Biomes O' Plenty 2.1.0, JourneyMap, Et Futurum Requiem, ArchaicFix, BugTorch, EntityCulling, AppleCore, ItemPhysic e mods Fabric juntos. Coremods que dependem de detalhes do LaunchWrapper original ou do Java 8 podem falhar. Mixins de mods Forge que alteram classes do FML carregadas antes do Mixin (fase PREINIT) são ignorados com aviso no log. GTNHLib 0.12 e outros mods que exigem LWJGL 3 (lwjgl3ify) não funcionam.
- Legacy Fabric API do Nyx: não tem os módulos de registros (registry-sync, block, item, entity, biome, effect, enchantment), command-api-v2 (biblioteca de comandos Sponge usada por mods de servidor como taterlib) nem os eventos de chunk/entidade. As permissões não são ligadas aos comandos do jogo, só à API. `ServerPlayNetworking.canSend` sempre responde que pode enviar. Os eventos de tick do mundo no cliente rodam no início e no fim de `WorldClient.tick`.
- OSL: só `osl-entrypoints` e `osl-resource-loader`. Mods Ornithe que usam outros módulos da OSL (rede, ciclo de vida, config...) não carregam. Só foi testado o Thorough Keybindings.
- Precisa de Java 21 ou mais novo.
- Mods Fabric precisam ser feitos para 1.7.10 (Legacy Fabric). Mods para outras versões são recusados pelo `depends` ou falham ao carregar.
- Resolução de dependências simplificada: em cada id fica a maior versão compatível. Mods dentro de outros (jar-in-jar) que não servem para 1.7.10 são ignorados.
- Coremods, mods Forge com mixins ou access transformer e mods com bibliotecas embutidas só carregam depois de reiniciar o Minecraft. Dos 42 mods Forge mais baixados analisados, 17 entram sem reiniciar.
- Mods que dependem de bibliotecas nativas de PC (como o Distant Horizons no Android) não passam a funcionar; o Nyx só mostra a causa.
- Testado em Linux com Java 21 (0.0.15): Storage Drawers, Mantle, Nature's Compass e Biomes O' Plenty aplicados com o jogo aberto; Neat e FPS Reducer carregados dentro do mundo; Perspective Nametag e Exit Confirmation (Fabric) carregados dentro do mundo. O app Android foi testado em um Android 11 emulado, com os provedores de pasta do FCL, do Zalith Launcher 2 e do PojavLauncher. O instalador de PC foi testado em Linux; o `.exe` e as instâncias do Prism/MultiMC não foram executados no Windows.
- A recuperação de crash não cobre crashes durante a abertura do jogo nem `OutOfMemoryError`.
- Testado em Linux com Java 21 (0.0.14): Thorough Keybindings (Ornithe) com e sem Forge, abrindo a tela de controles com as teclas de debug configuráveis; eventos de conexão do cliente (`INIT`, `JOIN`, `DISCONNECT`) e canais de rede registrados ao entrar e sair de um mundo, com e sem Forge.
- Testado em Linux com Java 21 (0.0.13): sem Forge e com Forge, Night Vision (tecla e tick), Repair Commands (comando no mundo), Crash Assistant (mensagem ao entrar), Zume (teclas e traduções), Omnilook, Exit Confirmation, Particle Rain e ModernKeyBinding; mundo criado e carregado. O decodificador WebP deu o mesmo resultado do `golang.org/x/image/webp` em imagens com e sem perda, com alfa e paleta. Em launchers Android ainda não foi testado.

## Licença

Veja `License.txt`.

## Biblioteca no repositório

O JSON do FCL baixa `nyx-loader` de `maven/dev/nyx/nyx-loader/<versão>/` (via `raw.githubusercontent.com`, branch `v<versão>`), então essas branches precisam continuar existindo.

## Bibliotecas de terceiros

- MixinExtras 0.5.5 (MIT), embutido em `META-INF/jars`, com a licença dentro do jar.
- Fabric Mixin, ASM e os mapeamentos intermediary do Legacy Fabric são baixados pelo launcher a partir dos repositórios oficiais; não são redistribuídos aqui.
- O decodificador WebP (`dev.nyx.loader.webp`) é uma conversão para Java do `golang.org/x/image` (BSD-3-Clause); a licença está em `META-INF/LICENSE-webp.txt` no jar.
- As classes `net.legacyfabric.*` do Nyx foram escritas do zero com as mesmas assinaturas públicas da Legacy Fabric API (Apache-2.0).

## Instalador e formato aberto

Abra `installer/NyxInstaller-0.0.16.exe` (Windows) ou o `.jar` (qualquer sistema com Java 8 ou mais novo) e escolha a versão do Minecraft, a versão do Nyx e o launcher:

| Launcher | O que é criado |
| --- | --- |
| Minecraft Launcher (oficial) | versão e perfil `Nyx-1.7.10`, com pasta separada em `.minecraft/nyx/1.7.10` (opcional) |
| Prism Launcher, MultiMC | instância `Nyx-1.7.10` |
| HMCL, outro | versão `Nyx-1.7.10` em `.minecraft/versions` |
| Android / FCL | só o arquivo `Nyx-1.7.10.json` |

No celular, instale `installer/NyxInstaller-0.0.15.apk` (Android 8 ou mais novo) e escolha as mesmas três opções. O app grava direto na pasta do launcher, sem root; na primeira vez o Android pede para confirmar a pasta.

| Launcher no Android | O que é criado |
| --- | --- |
| FCL (pasta compartilhada ou privada) | versão `Nyx-1.7.10` com pasta isolada |
| Zalith Launcher 1 e 2 | versão `Nyx-1.7.10` |
| PojavLauncher, Amethyst | versão e perfil `Nyx-1.7.10` |
| Outro launcher | versão `Nyx-1.7.10` na pasta `.minecraft` escolhida |

Só aparecem na lista os launchers instalados. O código fica em `nyx-installer-android/` (`gradle assembleRelease`; a assinatura vem de `signing.properties`, que não fica no repositório).

A lista de versões vem de `launcher/index.json` da branch `v*` mais nova. Pelo terminal: `java -jar NyxInstaller-0.0.16.jar --help`. O formato lido por launchers está em `launcher/README.md`.
