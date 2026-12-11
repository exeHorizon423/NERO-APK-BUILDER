package com.nero.apkbuilder.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle

/**
 * Second full reference highlighter: a real character-walking tokenizer for XML (used for
 * AndroidManifest.xml, layouts, res/values files, file_paths.xml, etc).
 * Recognizes: <!-- comments -->, <?xml ... ?> declarations, tag names, attribute names,
 * attribute string values, and "&entity;" references.
 */
object XmlHighlighter : SyntaxHighlighter {

    private val TagStyle = SpanStyle(color = Color(0xFF00D9FF))
    private val AttrNameStyle = SpanStyle(color = Color(0xFFFF7BE5))
    private val AttrValueStyle = SpanStyle(color = Color(0xFF9EE37D))
    private val CommentStyle = SpanStyle(color = Color(0xFF6A6A80), fontStyle = FontStyle.Italic)
    private val EntityStyle = SpanStyle(color = Color(0xFFFFC857))
    private val PunctuationStyle = SpanStyle(color = Color(0xFFA020F0))
    private val DefaultStyle = SpanStyle(color = Color(0xFFEAEAF2))

    override fun highlight(sourceCode: String): AnnotatedString {
        val builder = AnnotatedString.Builder()
        var i = 0
        val n = sourceCode.length

        fun appendStyled(text: String, style: SpanStyle) {
            val start = builder.length
            builder.append(text)
            builder.addStyle(style, start, builder.length)
        }

        while (i < n) {
            val c = sourceCode[i]
            when {
                c == '<' && sourceCode.startsWith("<!--", i) -> {
                    val end = sourceCode.indexOf("-->", i).let { if (it == -1) n else it + 3 }
                    appendStyled(sourceCode.substring(i, end), CommentStyle)
                    i = end
                }
                c == '<' -> {
                    val tagEnd = sourceCode.indexOf('>', i).let { if (it == -1) n else it + 1 }
                    val tagText = sourceCode.substring(i, tagEnd)
                    highlightTag(tagText, ::appendStyled)
                    i = tagEnd
                }
                c == '&' -> {
                    val semi = sourceCode.indexOf(';', i)
                    if (semi != -1 && semi - i < 10) {
                        appendStyled(sourceCode.substring(i, semi + 1), EntityStyle)
                        i = semi + 1
                    } else {
                        appendStyled(c.toString(), DefaultStyle)
                        i++
                    }
                }
                else -> {
                    val start = i
                    while (i < n && sourceCode[i] != '<' && sourceCode[i] != '&') i++
                    appendStyled(sourceCode.substring(start, i), DefaultStyle)
                }
            }
        }

        return builder.toAnnotatedString()
    }

    private fun highlightTag(tagText: String, appendStyled: (String, SpanStyle) -> Unit) {
        // Very small state machine over the single tag string: </ or < , tag name, then
        // repeated attr="value" pairs, then /> or >.
        var j = 0
        val m = tagText.length

        fun isNameChar(ch: Char) = ch.isLetterOrDigit() || ch == ':' || ch == '-' || ch == '_' || ch == '.'

        // Leading punctuation: "<", "</"
        val leadEnd = if (tagText.startsWith("</")) 2 else 1
        appendStyled(tagText.substring(0, minOf(leadEnd, m)), PunctuationStyle)
        j = leadEnd

        // Tag name
        val nameStart = j
        while (j < m && isNameChar(tagText[j])) j++
        appendStyled(tagText.substring(nameStart, j), TagStyle)

        while (j < m) {
            val ch = tagText[j]
            when {
                ch.isWhitespace() -> {
                    appendStyled(ch.toString(), SpanStyle(color = Color(0xFFEAEAF2)))
                    j++
                }
                ch == '/' || ch == '>' -> {
                    appendStyled(ch.toString(), PunctuationStyle)
                    j++
                }
                isNameChar(ch) -> {
                    val attrStart = j
                    while (j < m && isNameChar(tagText[j])) j++
                    appendStyled(tagText.substring(attrStart, j), AttrNameStyle)
                }
                ch == '=' -> {
                    appendStyled("=", PunctuationStyle)
                    j++
                }
                ch == '"' || ch == '\'' -> {
                    val quote = ch
                    val valStart = j
                    j++
                    while (j < m && tagText[j] != quote) j++
                    j = minOf(j + 1, m)
                    appendStyled(tagText.substring(valStart, j), AttrValueStyle)
                }
                else -> {
                    appendStyled(ch.toString(), SpanStyle(color = Color(0xFFEAEAF2)))
                    j++
                }
            }
        }
    }
}
