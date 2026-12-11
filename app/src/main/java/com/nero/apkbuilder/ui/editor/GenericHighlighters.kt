package com.nero.apkbuilder.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Lightweight regex-pass highlighter: scans a fixed, ordered list of (pattern -> style) rules
 * and applies the first matching rule per character range. Simpler than KotlinHighlighter /
 * XmlHighlighter (no real tokenizer / nesting awareness) but enough for readable code review.
 */
private class RegexHighlighter(private val rules: List<Pair<Regex, SpanStyle>>) : SyntaxHighlighter {

    override fun highlight(sourceCode: String): AnnotatedString {
        val builder = AnnotatedString.Builder(sourceCode)
        // Track which ranges are already claimed so earlier (higher priority) rules win.
        val claimed = BooleanArray(sourceCode.length)

        for ((regex, style) in rules) {
            for (match in regex.findAll(sourceCode)) {
                val range = match.range
                if (range.isEmpty()) continue
                var alreadyClaimed = false
                for (idx in range) {
                    if (idx < claimed.size && claimed[idx]) { alreadyClaimed = true; break }
                }
                if (alreadyClaimed) continue
                builder.addStyle(style, range.first, range.last + 1)
                for (idx in range) if (idx < claimed.size) claimed[idx] = true
            }
        }
        return builder.toAnnotatedString()
    }
}

object GenericHighlighters {

    private val commentStyle = SpanStyle(color = Color(0xFF6A6A80), fontStyle = FontStyle.Italic)
    private val stringStyle = SpanStyle(color = Color(0xFF9EE37D))
    private val numberStyle = SpanStyle(color = Color(0xFFFFC857))
    private val keywordStyle = SpanStyle(color = Color(0xFFA020F0), fontWeight = FontWeight.SemiBold)
    private val typeStyle = SpanStyle(color = Color(0xFF00D9FF))
    private val keyStyle = SpanStyle(color = Color(0xFFFF7BE5))
    private val punctuationStyle = SpanStyle(color = Color(0xFF7FD6FF))

    val java: SyntaxHighlighter = RegexHighlighter(
        listOf(
            Regex("""//.*""") to commentStyle,
            Regex("""/\*[\s\S]*?\*/""") to commentStyle,
            Regex(""""(?:[^"\\]|\\.)*"""") to stringStyle,
            Regex("""\b\d+(\.\d+)?[fFdDlL]?\b""") to numberStyle,
            Regex("""\b(public|private|protected|static|final|abstract|class|interface|extends|implements|import|package|new|return|void|int|long|double|float|boolean|char|byte|short|if|else|for|while|do|switch|case|break|continue|try|catch|finally|throw|throws|this|super|null|true|false|enum|synchronized|volatile|transient|instanceof|default)\b""") to keywordStyle,
            Regex("""\b[A-Z][A-Za-z0-9_]*\b""") to typeStyle
        )
    )

    val gradle: SyntaxHighlighter = RegexHighlighter(
        listOf(
            Regex("""//.*""") to commentStyle,
            Regex("""/\*[\s\S]*?\*/""") to commentStyle,
            Regex(""""(?:[^"\\]|\\.)*"""") to stringStyle,
            Regex("""'(?:[^'\\]|\\.)*'""") to stringStyle,
            Regex("""\b\d+(\.\d+)*\b""") to numberStyle,
            Regex("""\b(plugins|dependencies|android|buildTypes|defaultConfig|implementation|api|testImplementation|debugImplementation|kapt|ksp|apply|id|version|alias|sourceSets|repositories|google|mavenCentral|task|def|val|var|fun|class|object|if|else|for|true|false|namespace|compileSdk|minSdk|targetSdk)\b""") to keywordStyle,
            Regex("""\b[A-Z][A-Za-z0-9_.]*\b""") to typeStyle
        )
    )

    val json: SyntaxHighlighter = RegexHighlighter(
        listOf(
            Regex(""""(?:[^"\\]|\\.)*"\s*(?=:)""") to keyStyle,
            Regex(""""(?:[^"\\]|\\.)*"""") to stringStyle,
            Regex("""\b-?\d+(\.\d+)?([eE][+-]?\d+)?\b""") to numberStyle,
            Regex("""\b(true|false|null)\b""") to keywordStyle,
            Regex("""[\{\}\[\]:,]""") to punctuationStyle
        )
    )

    val yaml: SyntaxHighlighter = RegexHighlighter(
        listOf(
            Regex("""#.*""") to commentStyle,
            Regex("""^\s*[A-Za-z0-9_\-\.]+(?=\s*:)""", RegexOption.MULTILINE) to keyStyle,
            Regex(""""(?:[^"\\]|\\.)*"""") to stringStyle,
            Regex("""'(?:[^'\\]|\\.)*'""") to stringStyle,
            Regex("""\b(true|false|null|on|off|yes|no)\b""") to keywordStyle,
            Regex("""\b-?\d+(\.\d+)?\b""") to numberStyle,
            Regex("""^\s*-""", RegexOption.MULTILINE) to punctuationStyle
        )
    )

    val plain: SyntaxHighlighter = object : SyntaxHighlighter {
        override fun highlight(sourceCode: String): AnnotatedString = AnnotatedString(sourceCode)
    }
}
