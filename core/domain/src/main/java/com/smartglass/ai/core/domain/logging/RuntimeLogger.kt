package com.smartglass.ai.core.domain.logging

enum class LogCategory {
    Runtime,
    Engine,
    Service,
    Media,
    AI,
    BLE,
    Streaming,
    Metrics
}

interface RuntimeLogger {
    fun log(category: LogCategory, level: LogLevel, tag: String, message: String, throwable: Throwable? = null)

    fun d(category: LogCategory, tag: String, message: String) = log(category, LogLevel.DEBUG, tag, message)
    fun i(category: LogCategory, tag: String, message: String) = log(category, LogLevel.INFO, tag, message)
    fun w(category: LogCategory, tag: String, message: String, throwable: Throwable? = null) = log(category, LogLevel.WARN, tag, message, throwable)
    fun e(category: LogCategory, tag: String, message: String, throwable: Throwable? = null) = log(category, LogLevel.ERROR, tag, message, throwable)

    // Legacy support for early migrations
    fun d(tag: String, message: String) = d(LogCategory.Runtime, tag, message)
    fun i(tag: String, message: String) = i(LogCategory.Runtime, tag, message)
    fun w(tag: String, message: String, throwable: Throwable? = null) = w(LogCategory.Runtime, tag, message, throwable)
    fun e(tag: String, message: String, throwable: Throwable? = null) = e(LogCategory.Runtime, tag, message, throwable)
}

enum class LogLevel {
    DEBUG, INFO, WARN, ERROR
}
