package com.smartglass.ai.core.common.logging

import android.util.Log
import com.smartglass.ai.core.domain.logging.LogCategory
import com.smartglass.ai.core.domain.logging.LogLevel
import com.smartglass.ai.core.domain.logging.RuntimeLogger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultRuntimeLogger @Inject constructor() : RuntimeLogger {
    override fun log(
        category: LogCategory,
        level: LogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ) {
        val structuredTag = "SG/${category.name}/$tag"
        when (level) {
            LogLevel.DEBUG -> Log.d(structuredTag, message)
            LogLevel.INFO -> Log.i(structuredTag, message)
            LogLevel.WARN -> Log.w(structuredTag, message, throwable)
            LogLevel.ERROR -> Log.e(structuredTag, message, throwable)
        }
    }
}
