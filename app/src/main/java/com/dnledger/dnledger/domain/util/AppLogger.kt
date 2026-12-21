package com.dnledger.dnledger.domain.util

import android.util.Log

enum class AppLogLevel(val value: Int) {
    DEBUG(500),
    INFO(800),
    WARNING(900),
    ERROR(1000),
}

object AppLogger {
    fun debug(
        message: String,
        category: String? = null,
        channel: String? = null,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        log(AppLogLevel.DEBUG, channel ?: category ?: "App", message, error, stackTrace)
    }

    fun info(
        message: String,
        category: String? = null,
        channel: String? = null,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        log(AppLogLevel.INFO, channel ?: category ?: "App", message, error, stackTrace)
    }

    fun warning(
        message: String,
        category: String? = null,
        channel: String? = null,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        log(AppLogLevel.WARNING, channel ?: category ?: "App", message, error, stackTrace)
    }

    fun error(
        message: String,
        category: String? = null,
        channel: String? = null,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        log(AppLogLevel.ERROR, channel ?: category ?: "App", message, error, stackTrace)
    }

    fun pdf(
        message: String,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        if (error != null) {
            log(AppLogLevel.ERROR, "PDF", message, error, stackTrace)
        } else {
            log(AppLogLevel.INFO, "PDF", message, null, null)
        }
    }

    fun db(
        message: String,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        if (error != null) {
            log(AppLogLevel.ERROR, "DB", message, error, stackTrace)
        } else {
            log(AppLogLevel.INFO, "DB", message, null, null)
        }
    }

    fun ui(
        message: String,
        error: Throwable? = null,
        stackTrace: Throwable? = null,
    ) {
        log(AppLogLevel.DEBUG, "UI", message, error, stackTrace)
    }

    private fun log(
        level: AppLogLevel,
        category: String,
        message: String,
        error: Throwable?,
        stackTrace: Throwable?,
    ) {
        val tag = "DNledger.$category"
        when (level) {
            AppLogLevel.DEBUG -> Log.d(tag, message, error)
            AppLogLevel.INFO -> Log.i(tag, message, error)
            AppLogLevel.WARNING -> Log.w(tag, message, error)
            AppLogLevel.ERROR -> Log.e(tag, message, stackTrace ?: error)
        }
    }
}
