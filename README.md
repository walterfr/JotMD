# JotMD

[![Release](https://img.shields.io/github/v/release/walterfr/JotMD?label=Release)](https://github.com/walterfr/JotMD/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Pride Versioning](https://img.shields.io/badge/PrideVer-0.11.1-ff69b4)](https://pridever.org/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.21-7F52FF.svg)](gradle/libs.versions.toml)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84.svg)](app/build.gradle.kts)
[![Windows](https://img.shields.io/badge/Windows-Compose%20Desktop-0078D4.svg)](desktop/build.gradle.kts)
[![Sponsor](https://img.shields.io/badge/sponsor-%E2%99%A5-ea4aaa?logo=githubsponsors)](https://github.com/sponsors/walterfr)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-apoiar-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/walterfr)

Leitor e editor de Markdown nativo para **Android** e **Windows Desktop**, com UI/UX inspirada no [Typora](https://typora.io/). Construído **100% em Jetpack Compose / Compose Multiplatform**, sem WebView e sem telemetria.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/1.png" alt="Documento renderizado no tablet: sumário, títulos, fórmula e código" width="49%">
  <img src="fastlane/metadata/android/en-US/images/tenInchScreenshots/3.png" alt="Modo código-fonte no tema escuro Night" width="49%">
</p>
<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" alt="Listas, tarefas, código e tabela em tela vertical" width="32%">
</p>

- **Android:** acesso só aos arquivos e pastas que você escolher (*Storage Access Framework*). Inclusão no F-Droid em revisão (MR `!59583` no `fdroiddata`); a receita enviada é [`fdroid/io.github.walterfr.jotmd.yml`](fdroid/io.github.walterfr.jotmd.yml).
- **Windows:** shell desktop JVM compartilhando `:core-md` e os fontes de `:editor` com suporte a árvore de pasta em tempo real, atalhos e pacotes nativos (`.msi`, `.exe` e `.zip` portátil).

---

## Download

Baixe os instaladores e checksums (`SHA256SUMS.txt`) na página de [**GitHub Releases**](https://github.com/walterfr/JotMD/releases/latest) ou no [**itch.io**](https://walterfr.itch.io/jotmd):

[<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/walterfr/JotMD)

**Android via [Obtainium](https://github.com/ImranR98/Obtainium):** toque no selo acima ou adicione `https://github.com/walterfr/JotMD` no Obtainium; ele baixa o APK dos releases e atualiza a cada versão nova (pode desligar a verificação do próprio JotMD nas Preferências).

| Plataforma | Artefato | Observação |
|---|---|---|
| Android 8.0+ | `jotmd-android-0.11.1.apk` | Assinado via release CI; com atualização pelo próprio app (permissões de internet e de instalar pacotes) |
| Windows (x64) | `jotmd-windows-0.11.1.msi` | Instalador Windows padrão (WiX) com associação `.md` |
| Windows (x64) | `jotmd-windows-0.11.1-setup.exe` | Instalador executável com associação `.md` |
| Windows (x64) | `jotmd-windows-0.11.1-portable.zip` | Versão portátil (extraia e execute `JotMD.exe`) |

**Atualizações:** o APK do GitHub/itch.io e o app de desktop consultam a API do GitHub ao abrir (desligável nas Preferências). O APK e a instalação MSI/EXE atualizam o próprio app; a versão portátil só abre a página do release. O build do F-Droid não tem rede.

---

## Funcionalidades

### Editor
- **Edição no próprio texto formatado, sem painel de prévia:** o bloco em que você está mostra o Markdown cru; os demais aparecem renderizados.
- **Edição inteligente estilo Typora:**
  - `SmartEnter`: continua listas (`-`, `*`, `+`, `1.`, `- [ ]`), citações (`>`) e sai da estrutura em item vazio ou ao fim de front matter YAML.
  - `SmartBackspace` em cascata: remove checkbox, marcador de lista/citação, reduz indentação antes de fundir com o bloco anterior (com proteção contra eco stale do teclado virtual Android/SwiftKey).
  - `SmartTab` (`Tab`/`Shift+Tab`), `SmartPair` (auto-fechamento e envolvimento de seleção) e `SmartDelete` nas fronteiras de bloco.
  - Undo/Redo por documento com coalescência temporal (~500 ms).
- **Seu arquivo não é reformatado:** o que você não editou fica byte a byte igual.
- **Autocompletar:** `/` (comandos), `[[` (notas), `#` (tags) e `:emoji:`.
- **Emoji** por código (`:rocket:`), **barra de ferramentas** de formatação e **Copiar como** Markdown, HTML ou texto puro.

### Sintaxe Suportada
- Títulos ATX (`#`–`######`) e Setext (`===` / `---`)
- Parágrafos, regras horizontais (`---`), negrito, itálico, riscado (`~~texto~~`), sublinhado (`<u>texto</u>`) e marca-texto (`==highlight==`)
- Front matter YAML (`---` na linha 1)
- Citações e **GitHub Alerts** (`> [!NOTE]`, `> [!TIP]`, `> [!IMPORTANT]`, `> [!WARNING]`, `> [!CAUTION]`)
- Listas aninhadas, ordenadas e **listas de tarefas** (`- [ ]` / `- [x]`) clicáveis
- **Tabelas GFM** alinhadas (`:--`, `:-:`, `--:`): inserção `3x4` (`Ctrl+T` / botão `Tabela` / `⊞`), adição/remoção de linhas e colunas (até 40 colunas), reordenação (`↑Lin`, `↓Lin`, `←Col`, `→Col`) e ciclo de alinhamento
- **Blocos de código cercado e indentado** com realce sintático (Kotlin/Java, JS/TS, Python, Rust/Go, SQL, Shell, YAML, JSON)
- **Fórmulas LaTeX** inline (`$...$`, evitando falsos positivos com preços como `$5 e $10`) e em bloco (`$$...$$`) convertidas nativamente para Unicode
- **Notas de rodapé** (`[^id]` clicável com salto até `[^id]: definição`) e **links por referência** (`[texto][ref]`, `[ref][]`, `[ref]`)
- **Sumário (`[TOC]`, `{:toc}`, `[[_TOC_]]`):** widget clicável no editor, âncoras HTML e sumário estruturado no PDF
- **WikiLinks e Tags:** `[[wikilinks|alias]]` clicáveis para abrir notas da pasta e `#tags` (corpo e YAML) clicáveis para filtrar

### Modos de Leitura, Escrita & Temas
- **Modo leitura:** bloqueia a edição; as caixas de tarefa continuam clicáveis.
- **Conforto de leitura:** fonte do tema, sans, serif ou mono; entrelinha; barra de progresso; posição de rolagem lembrada; imagem ampliada ao toque; botão `Copiar` nos blocos de código; tela cheia no Android.
- **5 temas do Typora:** `GitHub`, `Newsprint`, `Pixyll`, `Whitey` e `Night` (escuro).
- **Modo Código Fonte (`</>` / `Ctrl+/`):** realce sintático em Markdown ao vivo via `VisualTransformation` (comprimento 1:1 preservando cursor) e gutter seletivo numerando apenas linha `1`, linha ativa, múltiplos de `10` e última linha.
- **Modo Foco (`Foco`):** reduz opacidade de blocos inativos durante a digitação.
- **Modo Máquina de Escrever (`Máquina` / `F9`):** mantém o bloco ativo centralizado na viewport.
- **Coluna centralizada:** largura máxima `860.dp` no modo visual e `800.dp` no modo código-fonte.
- **Painel de Índices & Contagem de Palavras:** aba `"Índices"` (Outline) na gaveta Android e sidebar Desktop, além de contagem de palavras (CJK-aware, `382` WPM para tempo estimado de leitura).

### Workspace, Busca, Colagem Rica & Exportação
- **Organização:** favoritos (`★`), arquivos recentes, **Nota Diária** e modelos na pasta `Templates/`, final de linha LF/CRLF opcional.
- **Android:** widget de nota na tela inicial (com tarefas clicáveis) e painel lateral fixo em tablet na horizontal.
- **Multi-abas e Autosave:** abas independentes (`EditorState` + histórico undo próprio), título padrão `"Sem Título"`, autosave com debounce de 1 s e flush ao sair.
- **Gerenciamento de pasta (CRUD):**
  - **Android (SAF):** criar nota (`+ Nota`), criar pasta (`+ Pasta`), renomear, excluir e navegar árvore via `DocumentsContract` (sem `MANAGE_EXTERNAL_STORAGE`).
  - **Windows Desktop:** CRUD seguro contra *path traversal*, atualização automática em tempo real via `DirectoryTreeWatcher` (`WatchService`) e **Quick Open (`Ctrl+P`)**.
- **Busca Full-Text e Busca na Nota:**
  - **Na pasta:** SQLite FTS4 incremental com dobra de acentos no Android (`"acao"` encontra `"ação"`), trecho destacado e busca NFD no Desktop.
  - **Na nota (`Ctrl+F`):** diferenciação `Aa` (maiúsculas/minúsculas), palavra inteira `[ab]`, expressão regular `.*`, substituição unitária / global e **destaque visual das ocorrências** no editor (diferenciando ocorrência ativa).
- **Colagem Rica (`Colar+` / `Ctrl+Shift+V`):**
  - Converte `text/html` da área de transferência para Markdown GFM via `HtmlToMarkdown` puro;
  - No **Desktop**, cola imagens do clipboard salvando PNG em `typora-user-images/` e inserindo `![imagem](...)` automático; no **Android**, aceita URIs de imagem e HTML/Markdown.
- **Exportação:**
  - **HTML** autocontido (`exportToHtml`) compatível com classes `.typora-export`, `[TOC]` com âncoras, tema claro/escuro, LaTeX, alertas e notas de rodapé;
  - **PDF 1.4 nativo** em folha A4 (`exportToPdf`) sem dependências externas, com `[TOC]`, paginação automática, alertas coloridos, tabelas, links/notas de rodapé e fallback ASCII para matemática em `WinAnsi`.
  - **Pandoc (Desktop, opcional):** com o [Pandoc](https://pandoc.org/) instalado, exporta Word, EPUB, RTF, LaTeX e OpenDocument.
- **Importação, preferências e abertura externa:**
  - Importação pura em Kotlin de **HTML, DOCX e EPUB** para Markdown (`DocumentImport`) e escrita atômica com recuperação automática de rascunhos (`DraftStore`);
  - Modal de **Preferências** persistidas (5 temas, fonte `12–24 sp`, largura de coluna `600–1200 dp`, autopareamento, indentação, idioma **EN/PT-BR** e restauração de sessão);
  - Abertura direta de `.md`/`.txt` via intents externos (`VIEW`/`EDIT`/`SEND`) no Android e CLI / associação `.md` nos instaladores Windows (`.msi`/`.exe`).

---

## Atalhos de Teclado

Para teclado físico (desktop e Android). Os de formatação e parágrafo agem no bloco focado.

| Atalho | Ação | Onde |
|---|---|---|
| `Ctrl+B` / `Ctrl+I` / `Ctrl+U` / `Ctrl+K` | Negrito / itálico / sublinhado / link | Ambos |
| `Ctrl+Shift+` `` ` `` / `Alt+Shift+5` / `Ctrl+Shift+I` | Código / riscado / imagem | Ambos |
| `Ctrl+0..6` | Parágrafo (`0`) ou título H1–H6 | Ambos |
| `Ctrl+=` / `Ctrl+-` | Subir / descer o nível do título | Ambos |
| `Ctrl+\` | Limpar formatação | Ambos |
| `Ctrl+Shift+Q` / `Ctrl+Shift+[` / `Ctrl+Shift+]` | Citação / lista numerada / lista | Ambos |
| `Ctrl+Shift+K` / `Ctrl+Shift+M` | Bloco de código / fórmula | Ambos |
| `Ctrl+T` | Inserir tabela `3x4` | Ambos |
| `Tab` / `Shift+Tab` (`Ctrl+[` / `Ctrl+]`) | Indentar / desindentar | Ambos |
| `Ctrl+L` / `Ctrl+D` / `Ctrl+E` | Selecionar linha / palavra / escopo de estilo | Ambos |
| `Ctrl+Shift+D` / `Ctrl+Shift+C` | Apagar palavra / copiar como Markdown | Ambos |
| `Ctrl+Z` / `Ctrl+Y` ou `Ctrl+Shift+Z` | Desfazer / refazer | Ambos |
| `Ctrl+Home` / `Ctrl+End` / `Ctrl+J` | Início / fim / ir para a seleção | Ambos |
| `Ctrl+N` / `Ctrl+O` / `Ctrl+S` / `Ctrl+Shift+S` | Nova aba / abrir / salvar / salvar como | Ambos |
| `Ctrl+W` / `Ctrl+Shift+T` | Fechar / reabrir aba | Ambos |
| `Ctrl+Tab` / `Ctrl+Shift+Tab` | Próxima aba / aba anterior | Ambos |
| `Ctrl+F` / `Ctrl+H` | Buscar / substituir na nota | Ambos |
| `Ctrl+/` | Modo código-fonte | Ambos |
| `Ctrl+Shift+E` | Modo leitura | Ambos |
| `F8` / `F9` | Modo foco / máquina de escrever | Ambos |
| `Ctrl+Shift+L` / `Ctrl+Shift+1` / `Ctrl+Shift+3` | Barra lateral / índices / arquivos | Ambos |
| `Ctrl+Shift+=` / `Ctrl+Shift+-` / `Ctrl+Shift+0` | Zoom: mais / menos / padrão | Ambos |
| `Ctrl+,` | Preferências | Ambos |
| `Ctrl+P` | Abrir rápido (pasta e abas) | Desktop |
| `Ctrl+Shift+V` | Colar+ (imagem / HTML → Markdown) | Desktop |
| `Ctrl+Shift+N` / `F11` / `Esc` | Nova janela / tela cheia / fechar barra | Desktop |

---

## Arquitetura e Módulos

```
core-md  ──▶  editor  ──▶  app (Android SAF + FTS4)
    │            │
    └────────────┴──────▶  desktop (Windows Compose Desktop)
```

| Módulo | Tecnologia | Responsabilidades |
|---|---|---|
| [`:core-md`](core-md/) | Kotlin puro (zero Android) | `Block`, `DocState`, `MdParser`, `MdSerializer`, `FrontMatter`, `Wikilinks`, `Tags`, `DocIndex`, `Scan`, `Alerts`, `DocOutline`, `DocStats`, `DocRefs`, `MathRender`, `HtmlToMarkdown`, `DocSearch`, `HtmlExport`, `PdfExport` |
| [`:editor`](editor/) | Compose + JVM comum | `EditorState`, `EditorScreen`, `DocumentView`, `BlockEditor`, `BlockRenderer`, `BlockParts`, `InlineText`, `Toolbar`, `ImagePreview` (`expect`/`actual`), `MdTheme`, `editor/ops/*` (`BlockOps`, `UndoStack`, `TaskOps`, `TableOps`, `SourceGutter`, `SyntaxHighlight`, `SmartEnter`, `SmartBackspace`, `SmartTab`, `SmartPair`, `SmartDelete`) |
| [`:app`](app/) | Android (`compileSdk 35`, `minSdk 26`) | `MainActivity`, `TabManager`, `FileSession`, `FileBrowser` (SAF CRUD + `DocumentsContract`), `SearchIndex` (SQLite FTS4) |
| [`:desktop`](desktop/) | Compose Desktop (JVM 17) | `Main`, `DesktopWorkspace` (`DesktopTabManager`, árvore + CRUD + `DirectoryTreeWatcher`, `filterQuickOpen`, PNG em `typora-user-images/`), `ImagePreview.desktop` |

### Seu arquivo não é reformatado

```kotlin
serialize(parse(texto)) == texto   // byte a byte, para qualquer entrada
```

Abrir e salvar sem editar devolve exatamente os mesmos bytes: o parser só fatia o texto original (`DocState.leading` + `source + trailing` de cada `Block`). Quem garante é o [`RoundtripTest`](core-md/src/test/kotlin/io/github/walterfr/jotmd/core/RoundtripTest.kt).

---

## Build, Testes e Desenvolvimento

Guia de contribuição: [`CONTRIBUTING.md`](CONTRIBUTING.md).

### Pré-requisitos
- **JDK 17**
- **Android SDK** (`compileSdk 35`): defina `ANDROID_HOME` ou crie `local.properties` na raiz com `sdk.dir=/caminho/do/sdk`

### Comandos

```bash
./gradlew test                  # testes JVM de todos os módulos (inclui o desktop)
./gradlew :app:assembleDebug    # gera o APK debug
./gradlew :app:installDebug     # instala no aparelho conectado via adb

# só Android: -PandroidOnly=true deixa o :desktop fora do build
./gradlew test :app:assembleDebug -PandroidOnly=true

# roda o app desktop, opcionalmente abrindo um arquivo
./gradlew :desktop:run --args="arquivo.md"

# instaladores Windows (.msi / .exe / imagem portátil)
./gradlew :desktop:createDistributable :desktop:packageMsi :desktop:packageExe "-PdesktopPackageVersion=0.11.1"
```

No PowerShell, use `.\gradlew.bat` e mantenha parâmetros `-P...=...` entre aspas.

`:desktop:run` usa a mesma pasta de configuração do app instalado (`%APPDATA%\JotMD`: preferências, sessão e rascunhos). Para isolar:

```powershell
$env:APPDATA = "$env:TEMP\jotmd-dev"
.\gradlew.bat --no-daemon :desktop:run --args="arquivo.md"
```

A variável vale até fechar esse terminal. `--no-daemon` evita reaproveitar um processo do Gradle com o ambiente antigo.

### Releases Automatizadas (CI/CD)
Tags `v*` acionam [`.github/workflows/release.yml`](.github/workflows/release.yml):
1. Roda todos os testes e gera o APK Release (`secrets.KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, ou assinatura de fallback `debug` fora de releases assinadas).
2. Empacota instaladores Windows `.msi`, `.exe` e `.zip` portátil em runner `windows-latest`.
3. Gera `SHA256SUMS.txt` e publica a Release no GitHub.
4. Quando construído pelo servidor do F-Droid (sem variáveis de assinatura no ambiente), `app/build.gradle.kts` mantém `dependenciesInfo` desligado e assinatura neutra para builds reprodutíveis.

---

## Versionamento — Pride Versioning 🏳️‍🌈

O JotMD adota o [**Pride Versioning**](https://pridever.org/) (`PROUD.DEFAULT.SHAME`):

- **PROUD (`X`):** incrementado quando sai algo de que realmente temos orgulho.
- **DEFAULT (`Y`):** entregas e marcos normais do projeto (como `0.3.0`, fechando a paridade de recursos com o Typora).
- **SHAME (`Z`):** correções apressadas de bugs embaraçosos que deixamos passar.

---

## Documentação Adicional

- [`CONTRIBUTING.md`](CONTRIBUTING.md) — como compilar, testar e contribuir.
- [`AGENTS.md`](AGENTS.md) — estado atual do projeto, módulos, regras de trabalho e armadilhas já resolvidas.
- [`DESIGN.md`](DESIGN.md) — tokens visuais medidos no Typora, arquitetura de foco, CSS e matriz de paridade.
- [`AI_CONTEXT.md`](AI_CONTEXT.md) — decisões originais de arquitetura e histórico de roadmap.
- [`docs/typora-ref.md`](docs/typora-ref.md) — documento de referência usado nos testes visuais e de roundtrip.

---

## Apoie o projeto

O JotMD é gratuito e de código aberto. Se ele te ajudou, considere apoiar pelo [GitHub Sponsors](https://github.com/sponsors/walterfr), pelo [Ko-fi](https://ko-fi.com/walterfr) ou pelo [Buy Me a Coffee](https://buymeacoffee.com/walterfr).

Pix e transferências em dólar ou euro (Wise): [walterfr.com.br/apoie](https://walterfr.com.br/apoie)

---

## Licença

Distribuído sob a licença **MIT**. Veja [`LICENSE`](LICENSE) para detalhes.
