package com.uaybalam.worldhop.core.companion.chat

import com.uaybalam.worldhop.core.config.ChupiChatConfig
import com.uaybalam.worldhop.core.l10n.TextColumns

enum class PhraseLength(val code: String) {
    SHORT("short"),
    MEDIUM("medium"),
    LONG("long"),
}

enum class PhraseKind(val code: String) {
    STATEMENT("statement"),
    QUESTION("question"),
    EXCLAIM("exclaim"),
}

data class TalkPhrase(val length: PhraseLength, val kind: PhraseKind, val words: Int) {
    val soundId: String get() = "talk_${length.code}_${kind.code}"
}

class TalkPhrases {
    private var consumed = 0

    fun take(text: String, final: Boolean): List<TalkPhrase> {
        val out = mutableListOf<TalkPhrase>()
        var start = consumed
        var i = consumed
        scan@ while (i < text.length) {
            val c = text[i]
            when {
                c == '\n' -> {
                    emit(text, start, i, out)
                    start = i + 1
                }
                c in AT_ONCE -> {
                    val end = runEnd(text, i)
                    emit(text, start, end, out)
                    start = end
                    i = end
                    continue@scan
                }
                c in TERMINATORS -> {
                    val end = runEnd(text, i)
                    if (end >= text.length) break@scan
                    if (text[end].isWhitespace()) {
                        emit(text, start, end, out)
                        start = end
                    }
                    i = end
                    continue@scan
                }
            }
            i++
        }
        if (final) {
            emit(text, start, text.length, out)
            start = text.length
        }
        consumed = start
        return out
    }

    private fun runEnd(text: String, from: Int): Int {
        var j = from + 1
        while (j < text.length && (text[j] in TERMINATORS || text[j] in AT_ONCE || text[j] in CLOSERS)) j++
        return j
    }

    private fun emit(text: String, from: Int, to: Int, out: MutableList<TalkPhrase>) {
        if (to <= from) return
        val sentence = text.substring(from, to).trim()
        val words = words(sentence)
        if (words == 0) return
        val ending = sentence.takeLastWhile { it in TERMINATORS || it in AT_ONCE || it in CLOSERS }
        val kind =
            when {
                ending.any { it == '?' || it == '？' } -> PhraseKind.QUESTION
                ending.any { it == '!' || it == '！' } -> PhraseKind.EXCLAIM
                else -> PhraseKind.STATEMENT
            }
        val length =
            when {
                words <= ChupiChatConfig.SHORT_WORDS -> PhraseLength.SHORT
                words <= ChupiChatConfig.MEDIUM_WORDS -> PhraseLength.MEDIUM
                else -> PhraseLength.LONG
            }
        out += TalkPhrase(length, kind, words)
    }

    private fun words(sentence: String): Int {
        val han = sentence.codePoints().filter(TextColumns::isHan).count().toInt()
        val spaced = sentence.split(WHITESPACE).count { word -> word.any { it.isLetterOrDigit() && !TextColumns.isHan(it.code) } }
        return spaced + (han + ChupiChatConfig.CJK_CHARS_PER_WORD - 1) / ChupiChatConfig.CJK_CHARS_PER_WORD
    }

    private companion object {
        const val TERMINATORS = ".!?…"
        const val AT_ONCE = "。！？"
        const val CLOSERS = "\"')]»”’」』）】》"
        val WHITESPACE = Regex("\\s+")
    }
}
