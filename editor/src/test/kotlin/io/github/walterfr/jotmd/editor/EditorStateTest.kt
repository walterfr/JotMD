package io.github.walterfr.jotmd.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import io.github.walterfr.jotmd.core.BlockType
import io.github.walterfr.jotmd.core.findInDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditorStateTest {

    @Test
    fun `focar carrega o source cru, sem marcadores, com cursor no fim`() {
        val s = EditorState("# Título\n\nparágrafo\n")
        s.focus(s.doc.blocks[0])
        assertEquals("# Título", s.editValue.text)
        assertEquals(TextRange(8), s.editValue.selection)
    }

    @Test
    fun `editar propaga pro doc na hora, sem esperar perder o foco`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto novo", TextRange(10)))
        assertEquals("texto novo", s.doc.blocks[0].source)
    }

    @Test
    fun `commit atrasado do IME no campo antigo não sobrescreve o bloco recém-focado`() {
        // Visto no tablet: SwiftKey compondo "Fim", toque na lista, a lista virou "Fim".
        val s = EditorState("- um\n\nFim\n")
        val (lista, fim) = s.doc.blocks
        s.focus(fim)
        s.focus(lista)
        s.edit(TextFieldValue("Fim", TextRange(3)), from = fim.id)
        assertEquals("- um\n\nFim\n", s.text())
    }

    @Test
    fun `trailing do bloco não muda com a edição`() {
        val s = EditorState("um\n\ndois\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("UM", TextRange(2)))
        assertEquals("\n\n", s.doc.blocks[0].trailing)
        assertEquals("dois", s.doc.blocks[1].source)
    }

    @Test
    fun `trocar de bloco preserva a edição do anterior`() {
        val s = EditorState("um\n\ndois\n")
        val (primeiro, segundo) = s.doc.blocks
        s.focus(primeiro)
        s.edit(TextFieldValue("UM", TextRange(2)))
        s.focus(segundo)
        assertEquals("UM", s.doc.blocks[0].source)
        assertEquals("dois", s.editValue.text)
    }

    @Test
    fun `wrapSelection envolve o trecho selecionado e reposiciona a seleção`() {
        val s = EditorState("um dois tres\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um dois tres", TextRange(3, 7))) // "dois"
        s.wrapSelection("**")
        assertEquals("um **dois** tres", s.editValue.text)
        assertEquals(TextRange(5, 9), s.editValue.selection)
        assertEquals("um **dois** tres", s.doc.blocks[0].source)
    }

    @Test
    fun `wrapSelection sem cursor, sem seleção, insere os marcadores colados`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto", TextRange(5)))
        s.wrapSelection("**")
        assertEquals("texto****", s.editValue.text)
        assertEquals(TextRange(7, 7), s.editValue.selection)
    }

    @Test
    fun `wrapSelection sem bloco focado não faz nada`() {
        val s = EditorState("um\n")
        s.wrapSelection("**")
        assertEquals("", s.editValue.text)
    }

    @Test
    fun `release com id diferente do focado não limpa o foco`() {
        val s = EditorState("um\n\ndois\n")
        val (primeiro, segundo) = s.doc.blocks
        s.focus(primeiro)
        s.release(segundo.id)
        assertEquals(primeiro.id, s.focusedId)
    }

    @Test
    fun `release com o id certo limpa o foco`() {
        val s = EditorState("um\n")
        val block = s.doc.blocks[0]
        s.focus(block)
        s.release(block.id)
        assertNull(s.focusedId)
    }

    @Test
    fun `load reseta foco, buffer e histórico de undo`() {
        val s = EditorState("um\n")
        s.focus(s.doc.blocks[0])
        s.load("novo\n")
        assertNull(s.focusedId)
        assertEquals("", s.editValue.text)
        assertEquals("novo", s.doc.blocks[0].source)
    }

    @Test
    fun `text devolve o documento carregado idêntico, sem edição`() {
        val original = "\n# T\n\num **b**\n\n\n- item\r\n"
        assertEquals(original, EditorState(original).text())
    }

    @Test
    fun `text reflete a edição e preserva todo o resto byte a byte`() {
        val s = EditorState("um\n\ndois\n\n\ntres\n")
        s.focus(s.doc.blocks[1])
        s.edit(TextFieldValue("DOIS!", TextRange(5)))
        assertEquals("um\n\nDOIS!\n\n\ntres\n", s.text())
    }

    @Test
    fun `enter em lista continua o item e enter no item vazio sai pra um parágrafo`() {
        val s = EditorState("- um\n\nfim\n")
        s.focus(s.doc.blocks[0])
        assertTrue(s.smartEnterAtCursor())
        assertEquals("- um\n- ", s.doc.blocks[0].source)

        assertTrue(s.smartEnterAtCursor()) // item vazio
        assertEquals(listOf("- um", "", "fim"), s.doc.blocks.map { it.source })
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[1].type)
        assertEquals(s.doc.blocks[1].id, s.focusedId)
        assertEquals("- um\n\n\n\nfim\n", s.text())
    }

    @Test
    fun `enter em parágrafo não é tratado como lista`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        assertEquals(false, s.smartEnterAtCursor())
    }

    @Test
    fun `undo desfaz a saída da lista`() {
        val s = EditorState("- um\n")
        s.focus(s.doc.blocks[0])
        s.smartEnterAtCursor()
        Thread.sleep(600) // passa da janela de coalescência: dois checkpoints
        s.smartEnterAtCursor()
        s.undo()
        assertEquals(listOf("- um\n- "), s.doc.blocks.map { it.source })
    }

    // ---- splitAtCursor / mergeWithPreviousBlock ----

    @Test
    fun `splitAtCursor no meio do texto cria dois blocos e foca o segundo no início`() {
        val s = EditorState("um dois tres\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um dois tres", TextRange(7))) // cursor logo antes de "tres"
        s.splitAtCursor()

        assertEquals(2, s.doc.blocks.size)
        assertEquals("um dois", s.doc.blocks[0].source)
        assertEquals(" tres", s.doc.blocks[1].source)
        assertEquals(s.doc.blocks[1].id, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
    }

    @Test
    fun `splitAtCursor em arquivo CRLF separa com CRLF, sem LF solto`() {
        val s = EditorState("um dois\r\n\r\ntres\r\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um dois", TextRange(2)))
        s.splitAtCursor()
        s.edit(TextFieldValue("X dois", TextRange(1)))
        assertEquals("um\r\n\r\nX dois\r\n\r\ntres\r\n", s.text())
    }

    @Test
    fun `splitAtCursor no fim do texto cria bloco vazio, não pula pro próximo bloco existente`() {
        // Enter no fim de "um" — bug real pego no tablet: reparse descarta o
        // bloco "after" vazio (parse() nunca cria bloco de texto vazio), e sem
        // este caso especial o foco pulava direto pro "dois", abaixo.
        val s = EditorState("um\n\ndois\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um", TextRange(2)))
        s.splitAtCursor()

        assertEquals(3, s.doc.blocks.size)
        assertEquals("um", s.doc.blocks[0].source)
        assertEquals("", s.doc.blocks[1].source)
        assertEquals("dois", s.doc.blocks[2].source)
        assertEquals(s.doc.blocks[1].id, s.focusedId)
        assertEquals("", s.editValue.text)
    }

    @Test
    fun `splitAtCursor sem bloco focado não faz nada`() {
        val s = EditorState("um\n")
        s.splitAtCursor()
        assertEquals(1, s.doc.blocks.size)
    }

    @Test
    fun `mergeWithPreviousBlock com blocos separados por linha em branco reposiciona o cursor, não junta texto`() {
        // dois blocos de topo vindos de parse() nunca colam em um parágrafo só:
        // CommonMark exige linha em branco pra separá-los, e essa linha em
        // branco sobrevive à fusão. O que muda de fato é o foco, que volta pro
        // fim do bloco anterior — é o "backspace só engole a linha em branco"
        // que edição de texto real também faz.
        val s = EditorState("primeiro\n\nsegundo\n")
        val segundo = s.doc.blocks[1]
        s.mergeWithPreviousBlock(segundo.id)

        assertEquals(2, s.doc.blocks.size)
        assertEquals("primeiro", s.doc.blocks[0].source)
        assertEquals("segundo", s.doc.blocks[1].source)
        assertEquals(s.doc.blocks[0].id, s.focusedId)
        assertEquals(TextRange(8), s.editValue.selection) // fim de "primeiro"
    }

    @Test
    fun `mergeWithPreviousBlock no primeiro bloco não faz nada`() {
        val s = EditorState("um\n\ndois\n")
        val primeiro = s.doc.blocks[0]
        s.mergeWithPreviousBlock(primeiro.id)
        assertEquals(2, s.doc.blocks.size)
    }

    @Test
    fun `splitAt seguido de reparse detecta cerca aberta e absorve o resto`() {
        val s = EditorState("texto\n\noutro\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("```kotlin", TextRange(9)))
        s.splitAtCursor()

        // "```kotlin" vira uma cerca não fechada — o reparse dentro de
        // splitAtCursor deve engolir o bloco seguinte ("outro") junto
        assertTrue(s.doc.blocks.any { it.source.contains("outro") && it.type == BlockType.CODE_FENCE })
    }

    // ---- navegação ----

    @Test
    fun `focusPrevious pula pro bloco anterior com cursor no fim`() {
        val s = EditorState("um\n\ndois\n")
        val (primeiro, segundo) = s.doc.blocks
        s.focusPrevious(segundo.id)
        assertEquals(primeiro.id, s.focusedId)
        assertEquals(TextRange(primeiro.source.length), s.editValue.selection)
    }

    @Test
    fun `focusPrevious no primeiro bloco não faz nada`() {
        val s = EditorState("um\n\ndois\n")
        s.focusPrevious(s.doc.blocks[0].id)
        assertNull(s.focusedId)
    }

    @Test
    fun `focusNext pula pro bloco seguinte com cursor no início`() {
        val s = EditorState("um\n\ndois\n")
        val (primeiro, segundo) = s.doc.blocks
        s.focusNext(primeiro.id)
        assertEquals(segundo.id, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
    }

    @Test
    fun `focusNext no último bloco não faz nada`() {
        val s = EditorState("um\n\ndois\n")
        s.focusNext(s.doc.blocks[1].id)
        assertNull(s.focusedId)
    }

    // ---- undo/redo ----

    @Test
    fun `undo desfaz uma edição`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto novo", TextRange(10)))
        s.undo()
        assertEquals("texto", s.doc.blocks[0].source)
    }

    @Test
    fun `redo refaz o que o undo desfez`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto novo", TextRange(10)))
        s.undo()
        s.redo()
        assertEquals("texto novo", s.doc.blocks[0].source)
    }

    @Test
    fun `undo sem histórico não quebra`() {
        val s = EditorState("texto\n")
        s.undo()
        assertEquals("texto", s.doc.blocks[0].source)
    }

    @Test
    fun `undo desfaz um split inteiro, não caractere por caractere`() {
        val s = EditorState("um dois tres\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um dois tres", TextRange(7)))
        s.splitAtCursor()
        assertEquals(2, s.doc.blocks.size)

        s.undo()
        assertEquals(1, s.doc.blocks.size)
        assertEquals("um dois tres", s.doc.blocks[0].source)
    }

    @Test
    fun `toggleTask muda só o source do bloco, mantém trailing e vira um undo`() {
        val s = EditorState("- [ ] a\n- [x] b\n\nfim\n")
        s.toggleTask(s.doc.blocks[0].id, 0)
        assertEquals("- [x] a\n- [x] b", s.doc.blocks[0].source)
        assertEquals("\n\n", s.doc.blocks[0].trailing)
        assertEquals("- [x] a\n- [x] b\n\nfim\n", s.text())
        s.undo()
        assertEquals("- [ ] a\n- [x] b\n\nfim\n", s.text())
    }

    @Test
    fun `toggleTask em item sem checkbox não muda nada nem grava undo`() {
        val s = EditorState("- a\n- [ ] b\n")
        s.toggleTask(s.doc.blocks[0].id, 0)
        assertEquals("- a\n- [ ] b\n", s.text())
    }

    // ---- backspaceAtCursor ----

    @Test
    fun `backspaceAtCursor em cascata transforma tarefa em lista, depois em parágrafo e depois funde`() {
        val s = EditorState("antes\n\n- [x] a\n")
        s.focus(s.doc.blocks[1])
        s.edit(TextFieldValue("- [x] a", TextRange(6)))

        assertTrue(s.backspaceAtCursor())
        assertEquals("- a", s.editValue.text)
        assertEquals(TextRange(2), s.editValue.selection)
        assertEquals(BlockType.UNORDERED_LIST, s.doc.blocks[1].type)

        assertTrue(s.backspaceAtCursor())
        assertEquals("a", s.editValue.text)
        assertEquals(TextRange(0), s.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[1].type)

        assertTrue(s.backspaceAtCursor())
        assertEquals("antes", s.doc.blocks[0].source)
        assertEquals(s.doc.blocks[0].id, s.focusedId)
        assertEquals(TextRange(5), s.editValue.selection)
    }

    @Test
    fun `backspaceAtCursor em heading vira parágrafo e heading vazio vira parágrafo vazio`() {
        val s = EditorState("### Título\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("### Título", TextRange(4)))
        assertTrue(s.backspaceAtCursor())
        assertEquals("Título", s.editValue.text)
        assertEquals(TextRange(0), s.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)
        assertEquals("Título", s.doc.blocks[0].source)

        val s2 = EditorState("## Título\n")
        s2.focus(s2.doc.blocks[0])
        s2.edit(TextFieldValue("## ", TextRange(3)))
        assertTrue(s2.backspaceAtCursor())
        assertEquals("", s2.editValue.text)
        assertEquals(TextRange(0), s2.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, s2.doc.blocks[0].type)
        assertEquals(1, s2.doc.blocks.size)
    }

    @Test
    fun `backspaceAtCursor remove par auto-fechado vazio`() {
        val s = EditorState("texto () fim\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto () fim", TextRange(7)))
        assertTrue(s.backspaceAtCursor())
        assertEquals("texto  fim", s.editValue.text)
        assertEquals(TextRange(6), s.editValue.selection)
        assertEquals("texto  fim", s.doc.blocks[0].source)
    }

    @Test
    fun `backspaceAtCursor no offset 0 remove linha horizontal anterior preservando foco e cursor`() {
        val s = EditorState("antes\n\n---\n\ndepois\n")
        assertEquals(BlockType.HORIZONTAL_RULE, s.doc.blocks[1].type)
        val depoisId = s.doc.blocks[2].id
        s.focus(s.doc.blocks[2])
        s.edit(TextFieldValue("depois", TextRange(0)))

        assertTrue(s.backspaceAtCursor())
        assertEquals(listOf("antes", "depois"), s.doc.blocks.map { it.source })
        assertEquals(depoisId, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
        assertEquals("antes\n\ndepois\n", s.text())
    }

    @Test
    fun `backspaceAtCursor no offset 0 após linha horizontal mantém parágrafo vazio focado`() {
        val s = EditorState("---\n\nx\n")
        val alvoId = s.doc.blocks[1].id
        s.focus(s.doc.blocks[1])
        s.edit(TextFieldValue("", TextRange(0)))

        assertTrue(s.backspaceAtCursor())
        assertEquals(1, s.doc.blocks.size)
        assertEquals("", s.doc.blocks[0].source)
        assertEquals(alvoId, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
    }

    @Test
    fun `backspaceAtCursor no offset 0 remove bloco em branco anterior quando o atual não é vazio`() {
        val s = EditorState("um\n\nfim\n")
        s.focus(s.doc.blocks[0])
        s.splitAtCursor() // ["um", "", "fim"]
        val fim = s.doc.blocks[2]
        s.focus(fim)
        s.edit(TextFieldValue("fim", TextRange(0)))

        assertTrue(s.backspaceAtCursor())
        assertEquals(listOf("um", "fim"), s.doc.blocks.map { it.source })
        assertEquals(fim.id, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
        assertEquals("um\n\nfim\n", s.text())
    }

    @Test
    fun `undo desfaz etapas de backspaceAtCursor e remoção de bloco anterior`() {
        val s = EditorState("- [x] a\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("- [x] a", TextRange(6)))
        Thread.sleep(600)
        assertTrue(s.backspaceAtCursor())
        assertEquals("- a", s.doc.blocks[0].source)
        Thread.sleep(600)
        assertTrue(s.backspaceAtCursor())
        assertEquals("a", s.doc.blocks[0].source)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)

        s.undo()
        assertEquals("- a", s.doc.blocks[0].source)
        assertEquals(BlockType.UNORDERED_LIST, s.doc.blocks[0].type)

        s.undo()
        assertEquals("- [x] a", s.doc.blocks[0].source)

        val hr = EditorState("antes\n\n---\n\ndepois\n")
        hr.focus(hr.doc.blocks[2])
        hr.edit(TextFieldValue("depois", TextRange(0)))
        Thread.sleep(600)
        assertTrue(hr.backspaceAtCursor())
        assertEquals("antes\n\ndepois\n", hr.text())
        hr.undo()
        assertEquals("antes\n\n---\n\ndepois\n", hr.text())
    }

    @Test
    fun `backspaceAtCursor preserva front matter e devolve false quando não há ação especial`() {
        assertFalse(EditorState("texto\n").backspaceAtCursor())

        val s = EditorState("- a\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("- a", TextRange(0, 2)))
        assertFalse(s.backspaceAtCursor())

        s.edit(TextFieldValue("texto", TextRange(3)))
        assertFalse(s.backspaceAtCursor())

        val fm = EditorState("---\n# nota\n---\n")
        fm.focus(fm.doc.blocks[0])
        fm.edit(TextFieldValue("---\n# nota\n---", TextRange(6)))
        assertTrue(fm.backspaceAtCursor())
        assertEquals(BlockType.FRONT_MATTER, fm.doc.blocks[0].type)
        assertEquals("---\nnota\n---", fm.doc.blocks[0].source)
    }

    // ---- tabAtCursor / SmartPair / deleteAtCursor / frontMatter / replaceAll / 5k ----

    @Test
    fun `tabAtCursor indenta e shift-tab desindenta ou remove marcador`() {
        val s = EditorState("- item\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("- item", TextRange(6)))

        assertTrue(s.tabAtCursor(shift = false))
        assertEquals("  - item", s.doc.blocks[0].source)
        assertEquals(TextRange(8), s.editValue.selection)

        assertTrue(s.tabAtCursor(shift = true))
        assertEquals("- item", s.doc.blocks[0].source)
        assertEquals(TextRange(6), s.editValue.selection)

        assertTrue(s.tabAtCursor(shift = true))
        assertEquals("item", s.doc.blocks[0].source)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)
    }

    @Test
    fun `edit aplica auto-pair e surroundPair quando autoPairEnabled ativo`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("texto ", TextRange(6)))
        s.edit(TextFieldValue("texto (", TextRange(7)))
        assertEquals("texto ()", s.editValue.text)
        assertEquals(TextRange(7), s.editValue.selection)

        // surroundPair com seleção ativa
        s.edit(TextFieldValue("um dois tres", TextRange(3, 7)))
        s.edit(TextFieldValue("um * tres", TextRange(4)))
        assertEquals("um *dois* tres", s.editValue.text)
        assertEquals(TextRange(4, 8), s.editValue.selection)
    }

    @Test
    fun `deleteAtCursor remove bloco vazio, HR ou funde com próximo bloco`() {
        val hr = EditorState("antes\n\n---\n\ndepois\n")
        hr.focus(hr.doc.blocks[0])
        hr.edit(TextFieldValue("antes", TextRange(5)))
        assertTrue(hr.deleteAtCursor())
        assertEquals(listOf("antes", "depois"), hr.doc.blocks.map { it.source })
        assertEquals("antes\n\ndepois\n", hr.text())

        val empty = EditorState("um\n\n\nfim\n")
        empty.focus(empty.doc.blocks[0])
        empty.splitAtCursor() // ["um", "", "fim"]
        assertEquals(3, empty.doc.blocks.size)
        assertTrue(empty.deleteAtCursor())
        assertEquals(listOf("um", "fim"), empty.doc.blocks.map { it.source })
    }

    @Test
    fun `splitAtCursor com traços na linha 1 cria front matter e Enter após linha vazia sai`() {
        val s = EditorState("---\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("---", TextRange(3)))
        s.splitAtCursor()

        assertEquals(BlockType.FRONT_MATTER, s.doc.blocks[0].type)
        assertEquals("---\n\n---", s.doc.blocks[0].source)
        assertEquals(s.doc.blocks[0].id, s.focusedId)
        assertEquals(TextRange(4), s.editValue.selection)

        // Digita campo e cria linha vazia antes do fechamento, então Enter sai para parágrafo.
        s.edit(TextFieldValue("---\ntitle: ok\n\n---", TextRange(14)))
        assertTrue(s.exitFrontMatterOnEnter())
        assertEquals(BlockType.FRONT_MATTER, s.doc.blocks[0].type)
        assertEquals("---\ntitle: ok\n---", s.doc.blocks[0].source)
        assertEquals(s.doc.blocks[1].id, s.focusedId)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[1].type)
    }

    @Test
    fun `splitAtCursor fecha e reabre span inline entre parágrafos`() {
        val s = EditorState("olá **mundo bonito** fim\n")
        s.focus(s.doc.blocks[0])
        // Cursor entre "mundo" e " bonito" -> índice 11 ("olá **mundo")
        s.edit(TextFieldValue("olá **mundo bonito** fim", TextRange(11)))
        s.splitAtCursor()

        assertEquals(2, s.doc.blocks.size)
        assertEquals("olá **mundo**", s.doc.blocks[0].source)
        assertEquals("** bonito** fim", s.doc.blocks[1].source)
        assertEquals(TextRange(2), s.editValue.selection)
    }

    @Test
    fun `replaceAll substitui na nota inteira com undo único e modo código-fonte alterna`() {
        val s = EditorState("um alfa\n\ndois ALFA\n")
        s.toggleSourceMode()
        assertTrue(s.isSourceMode)

        assertEquals(2, s.replaceAll("alfa", "beta"))
        assertEquals("um beta\n\ndois beta\n", s.text())

        s.undo()
        assertEquals("um alfa\n\ndois ALFA\n", s.text())
    }

    @Test
    fun `documento com 5000 linhas mantém parse, split rápido e roundtrip íntegro`() {
        val bigText = buildString {
            for (i in 1..2500) {
                append("Parágrafo número $i com texto comum.\n\n")
            }
        }
        val s = EditorState(bigText)
        assertEquals(2500, s.doc.blocks.size)
        assertEquals(bigText, s.text())

        val first = s.doc.blocks[0]
        s.focus(first)
        s.edit(TextFieldValue(first.source, TextRange(9)))
        s.splitAtCursor()
        assertEquals(2501, s.doc.blocks.size)
        assertEquals(bigText.length + 2, s.text().length)
    }

    @Test
    fun `edit via IME virtual aplica smartBackspace e smartEnter ao apagar ou inserir quebra`() {
        val s = EditorState("- [x] um\n")
        s.focus(s.doc.blocks[0])
        // IME insere "\n" via InputConnection.commitText em vez de KeyEvent.Enter
        s.edit(TextFieldValue("- [x] um\n", TextRange(9)))
        assertEquals("- [x] um\n- [ ] ", s.editValue.text)

        // IME envia deleteSurroundingText(1, 0) removendo espaço após "- [ ] " -> cascata
        val cur = s.editValue.text
        val rawBs1 = cur.dropLast(1)
        s.edit(TextFieldValue(rawBs1, TextRange(cur.length - 1)))
        assertEquals("- [x] um\n- ", s.editValue.text)

        // Eco imediato do mesmo batchEdit do IME (como SwiftKey após rewrite) é descartado
        s.edit(TextFieldValue(rawBs1, TextRange(cur.length - 1)))
        assertEquals("- [x] um\n- ", s.editValue.text)

        // Segundo deleteSurroundingText(1, 0) remove marcador "- " -> linha vazia
        val cur2 = s.editValue.text
        s.edit(TextFieldValue(cur2.dropLast(1), TextRange(cur2.length - 1)))
        assertEquals("- [x] um\n", s.editValue.text)
    }

    @Test
    fun `modos foco e typewriter alternam e focusBlockIndex dispara rolagem`() {
        val s = EditorState("# Um\n\nParágrafo\n\n## Dois\n")
        assertFalse(s.isFocusMode)
        assertFalse(s.isTypewriterMode)

        s.toggleFocusMode()
        s.toggleTypewriterMode()
        assertTrue(s.isFocusMode)
        assertTrue(s.isTypewriterMode)

        s.focusBlockIndex(2)
        assertEquals(s.doc.blocks[2].id, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
        assertEquals(2, s.scrollRequestBlockIndex)
        assertEquals(1, s.scrollRequestNonce)

        s.focusBlockIndex(99)
        assertEquals(1, s.scrollRequestNonce)
    }

    @Test
    fun `replaceMatch substitui ocorrência unitária, preserva front matter e registra undo`() {
        val s = EditorState("---\ntitle: alfa\n---\n\num alfa dois\n")
        val matches = findInDocument(s.doc, "alfa")
        assertEquals(2, matches.size)

        assertTrue(s.replaceMatch(matches[0], "beta"))
        assertEquals(BlockType.FRONT_MATTER, s.doc.blocks[0].type)
        assertEquals("---\ntitle: beta\n---\n\num alfa dois\n", s.text())
        assertEquals(s.doc.blocks[0].id, s.focusedId)
        assertEquals(TextRange(15), s.editValue.selection)

        s.undo()
        assertEquals("---\ntitle: alfa\n---\n\num alfa dois\n", s.text())

        // Match com id desatualizado ou faixa inválida retorna false sem alterar o doc.
        assertFalse(s.replaceMatch(matches[0].copy(blockId = s.doc.blocks[1].id), "x"))
        assertFalse(s.replaceMatch(matches[1].copy(rangeInBlock = 0..999), "x"))
    }

    @Test
    fun `operações de tabela no EditorState atualizam bloco, editValue e undo`() {
        val table = "| Nome | Val |\n| ---- | --- |\n| A    | 1   |\n| B    | 2   |\n"
        val s = EditorState("texto\n\n$table")
        val textId = s.doc.blocks[0].id
        val tableBlock = s.doc.blocks[1]

        assertFalse(s.tableAddRow(textId))

        s.focus(tableBlock)
        assertTrue(s.tableAddRow(tableBlock.id))
        assertEquals(3, tableOf(s.doc.blocks[1].source)?.rows?.size)
        assertEquals(s.doc.blocks[1].source, s.editValue.text)

        Thread.sleep(600)
        assertTrue(s.tableAddColumn(tableBlock.id))
        assertEquals(3, tableOf(s.doc.blocks[1].source)?.headers?.size)

        Thread.sleep(600)
        assertTrue(s.tableCycleAlignment(tableBlock.id, 0))
        assertEquals(TableAlignment.LEFT, tableOf(s.doc.blocks[1].source)?.alignments?.get(0))

        // Cursor na linha de dados 1 (linha física 3 -> 0-based 3 - 2 = 1) move para cima
        val line3Offset = s.editValue.text.lines().take(3).sumOf { it.length + 1 }
        s.edit(TextFieldValue(s.editValue.text, TextRange(line3Offset)))
        Thread.sleep(600)
        assertTrue(s.tableMoveRow(tableBlock.id, -1))
        assertEquals("B", tableOf(s.doc.blocks[1].source)?.rows?.get(0)?.get(0))

        Thread.sleep(600)
        assertTrue(s.tableRemoveRow(tableBlock.id))
        assertEquals(2, tableOf(s.doc.blocks[1].source)?.rows?.size)

        Thread.sleep(600)
        assertTrue(s.tableRemoveColumn(tableBlock.id))
        assertEquals(2, tableOf(s.doc.blocks[1].source)?.headers?.size)

        s.undo()
        assertEquals(3, tableOf(s.doc.blocks[1].source)?.headers?.size)
    }

    @Test
    fun `setSearchHighlight e clearSearchHighlight atualizam estado e load limpa destaque`() {
        val s = EditorState("um alfa\n\ndois alfa\n")
        val matches = findInDocument(s.doc, "alfa")
        assertEquals(2, matches.size)

        s.setSearchHighlight(
            query = "a.*a",
            caseSensitive = true,
            wholeWord = false,
            regex = true,
            activeMatch = matches[1],
        )
        assertEquals("a.*a", s.searchHighlightQuery)
        assertTrue(s.searchHighlightCaseSensitive)
        assertFalse(s.searchHighlightWholeWord)
        assertTrue(s.searchHighlightRegex)
        assertEquals(matches[1], s.activeSearchMatch)

        s.clearSearchHighlight()
        assertEquals("", s.searchHighlightQuery)
        assertFalse(s.searchHighlightCaseSensitive)
        assertFalse(s.searchHighlightRegex)
        assertNull(s.activeSearchMatch)

        s.setSearchHighlight("alfa", activeMatch = matches[0])
        s.load("outro\n")
        assertEquals("", s.searchHighlightQuery)
        assertNull(s.activeSearchMatch)
    }

    @Test
    fun `replaceAll com regex substitui padrões e desfaz em um passo`() {
        val s = EditorState("item-12 e item-34\n")
        assertEquals(2, s.replaceAll("""item-\d+""", "X", regex = true))
        assertEquals("X e X\n", s.text())
        s.undo()
        assertEquals("item-12 e item-34\n", s.text())
    }

    @Test
    fun `insertTable converte bloco vazio, divide bloco com texto ou anexa sem foco`() {
        // 1. Documento vazio (sem foco) e bloco focado vazio viram tabela mantendo foco
        val empty = EditorState("")
        assertTrue(empty.insertTable(cols = 2, dataRows = 2))
        assertEquals(1, empty.doc.blocks.size)
        assertEquals(BlockType.TABLE, empty.doc.blocks[0].type)
        assertEquals(empty.doc.blocks[0].id, empty.focusedId)
        assertEquals(2, tableOf(empty.doc.blocks[0].source)?.headers?.size)
        assertEquals(2, tableOf(empty.doc.blocks[0].source)?.rows?.size)

        val emptyFocused = EditorState("a\n")
        val emptyBlockId = emptyFocused.doc.blocks[0].id
        emptyFocused.focus(emptyFocused.doc.blocks[0])
        emptyFocused.edit(TextFieldValue("", TextRange(0)))
        assertTrue(emptyFocused.insertTable(cols = 2, dataRows = 1))
        assertEquals(1, emptyFocused.doc.blocks.size)
        assertEquals(BlockType.TABLE, emptyFocused.doc.blocks[0].type)
        assertEquals(emptyBlockId, emptyFocused.focusedId)

        // 2. Bloco com seleção substitui a seleção e divide o bloco ao redor da tabela
        val split = EditorState("antes meio depois\n")
        split.focus(split.doc.blocks[0])
        split.edit(TextFieldValue("antes meio depois", TextRange(6, 10))) // "meio"
        assertTrue(split.insertTable(cols = 3, dataRows = 1))
        assertEquals(3, split.doc.blocks.size)
        assertEquals("antes ", split.doc.blocks[0].source)
        assertEquals(BlockType.TABLE, split.doc.blocks[1].type)
        assertEquals(" depois", split.doc.blocks[2].source)
        assertEquals(split.doc.blocks[1].id, split.focusedId)

        split.undo()
        assertEquals(1, split.doc.blocks.size)
        assertEquals("antes meio depois", split.doc.blocks[0].source)

        // 3. Sem foco, anexa nova tabela ao fim do documento
        val tail = EditorState("parágrafo\n")
        assertTrue(tail.insertTable(cols = 2, dataRows = 1))
        assertEquals(2, tail.doc.blocks.size)
        assertEquals(BlockType.TABLE, tail.doc.blocks[1].type)
        assertEquals(tail.doc.blocks[1].id, tail.focusedId)
    }

    @Test
    fun `tableMoveColumn move coluna no EditorState e registra undo`() {
        val table = "| A | B | C |\n| --- | --- | --- |\n| 1 | 2 | 3 |\n"
        val s = EditorState("intro\n\n$table")
        val tableBlock = s.doc.blocks[1]
        s.focus(tableBlock)

        assertFalse(s.tableMoveColumn(s.doc.blocks[0].id, 0, 1))
        assertFalse(s.tableMoveColumn(tableBlock.id, 0, -1))
        assertTrue(s.tableMoveColumn(tableBlock.id, 0, 1))
        assertEquals(listOf("B", "A", "C"), tableOf(s.doc.blocks[1].source)?.headers)
        assertEquals(s.doc.blocks[1].source, s.editValue.text)

        s.undo()
        assertEquals(listOf("A", "B", "C"), tableOf(s.doc.blocks[1].source)?.headers)
    }

    @Test
    fun `pasteMarkdownAtCursor substitui seleção, faz reparse em blocos compostos e anexa sem foco`() {
        val s = EditorState("topo\n\num X tres\n")
        val topoId = s.doc.blocks[0].id
        s.focus(s.doc.blocks[1])
        s.edit(TextFieldValue("um X tres", TextRange(3, 4))) // "X"
        assertFalse(s.pasteMarkdownAtCursor(""))

        // Cola inline com CRLF normalizado
        assertTrue(s.pasteMarkdownAtCursor("**dois**"))
        assertEquals("um **dois** tres", s.doc.blocks[1].source)
        assertEquals(TextRange(11), s.editValue.selection)

        // Cola composta com \n\n preserva IDs anteriores e foca após o trecho colado
        Thread.sleep(600)
        s.edit(TextFieldValue("um **dois** tres", TextRange(16)))
        assertTrue(s.pasteMarkdownAtCursor("\r\n\r\n## Sub\r\n\r\nfim"))
        assertEquals(topoId, s.doc.blocks[0].id)
        assertTrue(s.doc.blocks.any { it.type == BlockType.HEADING && it.source == "## Sub" })
        assertEquals("fim", s.doc.blocks.last().source)
        assertEquals(s.doc.blocks.last().id, s.focusedId)
        assertEquals(TextRange(3), s.editValue.selection)

        s.undo()
        assertEquals("um **dois** tres", s.doc.blocks[1].source)

        // Sem foco: anexa ao documento
        val un = EditorState("primeiro\n")
        assertTrue(un.pasteMarkdownAtCursor("segundo\n\n- item"))
        assertEquals(3, un.doc.blocks.size)
        assertEquals(BlockType.UNORDERED_LIST, un.doc.blocks.last().type)
        assertEquals(un.doc.blocks.last().id, un.focusedId)
    }

    @Test
    fun `pasteHtmlAtCursor e insertImageMarkdown delegam corretamente`() {
        val s = EditorState("olá \n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("olá ", TextRange(4)))

        assertTrue(s.pasteHtmlAtCursor("<strong>mundo</strong>"))
        assertEquals("olá **mundo**", s.doc.blocks[0].source)

        assertFalse(s.insertImageMarkdown("alt", "   "))
        assertTrue(s.insertImageMarkdown("logo", "assets/logo.png"))
        assertEquals("olá **mundo**![logo](assets/logo.png)", s.doc.blocks[0].source)
    }

    @Test
    fun `focusOrCreateBlock cria paragrafo em documento vazio sem quebrar texto vazio e aceita edicao`() {
        val s = EditorState("")
        assertTrue(s.doc.blocks.isEmpty())
        assertEquals(0, s.focusRequestNonce)

        s.focusOrCreateBlock()
        assertEquals(1, s.doc.blocks.size)
        val created = s.doc.blocks[0]
        assertEquals(BlockType.PARAGRAPH, created.type)
        assertEquals(created.id, s.focusedId)
        assertEquals("", s.text())
        assertEquals(1, s.focusRequestNonce)

        // Segunda chamada sem perder foco não duplica blocos, apenas renova o nonce de foco.
        s.focusOrCreateBlock()
        assertEquals(1, s.doc.blocks.size)
        assertEquals(created.id, s.focusedId)
        assertEquals(2, s.focusRequestNonce)

        s.edit(TextFieldValue("# Ola", TextRange(5)), created.id)
        assertEquals("# Ola", s.text())
    }

    @Test
    fun `focusOrCreateBlock em documento sem foco seleciona o ultimo bloco e renova nonce`() {
        val s = EditorState("primeiro\n\nsegundo")
        assertEquals(null, s.focusedId)

        s.focusOrCreateBlock()
        val last = s.doc.blocks.last()
        assertEquals(last.id, s.focusedId)
        assertEquals(TextRange("segundo".length), s.editValue.selection)
        assertEquals(1, s.focusRequestNonce)
    }

    @Test
    fun `selectedText devolve trecho selecionado seguro ou vazio sem foco ou seleção`() {
        val s = EditorState("alfa beta gama\n")
        assertEquals("", s.selectedText())

        s.focus(s.doc.blocks[0])
        assertEquals("", s.selectedText()) // cursor colapsado no fim

        s.edit(TextFieldValue("alfa beta gama", TextRange(5, 9)))
        assertEquals("beta", s.selectedText())

        // Seleção invertida
        s.edit(TextFieldValue("alfa beta gama", TextRange(9, 5)))
        assertEquals("beta", s.selectedText())
    }

    @Test
    fun `cycleHeadingLevel alterna níveis H1-H3, limpa H4+, mantém foco e suporta undo`() {
        val noFocus = EditorState("texto\n")
        assertFalse(noFocus.cycleHeadingLevel())

        val fence = EditorState("```kt\nval x = 1\n```\n")
        fence.focus(fence.doc.blocks[0])
        assertFalse(fence.cycleHeadingLevel())

        val fm = EditorState("---\ntitle: a\n---\n")
        fm.focus(fm.doc.blocks[0])
        assertFalse(fm.cycleHeadingLevel())

        val s = EditorState("Título\n")
        val blockId = s.doc.blocks[0].id
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("Título", TextRange(3))) // "Tít|ulo"

        assertTrue(s.cycleHeadingLevel())
        assertEquals("# Título", s.editValue.text)
        assertEquals(TextRange(5), s.editValue.selection)
        assertEquals(BlockType.HEADING, s.doc.blocks[0].type)
        assertEquals(blockId, s.focusedId)

        Thread.sleep(600)
        assertTrue(s.cycleHeadingLevel())
        assertEquals("## Título", s.editValue.text)
        assertEquals(TextRange(6), s.editValue.selection)

        Thread.sleep(600)
        assertTrue(s.cycleHeadingLevel())
        assertEquals("### Título", s.editValue.text)
        assertEquals(TextRange(7), s.editValue.selection)

        Thread.sleep(600)
        assertTrue(s.cycleHeadingLevel())
        assertEquals("Título", s.editValue.text)
        assertEquals(TextRange(3), s.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)

        s.undo()
        assertEquals("### Título", s.doc.blocks[0].source)
        assertEquals(BlockType.HEADING, s.doc.blocks[0].type)

        // H4+ existente volta para parágrafo sem prefixo
        val h5 = EditorState("##### Seção\n")
        h5.focus(h5.doc.blocks[0])
        h5.edit(TextFieldValue("##### Seção", TextRange(6)))
        assertTrue(h5.cycleHeadingLevel())
        assertEquals("Seção", h5.editValue.text)
        assertEquals(TextRange(0), h5.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, h5.doc.blocks[0].type)
    }

    @Test
    fun `toggleLinePrefix alterna lista, tarefa e citação preservando indentação e undo`() {
        val noFocus = EditorState("item\n")
        assertFalse(noFocus.toggleLinePrefix("- "))

        val fence = EditorState("```\nitem\n```\n")
        fence.focus(fence.doc.blocks[0])
        assertFalse(fence.toggleLinePrefix("- "))

        val fm = EditorState("---\ntitle: a\n---\n")
        fm.focus(fm.doc.blocks[0])
        assertFalse(fm.toggleLinePrefix("> "))

        // Parágrafo com indentação vira lista e volta a parágrafo
        val s = EditorState("  item\n")
        val id = s.doc.blocks[0].id
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("  item", TextRange(4))) // "  it|em"

        assertTrue(s.toggleLinePrefix("- "))
        assertEquals("  - item", s.editValue.text)
        assertEquals(TextRange(6), s.editValue.selection)
        assertEquals(BlockType.UNORDERED_LIST, s.doc.blocks[0].type)
        assertEquals(id, s.focusedId)

        // Troca marcador conflitante "- " -> "- [ ] "
        Thread.sleep(600)
        assertTrue(s.toggleLinePrefix("- [ ] "))
        assertEquals("  - [ ] item", s.editValue.text)
        assertEquals(TextRange(10), s.editValue.selection)

        // Desliga tarefa marcada "- [x] "
        s.edit(TextFieldValue("  - [x] item", TextRange(8)))
        Thread.sleep(600)
        assertTrue(s.toggleLinePrefix("- [ ] "))
        assertEquals("  item", s.editValue.text)
        assertEquals(TextRange(2), s.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)

        // Substitui lista numerada por citação e depois desliga citação
        val ord = EditorState("1. item\n")
        ord.focus(ord.doc.blocks[0])
        ord.edit(TextFieldValue("1. item", TextRange(5))) // "1. it|em"
        assertTrue(ord.toggleLinePrefix("> "))
        assertEquals("> item", ord.editValue.text)
        assertEquals(TextRange(4), ord.editValue.selection)
        assertEquals(BlockType.BLOCKQUOTE, ord.doc.blocks[0].type)

        Thread.sleep(600)
        assertTrue(ord.toggleLinePrefix("> "))
        assertEquals("item", ord.editValue.text)
        assertEquals(TextRange(2), ord.editValue.selection)
        assertEquals(BlockType.PARAGRAPH, ord.doc.blocks[0].type)

        ord.undo()
        assertEquals("> item", ord.doc.blocks[0].source)
        assertEquals(BlockType.BLOCKQUOTE, ord.doc.blocks[0].type)
    }

    @Test
    fun `insertLink envolve seleção ou insere colchetes vazios com cursor no lugar certo e undo`() {
        val noFocus = EditorState("texto\n")
        assertFalse(noFocus.insertLink())

        val s = EditorState("ver docs aqui\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("ver docs aqui", TextRange(4, 8))) // "docs"
        assertTrue(s.insertLink())
        assertEquals("ver [docs]() aqui", s.editValue.text)
        assertEquals(TextRange(11), s.editValue.selection) // dentro de () -> 4 + 4 + 3
        assertEquals("ver [docs]() aqui", s.doc.blocks[0].source)

        s.undo()
        assertEquals("ver docs aqui", s.doc.blocks[0].source)

        // Seleção vazia insere []() com cursor entre []
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("ver docs aqui", TextRange(4)))
        assertTrue(s.insertLink())
        assertEquals("ver []()docs aqui", s.editValue.text)
        assertEquals(TextRange(5), s.editValue.selection) // 4 + 1
        assertEquals("ver []()docs aqui", s.doc.blocks[0].source)
    }

    // ---- atalhos do Typora (DESIGN.md §7) ----

    @Test
    fun `Ctrl+2 vira H2, repetir volta a parágrafo, com undo`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        assertTrue(s.applyHeadingLevel(2))
        assertEquals("## texto\n", s.text())
        assertEquals(BlockType.HEADING, s.doc.blocks[0].type)
        Thread.sleep(600) // fora da janela de coalescência do undo
        assertTrue(s.applyHeadingLevel(2))
        assertEquals("texto\n", s.text())
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks[0].type)
        s.undo()
        assertEquals("## texto\n", s.text())
    }

    @Test
    fun `Ctrl+= e Ctrl+- seguem a escada do Typora`() {
        val s = EditorState("texto\n")
        s.focus(s.doc.blocks[0])
        assertFalse(s.stepHeadingLevel(increase = false)) // parágrafo não desce
        assertTrue(s.stepHeadingLevel(increase = true))
        assertEquals("###### texto\n", s.text())
        assertTrue(s.stepHeadingLevel(increase = false))
        assertEquals("texto\n", s.text())
    }

    @Test
    fun `título no meio de parágrafo de várias linhas divide em três blocos`() {
        val s = EditorState("a\nb\nc\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("a\nb\nc", TextRange(2)))
        assertTrue(s.applyHeadingLevel(1))
        assertEquals("a\n\n# b\n\nc\n", s.text())
        assertEquals(listOf(BlockType.PARAGRAPH, BlockType.HEADING, BlockType.PARAGRAPH), s.doc.blocks.map { it.type })
        assertEquals(s.doc.blocks[1].id, s.focusedId)
    }

    @Test
    fun `atalho de título não mexe em lista`() {
        val s = EditorState("- item\n")
        s.focus(s.doc.blocks[0])
        assertFalse(s.applyHeadingLevel(1))
        assertEquals("- item\n", s.text())
    }

    @Test
    fun `Ctrl+barra invertida limpa a formatação do bloco inteiro`() {
        val s = EditorState("um **dois** [três](u)\n")
        s.focus(s.doc.blocks[0])
        assertTrue(s.clearFormat())
        assertEquals("um dois três\n", s.text())
        assertFalse(s.clearFormat())
    }

    @Test
    fun `Ctrl+L seleciona a linha e Ctrl+D a palavra`() {
        val s = EditorState("> um dois\n> tres\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("> um dois\n> tres", TextRange(6)))
        assertTrue(s.selectWord())
        assertEquals(TextRange(5, 9), s.editValue.selection)
        assertTrue(s.selectLine())
        assertEquals(TextRange(2, 9), s.editValue.selection) // sem o "> "
    }

    @Test
    fun `Ctrl+Shift+K insere cerca no meio do parágrafo e repetir desfaz`() {
        val s = EditorState("antes depois\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("antes depois", TextRange(5)))
        assertTrue(s.toggleFencedBlock("```"))
        assertEquals("antes\n\n```\n\n```\n\n depois\n", s.text())
        val fence = s.doc.blocks.single { it.type == BlockType.CODE_FENCE }
        assertEquals(fence.id, s.focusedId)
        s.edit(TextFieldValue("```\nx\n```", TextRange(5)))
        assertTrue(s.toggleFencedBlock("```"))
        assertEquals(BlockType.PARAGRAPH, s.doc.blocks.first { it.id == s.focusedId }.type)
        assertTrue(s.text().contains("\n\nx\n\n"))
    }

    @Test
    fun `Ctrl+Shift+M em cerca de código troca para bloco de math`() {
        val s = EditorState("```\nx^2\n```\n")
        s.focus(s.doc.blocks[0])
        assertTrue(s.toggleFencedBlock("$$"))
        assertEquals("$$\nx^2\n$$\n", s.text())
    }

    @Test
    fun `Ctrl+Home e Ctrl+End focam primeiro e último bloco e pedem rolagem`() {
        val s = EditorState("um\n\ndois\n\ntres\n")
        s.focus(s.doc.blocks[1])
        val nonce = s.scrollRequestNonce
        assertTrue(s.jumpToBottom())
        assertEquals(s.doc.blocks[2].id, s.focusedId)
        assertEquals(TextRange(4), s.editValue.selection)
        assertTrue(s.jumpToTop())
        assertEquals(s.doc.blocks[0].id, s.focusedId)
        assertEquals(TextRange(0), s.editValue.selection)
        assertTrue(s.scrollRequestNonce > nonce)
    }

    @Test
    fun `Ctrl+Shift+D apaga a palavra sob o cursor`() {
        val s = EditorState("um dois tres\n")
        s.focus(s.doc.blocks[0])
        s.edit(TextFieldValue("um dois tres", TextRange(4)))
        assertTrue(s.deleteWord())
        assertEquals("um  tres\n", s.text())
        assertEquals(TextRange(3), s.editValue.selection)
    }

    @Test
    fun `Ctrl+L em item de lista não seleciona o marcador`() {
        val s = EditorState("- Texto\n")
        s.focus(s.doc.blocks[0])
        assertTrue(s.selectLine())
        assertEquals(TextRange(2, 7), s.editValue.selection)
        s.wrapSelection("~~")
        assertEquals("- ~~Texto~~\n", s.text())
        assertEquals(BlockType.UNORDERED_LIST, s.doc.blocks[0].type)
    }

    @Test
    fun `modo leitura limpa o foco e barra focus, focusOrCreateBlock e focusBlockIndex`() {
        val original = "# T\n\n- [ ] a\n\nfim\n"
        val s = EditorState(original)
        s.focus(s.doc.blocks[0])
        s.toggleReadMode()
        assertTrue(s.isReadMode)
        assertNull(s.focusedId)

        val focusNonce = s.focusRequestNonce
        s.focus(s.doc.blocks[2])
        s.focusOrCreateBlock()
        assertNull(s.focusedId)
        assertEquals(focusNonce, s.focusRequestNonce)

        val scrollNonce = s.scrollRequestNonce
        s.focusBlockIndex(2)
        assertNull(s.focusedId)
        assertEquals(scrollNonce + 1, s.scrollRequestNonce)
        assertEquals(2, s.scrollRequestBlockIndex)

        s.toggleTask(s.doc.blocks[1].id, 0)
        assertEquals("# T\n\n- [x] a\n\nfim\n", s.text())
        // Undo não muda o documento em modo leitura; volta a valer ao sair dele.
        s.undo()
        assertEquals("# T\n\n- [x] a\n\nfim\n", s.text())
        s.toggleReadMode()
        s.undo()
        assertEquals(original, s.text())
        assertNull(s.focusedId)
    }

    @Test
    fun `sair do modo leitura não foca nada e libera focus de novo`() {
        val original = "um\n\ndois\n"
        val s = EditorState(original)
        s.toggleReadMode()
        s.toggleReadMode()
        assertFalse(s.isReadMode)
        assertNull(s.focusedId)
        assertEquals(original, s.text())

        s.focus(s.doc.blocks[1])
        assertEquals(s.doc.blocks[1].id, s.focusedId)
    }

    @Test
    fun `focusOrCreateBlock em documento vazio não cria bloco no modo leitura`() {
        val s = EditorState("")
        s.toggleReadMode()
        s.focusOrCreateBlock()
        assertTrue(s.doc.blocks.isEmpty())
        assertEquals("", s.text())
    }

    // --- Ctrl+E, inserir parágrafo, copiar como Markdown e modo leitura ---

    private fun focused(text: String, blockIndex: Int = 0, start: Int, end: Int = start): EditorState {
        val s = EditorState(text)
        val block = s.doc.blocks[blockIndex]
        s.focus(block)
        s.edit(TextFieldValue(block.source, TextRange(start, end)))
        return s
    }

    @Test
    fun selectStyleScopeSelectsContentThenMarkers() {
        val s = focused("a **bold** c\n", start = 6)
        assertTrue(s.selectStyleScope())
        assertEquals("bold", s.selectedText())
        assertTrue(s.selectStyleScope())
        assertEquals("**bold**", s.selectedText())
        assertEquals("a **bold** c\n", s.text())
    }

    @Test
    fun selectStyleScopeWithoutSpanSelectsLineContent() {
        val s = focused("- um item\n", start = 4)
        assertTrue(s.selectStyleScope())
        assertEquals("um item", s.selectedText())
    }

    @Test
    fun selectStyleScopeWithoutFocusIsFalse() {
        assertFalse(EditorState("a **b**\n").selectStyleScope())
    }

    @Test
    fun insertParagraphAfterKeepsRestByteExactAndUndoes() {
        val s = focused("a\n\nb\n", start = 1)
        assertTrue(s.insertParagraph(before = false))
        assertEquals("a\n\n\n\nb\n", s.text())
        val p = s.doc.blocks[1]
        assertEquals(BlockType.PARAGRAPH, p.type)
        assertEquals(p.id, s.focusedId)
        assertEquals(TextFieldValue("", TextRange(0)), s.editValue)
        s.undo()
        assertEquals("a\n\nb\n", s.text())
    }

    @Test
    fun insertParagraphBeforeAndAtEdges() {
        val mid = focused("a\n\nb\n", blockIndex = 1, start = 0)
        assertTrue(mid.insertParagraph(before = true))
        assertEquals("a\n\n\n\nb\n", mid.text())
        assertEquals(mid.doc.blocks[1].id, mid.focusedId)

        val first = focused("a\n", start = 0)
        assertTrue(first.insertParagraph(before = true))
        assertEquals("\n\na\n", first.text())

        val last = focused("a\n", start = 1)
        assertTrue(last.insertParagraph(before = false))
        assertEquals("a\n\n\n", last.text())
    }

    @Test
    fun insertParagraphNeedsFocusAndEditMode() {
        assertFalse(EditorState("a\n").insertParagraph(before = false))
        val s = focused("a\n", start = 0)
        s.toggleReadMode()
        assertFalse(s.insertParagraph(before = true))
        assertEquals("a\n", s.text())
    }

    @Test
    fun markdownForCopyUsesSelectionOrWholeBlock() {
        assertEquals("", EditorState("a\n").markdownForCopy())
        assertEquals("**b** c", focused("a **b** c\n\nz\n", start = 9, end = 2).markdownForCopy())
        assertEquals("a **b** c", focused("a **b** c\n\nz\n", start = 3).markdownForCopy())
    }

    @Test
    fun readModeBlocksUndoRedoReplaceAndInsertsButNotTaskToggle() {
        val s = focused("- [ ] tarefa\n\nalfa\n", blockIndex = 1, start = 4)
        s.edit(TextFieldValue("alfa!", TextRange(5)))
        s.undo()
        s.redo()
        assertEquals("- [ ] tarefa\n\nalfa!\n", s.text())
        s.toggleReadMode()

        s.undo()
        s.redo()
        assertEquals(0, s.replaceAll("alfa", "beta"))
        val match = findInDocument(s.doc, "alfa").first()
        assertFalse(s.replaceMatch(match, "beta"))
        assertFalse(s.insertTable())
        assertFalse(s.pasteMarkdownAtCursor("colado"))
        assertEquals("- [ ] tarefa\n\nalfa!\n", s.text())

        s.toggleTask(s.doc.blocks[0].id, 0)
        assertEquals("- [x] tarefa\n\nalfa!\n", s.text())
    }
}
