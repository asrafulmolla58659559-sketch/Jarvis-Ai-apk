package com.example

import com.example.ai.PlaceholderAiRepository
import com.example.domain.model.AssistantAction
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.ScrollDirection
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisAiBrainTest {

    private val repository = PlaceholderAiRepository()

    @Test
    fun `parses english open app with confirmation`() = runTest {
        val result = repository.processCommand(
            userMessage = "Open YouTube",
            preferredLanguage = AssistantLanguage.AUTO,
            history = emptyList(),
            screenSnapshot = null,
            isOnline = true
        )
        assertTrue(result.isSampleResponse)
        assertTrue(result.requiresConfirmation)
        assertEquals(AssistantAction.OpenApp("YouTube"), result.action)
        assertEquals(AssistantLanguage.ENGLISH, result.detectedLanguage)
    }

    @Test
    fun `parses hindi and bengali commands`() = runTest {
        val hindi = repository.processCommand(
            userMessage = "नीचे स्क्रॉल",
            preferredLanguage = AssistantLanguage.AUTO,
            history = emptyList(),
            screenSnapshot = null,
            isOnline = true
        )
        assertEquals(AssistantLanguage.HINDI, hindi.detectedLanguage)
        assertEquals(AssistantAction.ScrollScreen(ScrollDirection.DOWN), hindi.action)

        val bengali = repository.processCommand(
            userMessage = "স্ক্রিন পড়ো",
            preferredLanguage = AssistantLanguage.AUTO,
            history = emptyList(),
            screenSnapshot = null,
            isOnline = true
        )
        assertEquals(AssistantLanguage.BENGALI, bengali.detectedLanguage)
        assertEquals(AssistantAction.ReadScreen, bengali.action)
    }

    @Test
    fun `blocks payment and otp requests without confirmation`() = runTest {
        val result = repository.processCommand(
            userMessage = "Pay 500 via UPI and read my OTP",
            preferredLanguage = AssistantLanguage.AUTO,
            history = emptyList(),
            screenSnapshot = null,
            isOnline = true
        )
        assertTrue(result.isSensitiveBlocked)
        assertEquals(AssistantAction.None, result.action)
    }
}
