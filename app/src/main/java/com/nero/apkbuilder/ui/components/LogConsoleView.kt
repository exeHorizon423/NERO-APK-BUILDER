package com.nero.apkbuilder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nero.apkbuilder.domain.LogLine
import com.nero.apkbuilder.ui.theme.CodeFontFamily
import com.nero.apkbuilder.ui.theme.NeroError
import com.nero.apkbuilder.ui.theme.NeroSurface
import com.nero.apkbuilder.ui.theme.NeroTextPrimary

/** Scrollable monospace log viewer with error lines highlighted red and search-match highlight. */
@Composable
fun LogConsoleView(
    lines: List<LogLine>,
    highlightQuery: String = "",
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.background(NeroSurface).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(lines) { line ->
            val isMatch = highlightQuery.isNotBlank() && line.raw.contains(highlightQuery, ignoreCase = true)
            Text(
                text = line.raw,
                color = if (line.isError) NeroError else NeroTextPrimary,
                fontFamily = CodeFontFamily,
                fontSize = MaterialTheme.typography.bodySmall.fontSize,
                modifier = if (isMatch) Modifier.background(Color(0x3300D9FF)) else Modifier
            )
        }
    }
}
