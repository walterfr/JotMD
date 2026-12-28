package io.github.walterfr.jotmd.core

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * Resultado da decodificação de bytes de texto preservando o [charset] detectado.
 */
data class DecodedText(
    val text: String,
    val charset: Charset,
)

val WINDOWS_1252: Charset = Charset.forName("windows-1252")

/**
 * Decodifica [bytes] tentando UTF-8 estrito primeiro; em caso de sequência inválida,
 * faz fallback para [WINDOWS_1252] sem gerar `U+FFFD`.
 */
fun decodeTextPreservingEncoding(bytes: ByteArray): DecodedText {
    val decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        val text = decoder.decode(ByteBuffer.wrap(bytes)).toString()
        DecodedText(text, Charsets.UTF_8)
    } catch (_: CharacterCodingException) {
        DecodedText(String(bytes, WINDOWS_1252), WINDOWS_1252)
    }
}

/** Resultado da codificação de texto com o [charset] efetivamente gravado. */
class EncodedText(
    val bytes: ByteArray,
    val charset: Charset,
)

/**
 * Codifica [text] no [charset] original quando possível; se houver caracteres
 * não representáveis (ex.: emoji ou CJK em Windows-1252), promove para UTF-8
 * e retorna [Charsets.UTF_8] em [EncodedText.charset].
 */
fun encodeTextPreservingCharset(text: String, charset: Charset): EncodedText {
    if (charset == Charsets.UTF_8) return EncodedText(text.toByteArray(Charsets.UTF_8), Charsets.UTF_8)
    val encoder = charset.newEncoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        val buf = encoder.encode(CharBuffer.wrap(text))
        EncodedText(ByteArray(buf.remaining()).also { buf.get(it) }, charset)
    } catch (_: CharacterCodingException) {
        EncodedText(text.toByteArray(Charsets.UTF_8), Charsets.UTF_8)
    }
}

/**
 * Codifica [text] no [charset] original quando possível; se houver caracteres
 * não representáveis (ex.: emoji ou CJK em Windows-1252), promove para UTF-8.
 */
fun encodeTextWithCharset(text: String, charset: Charset): ByteArray =
    encodeTextPreservingCharset(text, charset).bytes
