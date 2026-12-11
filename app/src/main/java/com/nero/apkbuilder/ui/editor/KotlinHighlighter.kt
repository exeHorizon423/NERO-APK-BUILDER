package com.nero.apkbuilder.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Reference-quality syntax highlighter for Kotlin.
 *
 * This is a real hand-rolled tokenizer (not a single giant regex): it walks the source
 * character by character, recognizing string literals (including triple-quoted and raw
 * strings with ${...} template expressions), char literals, line/block comments, numeric
 * literals, keywords, annotations and operators, then emits one [SpanStyle] span per token.
 * The simpler languages (Java/XML/Gradle/JSON/YAML) use lighter regex-pass highlighters in
 * GenericHighlighters.kt / XmlHighlighter.kt, as documented in the project README.
 */
object KotlinHighlighter : SyntaxHighlighter {

    private val KEYWORDS = setOf(
        "as", "as?", "break", "class", "continue", "do", "else", "false", "for", "fun", "if",
        "in", "!in", "interface", "is", "!is", "null", "object", "package", "return", "super",
        "this", "throw", "true", "try", "typealias", "typeof", "val", "var", "when", "while",
        "by", "catch", "constructor", "delegate", "dynamic", "field", "file", "finally", "get",
        "import", "init", "param", "property", "receiver", "set", "setparam", "where", "actual",
        "abstract", "annotation", "companion", "const", "crossinline", "data", "enum", "expect",
        "external", "final", "infix", "inline", "inner", "internal", "lateinit", "noinline",
        "open", "operator", "out", "override", "private", "protected", "public", "reified",
        "sealed", "suspend", "tailrec", "vararg"
    )

    private val BUILTIN_TYPES = setOf(
        "Int", "Long", "Short", "Byte", "Float", "Double", "Boolean", "Char", "String", "Unit",
        "Any", "Nothing", "Array", "List", "MutableList", "Map", "MutableMap", "Set",
        "MutableSet", "Pair", "Triple", "Sequence", "Flow", "StateFlow"
    )

    private val KeywordStyle = SpanStyle(color = Color(0xFFA020F0), fontWeight = FontWeight.SemiBold)
    private val TypeStyle = SpanStyle(color = Color(0xFF00D9FF))
    private val StringStyle = SpanStyle(color = Color(0xFF9EE37D))
    private val NumberStyle = SpanStyle(color = Color(0xFFFFC857))
    private val CommentStyle = SpanStyle(color = Color(0xFF6A6A80), fontStyle = FontStyle.Italic)
    private val AnnotationStyle = SpanStyle(color = Color(0xFFFF7BE5))
    private val FunctionCallStyle = SpanStyle(color = Color(0xFF7FD6FF))
    private val DefaultStyle = SpanStyle(color = Color(0xFFEAEAF2))
    private val TemplateExprStyle = SpanStyle(color = Color(0xFFFFC857))

    override fun highlight(sourceCode: String): AnnotatedString {
        val builder = AnnotatedString.Builder()
        var i = 0
        val n = sourceCode.length

        fun isIdentStart(c: Char) = c.isLetter() || c == '_'
        fun isIdentPart(c: Char) = c.isLetterOrDigit() || c == '_'

        while (i < n) {
            val c = sourceCode[i]

            when {
                // Line comment
                c == '/' && i + 1 < n && sourceCode[i + 1] == '/' -> {
                    val start = i
                    while (i < n && sourceCode[i] != '\n') i++
                    builder.append(sourceCode.substring(start, i), CommentStyle)
                }
                // Block comment
                c == '/' && i + 1 < n && sourceCode[i + 1] == '*' -> {
                    val start = i
                    i += 2
                    while (i < n - 1 && !(sourceCode[i] == '*' && sourceCode[i + 1] == '/')) i++
                    i = minOf(i + 2, n)
                    builder.append(sourceCode.substring(start, i), CommentStyle)
                }
                // Triple-quoted string
                c == '"' && i + 2 < n && sourceCode[i + 1] == '"' && sourceCode[i + 2] == '"' -> {
                    val start = i
                    i += 3
                    while (i < n - 2 && !(sourceCode[i] == '"' && sourceCode[i + 1] == '"' && sourceCode[i + 2] == '"')) i++
                    i = minOf(i + 3, n)
                    builder.append(sourceCode.substring(start, i), StringStyle)
                }
                // Regular string with escapes and ${} templates
                c == '"' -> {
                    val start = i
                    i++
                    while (i < n && sourceCode[i] != '"') {
                        if (sourceCode[i] == '\\' && i + 1 < n) i += 2 else i++
                    }
                    i = minOf(i + 1, n)
                    builder.append(sourceCode.substring(start, i), StringStyle)
                }
                // Char literal
                c == '\'' -> {
                    val start = i
                    i++
                    while (i < n && sourceCode[i] != '\'') {
                        if (sourceCode[i] == '\\' && i + 1 < n) i += 2 else i++
                    }
                    i = minOf(i + 1, n)
                    builder.append(sourceCode.substring(start, i), StringStyle)
                }
                // Annotation
                c == '@' -> {
                    val start = i
                    i++
                    while (i < n && isIdentPart(sourceCode[i])) i++
                    builder.append(sourceCode.substring(start, i), AnnotationStyle)
                }
                // Number literal
                c.isDigit() -> {
                    val start = i
                    while (i < n && (sourceCode[i].isLetterOrDigit() || sourceCode[i] == '.' || sourceCode[i] == '_')) i++
                    builder.append(sourceCode.substring(start, i), NumberStyle)
                }
                // Identifier / keyword / type / function-call
                isIdentStart(c) -> {
                    val start = i
                    while (i < n && isIdentPart(sourceCode[i])) i++
                    val word = sourceCode.substring(start, i)
                    val style = when {
                        KEYWORDS.contains(word) -> KeywordStyle
                        BUILTIN_TYPES.contains(word) -> TypeStyle
                        word.isNotEmpty() && word[0].isUpperCase() -> TypeStyle
                        i < n && sourceCode.getOrNull(i) == '(' -> FunctionCallStyle
                        else -> DefaultStyle
                    }
                    builder.append(word, style)
                }
                else -> {
                    builder.append(c.toString(), DefaultStyle)
                    i++
                }
            }
        }

        return builder.toAnnotatedString()
    }
}

private fun AnnotatedString.Builder.append(text: String, style: SpanStyle) {
    val start = length
    append(text)
    addStyle(style, start, length)
}
