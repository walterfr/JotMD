package io.github.walterfr.jotmd.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATETIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** Nome padrão do arquivo de nota diária no formato `YYYY-MM-DD.md`. */
fun dailyNoteFilename(date: LocalDate = LocalDate.now()): String =
    "${date.format(DATE_FORMAT)}.md"

/** Conteúdo inicial padrão de uma nota diária (`# YYYY-MM-DD\n\n`). */
fun dailyNoteInitialContent(date: LocalDate = LocalDate.now()): String =
    "# ${date.format(DATE_FORMAT)}\n\n"

/**
 * Expande marcadores literais (`{{date}}`, `{{time}}`, `{{datetime}}`, `{{title}}`)
 * em [template] usando substituição literal sem interpretação de regex.
 */
fun expandTemplate(
    template: String,
    title: String = "",
    dateTime: LocalDateTime = LocalDateTime.now(),
): String = template
    .replace("{{datetime}}", dateTime.format(DATETIME_FORMAT))
    .replace("{{date}}", dateTime.format(DATE_FORMAT))
    .replace("{{time}}", dateTime.format(TIME_FORMAT))
    .replace("{{title}}", title)
