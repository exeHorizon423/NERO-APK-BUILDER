package com.nero.apkbuilder.ui.editor

import androidx.compose.ui.text.AnnotatedString

/** Common interface for all language highlighters used by the code editor. */
interface SyntaxHighlighter {
    fun highlight(sourceCode: String): AnnotatedString
}

enum class LanguageKind { KOTLIN, JAVA, XML, GRADLE, JSON, YAML, PLAIN }

object LanguageDetector {
    fun detect(fileName: String): LanguageKind {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "kt", "kts" -> if (fileName.endsWith(".kts")) LanguageKind.GRADLE else LanguageKind.KOTLIN
            "java" -> LanguageKind.JAVA
            "xml" -> LanguageKind.XML
            "gradle" -> LanguageKind.GRADLE
            "json" -> LanguageKind.JSON
            "yml", "yaml" -> LanguageKind.YAML
            else -> LanguageKind.PLAIN
        }
    }
}

object SyntaxHighlighterFactory {
    fun forLanguage(kind: LanguageKind): SyntaxHighlighter = when (kind) {
        LanguageKind.KOTLIN -> KotlinHighlighter
        LanguageKind.XML -> XmlHighlighter
        LanguageKind.JAVA -> GenericHighlighters.java
        LanguageKind.GRADLE -> GenericHighlighters.gradle
        LanguageKind.JSON -> GenericHighlighters.json
        LanguageKind.YAML -> GenericHighlighters.yaml
        LanguageKind.PLAIN -> GenericHighlighters.plain
    }
}
