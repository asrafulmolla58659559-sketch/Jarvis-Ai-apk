package com.example.ai

import android.graphics.Bitmap
import com.example.domain.model.AssistantAction
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.ScreenSnapshot
import com.example.domain.model.ScrollDirection
import kotlinx.coroutines.delay

/**
 * Local sample implementation used while Firebase AI Logic is not provisioned.
 * Parses English, Hindi (Devanagari/Hinglish), and Bengali (Bangla/Banglish) commands
 * into real Android actions and returns clearly labeled sample AI responses.
 */
class PlaceholderAiRepository : AiRepository {

    override suspend fun processCommand(
        userMessage: String,
        preferredLanguage: AssistantLanguage,
        history: List<ConversationTurn>,
        screenSnapshot: ScreenSnapshot?,
        isOnline: Boolean
    ): JarvisBrainResult {
        delay(280)
        val trimmed = userMessage.trim()
        val language = detectLanguage(trimmed, preferredLanguage)
        val lower = trimmed.lowercase()

        // 1. Security guard: never auto-execute payments, OTPs, passwords, or blind message sends
        if (containsSensitiveFinancialOrAuthIntent(lower)) {
            val reply = when (language) {
                AssistantLanguage.HINDI ->
                    "[Sample AI Response] सुरक्षा जांच: मैं बिना आपकी स्पष्ट पुष्टि के भुगतान, OTP, पासवर्ड या संदेश भेजने की कार्रवाई नहीं कर सकता।"
                AssistantLanguage.BENGALI ->
                    "[Sample AI Response] নিরাপত্তা সতর্কতা: আপনার সরাসরি অনুমতি ছাড়া আমি পেমেন্ট, OTP, পাসওয়ার্ড বা মেসেজ পাঠানোর কাজ করতে পারি না।"
                else ->
                    "[Sample AI Response] Security Guardrail: I never access passwords/OTPs or execute payments and message sends without your explicit confirmation."
            }
            return JarvisBrainResult(
                replyText = reply,
                detectedLanguage = language,
                action = AssistantAction.None,
                requiresConfirmation = false,
                isSensitiveBlocked = true,
                isSampleResponse = true
            )
        }

        // 2. Capture screen / AI vision request
        if (matchesAny(lower, listOf("screenshot", "capture screen", "analyze screen", "what is on my screen", "screen dekho", "স্ক্রিনশট", "স্ক্রিন দেখো", "स्क्रीनशॉट", "स्क्रीन देखो"))) {
            val reply = when (language) {
                AssistantLanguage.HINDI ->
                    "[Sample AI Response] स्क्रीन कैप्चर और विश्लेषण अनुरोध तैयार है। आगे बढ़ने से पहले स्क्रीन अनुमति की जांच की जाएगी।"
                AssistantLanguage.BENGALI ->
                    "[Sample AI Response] স্ক্রিন ক্যাপচার ও বিশ্লেষণ শুরু করছি। অনুমতি যাচাই করে স্ক্রিন দেখা হবে।"
                else ->
                    "[Sample AI Response] Initiating screen capture and inspection. Screen permission will be verified first."
            }
            return JarvisBrainResult(
                replyText = reply,
                detectedLanguage = language,
                action = AssistantAction.CaptureScreen,
                requiresConfirmation = true,
                confirmationReason = "Capture current device display using MediaProjection",
                isSampleResponse = true
            )
        }

        // 3. Read visible screen text via Accessibility
        if (matchesAny(lower, listOf("read screen", "read this", "screen poro", "screen padho", "স্ক্রিন পড়ো", "স্ক্রিনে কি আছে", "स्क्रीन पढ़ो", "स्क्रीन पर क्या है"))) {
            val summary = if (screenSnapshot != null) {
                val preview = screenSnapshot.visibleTexts.take(6).joinToString(" • ").ifBlank { "No readable text nodes detected." }
                when (language) {
                    AssistantLanguage.HINDI ->
                        "[Sample AI Response] सक्रिय ऐप (${screenSnapshot.appName}) पर दिखाई देने वाला टेक्स्ट: $preview"
                    AssistantLanguage.BENGALI ->
                        "[Sample AI Response] বর্তমান অ্যাপ (${screenSnapshot.appName}) থেকে পড়া টেক্সট: $preview"
                    else ->
                        "[Sample AI Response] Visible text on ${screenSnapshot.appName}: $preview"
                }
            } else {
                when (language) {
                    AssistantLanguage.HINDI ->
                        "[Sample AI Response] स्क्रीन पढ़ने के लिए Accessibility Service और Screen Context अनुमति चालू करें।"
                    AssistantLanguage.BENGALI ->
                        "[Sample AI Response] স্ক্রিন পড়ার জন্য Accessibility Service এবং Screen Context অনুমতি চালু করুন।"
                    else ->
                        "[Sample AI Response] Enable Accessibility Service and Screen Context permission to read the current screen."
                }
            }
            return JarvisBrainResult(
                replyText = summary,
                detectedLanguage = language,
                action = AssistantAction.ReadScreen,
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }

        // 4. Scroll commands
        if (matchesAny(lower, listOf("scroll down", "niche scroll", "নিচে স্ক্রল", "नीचे स्क्रॉल", "page down"))) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Scrolling down on the active screen.",
                    hi = "[Sample AI Response] सक्रिय स्क्रीन को नीचे स्क्रॉल कर रहा हूँ।",
                    bn = "[Sample AI Response] বর্তমান স্ক্রিনটি নিচে স্ক্রল করছি।"
                ),
                detectedLanguage = language,
                action = AssistantAction.ScrollScreen(ScrollDirection.DOWN),
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }
        if (matchesAny(lower, listOf("scroll up", "upore scroll", "upar scroll", "উপরে স্ক্রল", "ऊपर स्क्रॉल", "page up"))) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Scrolling up on the active screen.",
                    hi = "[Sample AI Response] सक्रिय स्क्रीन को ऊपर स्क्रॉल कर रहा हूँ।",
                    bn = "[Sample AI Response] বর্তমান স্ক্রিনটি উপরে স্ক্রল করছি।"
                ),
                detectedLanguage = language,
                action = AssistantAction.ScrollScreen(ScrollDirection.UP),
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }

        // 5. Navigation Back / Home
        if (matchesAny(lower, listOf("go back", "navigate back", "piche jao", "পিছনে যাও", "पीछे जाओ"))) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Navigating back.",
                    hi = "[Sample AI Response] पिछली स्क्रीन पर वापस जा रहा हूँ।",
                    bn = "[Sample AI Response] আগের স্ক্রিনে ফিরে যাচ্ছি।"
                ),
                detectedLanguage = language,
                action = AssistantAction.NavigateBack,
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }
        if (matchesAny(lower, listOf("go home", "home screen", "হোমে যাও", "होम स्क्रीन"))) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Returning to the Android home screen.",
                    hi = "[Sample AI Response] होम स्क्रीन पर वापस जा रहा हूँ।",
                    bn = "[Sample AI Response] হোম স্ক্রিনে ফিরে যাচ্ছি।"
                ),
                detectedLanguage = language,
                action = AssistantAction.NavigateHome,
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }

        // 6. Search inside an app
        val searchExtracted = extractSearchQuery(trimmed)
        if (searchExtracted != null) {
            val (appName, query) = searchExtracted
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Prepared search for \"$query\"${appName?.let { " in $it" } ?: ""}. Confirm to run on your device.",
                    hi = "[Sample AI Response] \"$query\" खोजने की तैयारी है${appName?.let { " ($it में)" } ?: ""}। कृपया पुष्टि करें।",
                    bn = "[Sample AI Response] \"$query\" খোঁজার জন্য প্রস্তুত${appName?.let { " ($it অ্যাপে)" } ?: ""}। অনুগ্রহ করে নিশ্চিত করুন।"
                ),
                detectedLanguage = language,
                action = AssistantAction.SearchInApp(appQuery = appName, searchQuery = query),
                requiresConfirmation = true,
                confirmationReason = "Search \"$query\"${appName?.let { " inside $it" } ?: " on current/web app"}",
                isSampleResponse = true
            )
        }

        // 7. Tap element by label
        val tapTarget = extractTapTarget(trimmed)
        if (tapTarget != null) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Ready to tap \"$tapTarget\" after verifying the active screen.",
                    hi = "[Sample AI Response] स्क्रीन जांचने के बाद \"$tapTarget\" पर टैप करने के लिए तैयार हूँ।",
                    bn = "[Sample AI Response] স্ক্রিন যাচাই করে \"$tapTarget\"-এ ট্যাপ করার জন্য প্রস্তুত।"
                ),
                detectedLanguage = language,
                action = AssistantAction.TapElement(
                    targetText = tapTarget,
                    expectedPackage = screenSnapshot?.packageName
                ),
                requiresConfirmation = true,
                confirmationReason = "Tap UI element \"$tapTarget\" via Accessibility Service",
                isSampleResponse = true
            )
        }

        // 8. Open installed application
        val openAppTarget = extractOpenAppTarget(trimmed)
        if (openAppTarget != null) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Ready to launch \"$openAppTarget\". Please confirm app switch.",
                    hi = "[Sample AI Response] \"$openAppTarget\" खोलने के लिए तैयार हूँ। कृपया पुष्टि करें।",
                    bn = "[Sample AI Response] \"$openAppTarget\" অ্যাপটি খুলতে প্রস্তুত। অনুগ্রহ করে নিশ্চিত করুন।"
                ),
                detectedLanguage = language,
                action = AssistantAction.OpenApp(openAppTarget),
                requiresConfirmation = true,
                confirmationReason = "Launch installed application matching \"$openAppTarget\"",
                isSampleResponse = true
            )
        }

        // 9. List installed apps
        if (matchesAny(lower, listOf("installed apps", "list apps", "which apps", "কোন অ্যাপ", "कौन से ऐप"))) {
            return JarvisBrainResult(
                replyText = localizedReply(
                    language,
                    en = "[Sample AI Response] Checking installed launcher applications on this device.",
                    hi = "[Sample AI Response] इस डिवाइस पर इंस्टॉल किए गए ऐप्स की सूची देख रहा हूँ।",
                    bn = "[Sample AI Response] এই ডিভাইসে ইনস্টল থাকা অ্যাপগুলো দেখাচ্ছি।"
                ),
                detectedLanguage = language,
                action = AssistantAction.ListInstalledApps,
                requiresConfirmation = false,
                isSampleResponse = true
            )
        }

        // 10. Conversational contextual response (with memory of previous turns & offline check)
        val lastUserTopic = history.lastOrNull { it.isUser }?.text?.take(48)
        val offlineNote = if (!isOnline) {
            when (language) {
                AssistantLanguage.HINDI -> " (ऑफ़लाइन मोड सक्रिय)"
                AssistantLanguage.BENGALI -> " (অফলাইন মোড চালু)"
                else -> " (Offline mode active)"
            }
        } else ""

        val conversationalReply = when (language) {
            AssistantLanguage.HINDI ->
                "[Sample AI Response$offlineNote] मैं JARVIS हूँ। मैंने आपका संदेश सुना: \"$trimmed\"।" +
                    (lastUserTopic?.let { " पिछला संदर्भ: \"$it\"।" } ?: "") +
                    " लाइव Gemini उत्तरों के लिए Firebase AI Logic सक्षम करें, या \"Open YouTube\", \"Read screen\", या \"Scroll down\" आज़माएं।"
            AssistantLanguage.BENGALI ->
                "[Sample AI Response$offlineNote] আমি JARVIS। আপনার কথা শুনেছি: \"$trimmed\"।" +
                    (lastUserTopic?.let { " আগের প্রসঙ্গ: \"$it\"।" } ?: "") +
                    " লাইভ Gemini AI উত্তরের জন্য Firebase AI Logic চালু করুন, অথবা \"Open YouTube\", \"Read screen\", \"Scroll down\" বলুন।"
            else ->
                "[Sample AI Response$offlineNote] JARVIS online. I noted: \"$trimmed\"." +
                    (lastUserTopic?.let { " Following up from our previous context (\"$it\")." } ?: "") +
                    " Enable Firebase AI Logic for live Gemini reasoning, or try commands like \"Open Settings\", \"Search weather on Chrome\", \"Read screen\", or \"Scroll down\"."
        }

        return JarvisBrainResult(
            replyText = conversationalReply,
            detectedLanguage = language,
            action = AssistantAction.None,
            requiresConfirmation = false,
            isSampleResponse = true
        )
    }

    override suspend fun analyzeScreen(
        bitmap: Bitmap?,
        screenSnapshot: ScreenSnapshot?,
        prompt: String,
        preferredLanguage: AssistantLanguage,
        isOnline: Boolean
    ): JarvisBrainResult {
        delay(320)
        val language = detectLanguage(prompt, preferredLanguage)
        val appSummary = screenSnapshot?.let { "${it.appName} (${it.packageName})" } ?: "Captured Display"
        val elementSummary = screenSnapshot?.elements
            ?.filter { it.displayLabel.isNotBlank() }
            ?.take(8)
            ?.joinToString(", ") { it.displayLabel }
            ?: "Visual frame (${bitmap?.width ?: 0}x${bitmap?.height ?: 0})"
        val redactedNote = if ((screenSnapshot?.redactedFieldCount ?: 0) > 0) {
            " | ${screenSnapshot?.redactedFieldCount} sensitive field(s) redacted"
        } else ""

        val reply = when (language) {
            AssistantLanguage.HINDI ->
                "[Sample AI Vision Response] स्क्रीन स्रोत: $appSummary$redactedNote। पहचाने गए तत्व: $elementSummary। पूर्ण मल्टीमॉडल इमेज विश्लेषण के लिए Firebase AI Logic आवश्यक है।"
            AssistantLanguage.BENGALI ->
                "[Sample AI Vision Response] স্ক্রিন উৎস: $appSummary$redactedNote। শনাক্তকৃত উপাদান: $elementSummary। সম্পূর্ণ ভিশন বিশ্লেষণের জন্য Firebase AI Logic প্রয়োজন।"
            else ->
                "[Sample AI Vision Response] Screen source: $appSummary$redactedNote. Detected UI elements: $elementSummary. Connect Firebase AI Logic for live multimodal Gemini Vision analysis of screenshots."
        }

        return JarvisBrainResult(
            replyText = reply,
            detectedLanguage = language,
            action = AssistantAction.None,
            isSampleResponse = true
        )
    }

    private fun detectLanguage(text: String, preferred: AssistantLanguage): AssistantLanguage {
        if (preferred != AssistantLanguage.AUTO) return preferred
        val hasBengaliScript = text.any { it in '\u0980'..'\u09FF' }
        if (hasBengaliScript) return AssistantLanguage.BENGALI
        val hasDevanagariScript = text.any { it in '\u0900'..'\u097F' }
        if (hasDevanagariScript) return AssistantLanguage.HINDI

        val lower = text.lowercase()
        val banglishMarkers = listOf("koro", "khulo", "poro", "dekho", "ami", "tumi", "bangla", "kemon", "jau", "korbo")
        if (banglishMarkers.any { lower.contains(it) }) return AssistantLanguage.BENGALI

        val hinglishMarkers = listOf("karo", "kholo", "padho", "dekho", "namaste", "kaise", "mera", "batao", "chalu")
        if (hinglishMarkers.any { lower.contains(it) }) return AssistantLanguage.HINDI

        return AssistantLanguage.ENGLISH
    }

    private fun containsSensitiveFinancialOrAuthIntent(lower: String): Boolean {
        val sensitiveWords = listOf(
            "pay ", "payment", "transfer money", "upi", "bank", "otp", "password",
            "passcode", "cvv", "pin ", "send money", "checkout", "buy now",
            "भुगतान", "ओटीपी", "पासवर्ड", "पेमेंट",
            "পেমেন্ট", "ওটিপি", "পাসওয়ার্ড", "টাকা পাঠাও"
        )
        return sensitiveWords.any { lower.contains(it) }
    }

    private fun matchesAny(lower: String, keywords: List<String>): Boolean =
        keywords.any { lower.contains(it) }

    private fun extractOpenAppTarget(raw: String): String? {
        val patterns = listOf(
            Regex("^(?:hey\\s+jarvis[,\\s]+)?(?:open|launch|start|switch to)\\s+(.+)$", RegexOption.IGNORE_CASE),
            Regex("^(.+?)\\s+(?:kholo|chalu karo|khulo|open karo|open koro)$", RegexOption.IGNORE_CASE),
            Regex("^(?:খোলো|চালু করো|खोलो)\\s+(.+)$", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(raw)
            if (match != null) {
                val target = match.groupValues[1].trim().trimEnd('.', '!', '?')
                if (target.isNotBlank()) return target
            }
        }
        return null
    }

    private fun extractTapTarget(raw: String): String? {
        val regex = Regex("^(?:hey\\s+jarvis[,\\s]+)?(?:tap|click|press)\\s+(?:on\\s+)?(.+)$", RegexOption.IGNORE_CASE)
        val match = regex.find(raw) ?: return null
        return match.groupValues[1].trim().trim('"', '\'', '.', '!', '?').takeIf { it.isNotBlank() }
    }

    private fun extractSearchQuery(raw: String): Pair<String?, String>? {
        val inAppRegex = Regex(
            "^(?:hey\\s+jarvis[,\\s]+)?search\\s+(?:for\\s+)?(.+?)\\s+(?:in|on)\\s+([\\w\\s]+)$",
            RegexOption.IGNORE_CASE
        )
        val inAppMatch = inAppRegex.find(raw)
        if (inAppMatch != null) {
            val query = inAppMatch.groupValues[1].trim()
            val app = inAppMatch.groupValues[2].trim()
            if (query.isNotBlank()) return app to query
        }
        val simpleRegex = Regex("^(?:hey\\s+jarvis[,\\s]+)?search\\s+(?:for\\s+)?(.+)$", RegexOption.IGNORE_CASE)
        val simpleMatch = simpleRegex.find(raw)
        if (simpleMatch != null) {
            val query = simpleMatch.groupValues[1].trim()
            if (query.isNotBlank()) return null to query
        }
        return null
    }

    private fun localizedReply(
        language: AssistantLanguage,
        en: String,
        hi: String,
        bn: String
    ): String = when (language) {
        AssistantLanguage.HINDI -> hi
        AssistantLanguage.BENGALI -> bn
        else -> en
    }
}
