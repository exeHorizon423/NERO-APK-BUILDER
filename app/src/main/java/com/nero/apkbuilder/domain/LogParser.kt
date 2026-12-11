package com.nero.apkbuilder.domain

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

enum class LogBucket { GENERAL, ACTIONS, WORKFLOW, JOB, STEP }

data class LogLine(
    val bucket: LogBucket,
    val stepName: String?,
    val raw: String,
    val isError: Boolean
)

data class ParsedLogs(
    val lines: List<LogLine>,
    val errorLines: List<LogLine>,
    val buildErrorLines: List<LogLine>
)

/**
 * Downloads and parses job logs from the GitHub Actions "download job logs" endpoint, which
 * redirects to either a plain-text log or a zip of per-step logs depending on the job. Both
 * shapes are handled here.
 */
object LogParser {

    private val REAL_ERROR_PATTERNS = listOf(
        Regex("""(?i)FAILURE:\s"""),
        Regex("""(?i)^e:\s.*\.kt"""),
        Regex("""(?i)\berror:\s"""),
        Regex("""(?i)Exception in thread"""),
        Regex("""(?i)Caused by:"""),
        Regex("""(?i)BUILD FAILED"""),
        Regex("""(?i)Task\s'?:\S*'?\sFAILED"""),
        Regex("""(?i)Unresolved reference"""),
        Regex("""(?i)Unable to resolve dependency"""),
        Regex("""(?i)\b(401|403|404|422|429|500|502|503)\b.*(unauthorized|forbidden|not found|rate limit|error)"""),
        Regex("""(?i)permission denied"""),
        Regex("""(?i)authentication (failed|required)"""),
        Regex("""(?i)network is unreachable"""),
        Regex("""(?i)timed? out"""),
        Regex("""(?i)NullPointerException"""),
        Regex("""(?i)duplicate class"""),
        Regex("""(?i)manifest merger failed""")
    )

    private val BUILD_SPECIFIC_PATTERNS = listOf(
        Regex("""(?i)^e:\s.*\.kt"""),
        Regex("""(?i)\berror:\s.*\.(java|kt|xml|gradle)"""),
        Regex("""(?i)BUILD FAILED"""),
        Regex("""(?i)Task\s'?:\S*'?\sFAILED"""),
        Regex("""(?i)Unresolved reference"""),
        Regex("""(?i)manifest merger failed""")
    )

    fun categorize(stepName: String?): LogBucket = when {
        stepName == null -> LogBucket.GENERAL
        stepName.contains("actions", ignoreCase = true) || stepName.contains("checkout", ignoreCase = true) ||
            stepName.contains("cache", ignoreCase = true) || stepName.contains("setup", ignoreCase = true) -> LogBucket.ACTIONS
        stepName.contains("workflow", ignoreCase = true) -> LogBucket.WORKFLOW
        stepName.contains("job", ignoreCase = true) -> LogBucket.JOB
        else -> LogBucket.STEP
    }

    /** Parses raw bytes returned by the jobs/{id}/logs endpoint (plain text or zip). */
    fun parse(rawBytes: ByteArray): ParsedLogs {
        val lines = mutableListOf<LogLine>()

        val isZip = rawBytes.size > 4 &&
            rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte()

        if (isZip) {
            ZipInputStream(ByteArrayInputStream(rawBytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val stepName = entry.name.substringAfterLast('/').substringBeforeLast('.')
                        val content = zip.readBytes().toString(Charsets.UTF_8)
                        content.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                            lines += buildLogLine(stepName, line)
                        }
                    }
                    entry = zip.nextEntry
                }
            }
        } else {
            val content = rawBytes.toString(Charsets.UTF_8)
            content.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                lines += buildLogLine(null, line)
            }
        }

        val errorLines = lines.filter { it.isError }
        val buildErrorLines = lines.filter { line -> BUILD_SPECIFIC_PATTERNS.any { it.containsMatchIn(line.raw) } }

        return ParsedLogs(lines, errorLines, buildErrorLines)
    }

    private fun buildLogLine(stepName: String?, raw: String): LogLine {
        val isError = REAL_ERROR_PATTERNS.any { it.containsMatchIn(raw) }
        return LogLine(bucket = categorize(stepName), stepName = stepName, raw = raw, isError = isError)
    }
}
