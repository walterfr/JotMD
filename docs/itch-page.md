# Página do itch.io — https://walterfr.itch.io/jotmd

Configuração (feita na página, não no código):

- **Kind of project:** Downloadable · **Classification:** Tools
- **Pricing:** "No payments" desligado → **"$0 or donate"** (grátis com doação opcional)
- **Uploads:** vêm do CI (`butler push`, job `itch` em `.github/workflows/release.yml`)
  em três canais: `android` (APK), `windows` (zip portátil) e `windows-installer` (MSI).
  Na página, marcar a plataforma de cada canal (Android / Windows).
- **Secret no GitHub:** `BUTLER_API_KEY` (gerada em itch.io → Settings → API keys).
  Sem ele o job só avisa e sai sem falhar.
- **Cover image:** `docs/itch-cover.png` (630x500, ícone + print do editor no tablet).
- **Tags:** markdown, notes, writing, editor, typora, open-source, android, windows

## Descrição (PT-BR)

**JotMD** é um editor de Markdown nativo para Android e Windows, com a experiência
do Typora: você escreve e o texto já aparece formatado, bloco a bloco, sem painel de
pré-visualização.

- Títulos, listas, tarefas, citações, tabelas, código com realce, fórmulas e notas de rodapé
- Atalhos de teclado do Typora (Ctrl+1..6, Ctrl+\, Ctrl+Shift+K…) e modo leitura
- Pasta de notas com busca em texto completo, `[[wikilinks]]` e `#tags`
- 5 temas, escolha de fonte, modo foco e máquina de escrever
- Exporta HTML e PDF; importa HTML, DOCX e EPUB
- Grava o seu arquivo byte a byte: nada é reformatado sem você pedir
- Livre e de código aberto (MIT): https://github.com/walterfr/JotMD · em breve no F-Droid (em revisão)
- Android também pelo Obtainium: https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/walterfr/JotMD

Grátis. Se ele for útil, considere uma doação.

## Description (EN)

**JotMD** is a native Markdown editor for Android and Windows with a Typora-like
experience: what you type is rendered in place, block by block, no preview pane.

- Headings, lists, tasks, quotes, tables, highlighted code, math and footnotes
- Typora keyboard shortcuts (Ctrl+1..6, Ctrl+\, Ctrl+Shift+K…) and a read mode
- Notes folder with full-text search, `[[wikilinks]]` and `#tags`
- 5 themes, font choice, focus and typewriter modes
- Exports HTML and PDF; imports HTML, DOCX and EPUB
- Saves your file byte for byte: nothing is reformatted unless you ask
- Free and open source (MIT): https://github.com/walterfr/JotMD · coming soon to F-Droid (under review)
- Android also via Obtainium: https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/walterfr/JotMD

Free. If it helps you, consider a donation.
