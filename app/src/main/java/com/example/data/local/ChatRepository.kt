package com.example.data.local

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: JarvisDao) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val actionLogs: Flow<List<ActionLogEntity>> = dao.observeActionLogs()

    suspend fun addMessage(
        isUser: Boolean,
        text: String,
        languageCode: String,
        actionLabel: String? = null,
        isSampleResponse: Boolean = false
    ) {
        dao.insertMessage(
            ChatMessageEntity(
                isUser = isUser,
                text = text,
                languageCode = languageCode,
                actionLabel = actionLabel,
                isSampleResponse = isSampleResponse
            )
        )
    }

    suspend fun logAction(actionType: String, detail: String, status: String) {
        dao.insertActionLog(
            ActionLogEntity(
                actionType = actionType,
                detail = detail,
                status = status
            )
        )
    }

    suspend fun clearAllHistory() {
        dao.clearMessages()
        dao.clearActionLogs()
    }
}
