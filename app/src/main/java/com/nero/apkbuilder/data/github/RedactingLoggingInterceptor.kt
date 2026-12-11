package com.nero.apkbuilder.data.github

import okhttp3.logging.HttpLoggingInterceptor

/**
 * Builds a logging interceptor that redacts the Authorization header so the PAT is never
 * written to Logcat, even at BODY log level during debugging.
 */
object RedactingLoggingInterceptor {

    fun create(enabled: Boolean): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = if (enabled) HttpLoggingInterceptor.Level.HEADERS else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("Cookie")
        }
    }
}
