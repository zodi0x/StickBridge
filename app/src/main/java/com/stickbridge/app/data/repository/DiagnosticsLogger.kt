package com.stickbridge.app.data.repository

import android.util.Log
import com.stickbridge.app.data.local.LogDao
import com.stickbridge.app.data.local.LogEntity
import com.stickbridge.app.data.local.toDomain
import com.stickbridge.app.domain.model.LogEntry
import com.stickbridge.app.domain.model.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class DiagnosticsLogger(private val logDao: LogDao) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val logsFlow: Flow<List<LogEntry>> = logDao.observeLogs().map { list ->
        list.map { it.toDomain() }
    }

    fun info(tag: String, message: String) {
        Log.i("StickBridge/$tag", message)
        record(LogLevel.INFO, tag, message)
    }

    fun warn(tag: String, message: String) {
        Log.w("StickBridge/$tag", message)
        record(LogLevel.WARN, tag, message)
    }

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        val fullMsg = if (throwable != null && !throwable.message.isNullOrBlank()) {
            "$message (${throwable.javaClass.simpleName}: ${throwable.message})"
        } else {
            message
        }
        Log.e("StickBridge/$tag", fullMsg, throwable)
        record(LogLevel.ERROR, tag, fullMsg)
    }

    suspend fun clear() {
        logDao.clearAll()
    }

    private fun record(level: LogLevel, tag: String, message: String) {
        scope.launch {
            runCatching {
                logDao.insert(
                    LogEntity(
                        timestamp = System.currentTimeMillis(),
                        level = level.name,
                        tag = tag,
                        message = message
                    )
                )
                logDao.trimOld()
            }
        }
    }
}
