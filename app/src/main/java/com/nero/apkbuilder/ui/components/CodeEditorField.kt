package com.nero.apkbuilder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.nero.apkbuilder.ui.editor.LanguageKind
import com.nero.apkbuilder.ui.editor.SyntaxHighlighterFactory
import com.nero.apkbuilder.ui.theme.CodeFontFamily
import com.nero.apkbuilder.ui.theme.NeroNeonBlue
import com.nero.apkbuilder.ui.theme.NeroSurface
import com.nero.apkbuilder.ui.theme.NeroTextSecondary

/**
 * A single-line-number-gutter code editor built from BasicTextField + a regex/token based
 * SyntaxHighlighter (see ui/editor/SyntaxHighlighter.kt). The gutter is a plain Text column
 * kept in sync by line count; the body renders the highlighted AnnotatedString as a visual
 * transformation while keeping BasicTextField's own TextFieldValue as the single source of
 * truth for cursor/selection, so typing, selection and IME composition all behave normally.
 */
@Composable
fun CodeEditorField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    language: LanguageKind,
    modifier: Modifier = Modifier
) {
    val highlighter = remember(language) { SyntaxHighlighterFactory.forLanguage(language) }
    val lineCount = remember(value.text) { value.text.count { it == '\n' } + 1 }
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .background(NeroSurface)
            .verticalScroll(scrollState)
    ) {
        Column(modifier = Modifier.width(44.dp).padding(top = 8.dp, end = 4.dp)) {
            for (line in 1..lineCount) {
                Text(
                    text = line.toString(),
                    color = NeroTextSecondary,
                    fontFamily = CodeFontFamily,
                    fontSize = LocalTextStyle.current.fontSize,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp),
            textStyle = LocalTextStyle.current.copy(fontFamily = CodeFontFamily, color = androidx.compose.ui.graphics.Color(0xFFEAEAF2)),
            cursorBrush = SolidColor(NeroNeonBlue),
            visualTransformation = { text ->
                androidx.compose.ui.text.input.TransformedText(
                    highlighter.highlight(text.text),
                    androidx.compose.ui.text.input.OffsetMapping.Identity
                )
            }
        )
    }
}

/** Utility to build a TextFieldValue that selects/highlights the next search match. */
fun selectRange(value: TextFieldValue, range: IntRange): TextFieldValue =
    value.copy(selection = TextRange(range.first, range.last + 1))
