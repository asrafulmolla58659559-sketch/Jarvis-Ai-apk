package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.JarvisUiState
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldLive

@Composable
fun SecuritySettingsScreen(
    uiState: JarvisUiState,
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleContinuous: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onToggleConfirmActions: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Permission Management
        item(key = "permissions_card") {
            Card(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Permission Management",
                        style = MaterialTheme.typography.titleMedium,
                        color = ArcCyan
                    )

                    PermissionRow(
                        icon = Icons.Filled.Mic,
                        title = "Microphone (Speech & Wake Word)",
                        granted = hasMicPermission,
                        actionLabel = "Grant",
                        testTag = "perm_mic_button",
                        onAction = onRequestMicPermission
                    )

                    PermissionRow(
                        icon = Icons.Filled.Notifications,
                        title = "Notifications (Foreground Service Status)",
                        granted = hasNotificationPermission,
                        actionLabel = "Grant",
                        testTag = "perm_notif_button",
                        onAction = onRequestNotificationPermission
                    )

                    PermissionRow(
                        icon = Icons.Filled.Visibility,
                        title = "Accessibility Service (Screen Control)",
                        granted = uiState.isAccessibilityConnected,
                        actionLabel = "Settings",
                        testTag = "perm_accessibility_button",
                        onAction = onOpenAccessibilitySettings
                    )
                }
            }
        }

        // 2. Voice & Wake Word Controls
        item(key = "voice_settings_card") {
            Card(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Voice & Wake Word",
                        style = MaterialTheme.typography.titleMedium,
                        color = ArcCyan
                    )

                    SettingToggleRow(
                        title = "Wake Word: \"Hey JARVIS\"",
                        subtitle = "Listens in foreground cycles with active MIC indicator.",
                        checked = uiState.settings.wakeWordEnabled,
                        testTag = "wake_word_switch",
                        onCheckedChange = onToggleWakeWord
                    )

                    SettingToggleRow(
                        title = "Continuous Conversation Mode",
                        subtitle = "Automatically listens for follow-up after JARVIS speaks.",
                        checked = uiState.settings.continuousConversation,
                        testTag = "continuous_switch",
                        onCheckedChange = onToggleContinuous
                    )

                    SettingToggleRow(
                        title = "Voice Responses (Text-to-Speech)",
                        subtitle = "Speaks replies naturally in English, Hindi, or Bengali.",
                        checked = uiState.settings.ttsEnabled,
                        testTag = "tts_switch",
                        onCheckedChange = onToggleTts
                    )
                }
            }
        }

        // 3. Security Guardrails
        item(key = "security_guardrails_card") {
            Card(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Shield, contentDescription = null, tint = EmeraldLive)
                        Text(
                            text = "Security & Privacy Guardrails",
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldLive
                        )
                    }

                    SettingToggleRow(
                        title = "Require Confirmation Before Actions",
                        subtitle = "Asks before opening apps, searching, tapping, or capturing screen.",
                        checked = uiState.settings.confirmBeforeActions,
                        testTag = "confirm_actions_switch",
                        onCheckedChange = onToggleConfirmActions
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Password, PIN & OTP auto-redaction: ALWAYS ENFORCED",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Blind payments & unconfirmed sends: ALWAYS BLOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                    }

                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("clear_history_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear Chat & Security Logs")
                    }
                }
            }
        }

        // 4. Android OS Restrictions & Setup Info
        item(key = "android_restrictions_card") {
            Card(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Android OS Restrictions & Architecture",
                        style = MaterialTheme.typography.titleMedium,
                        color = ArcCyan
                    )
                    Text(
                        text = "• Accessibility Service must be enabled manually by the user in Android Settings.\n" +
                            "• MediaProjection screen capture requires per-session OS consent on Android 14+.\n" +
                            "• Background microphone listening displays a persistent system notification.\n" +
                            "• Live Gemini multimodal reasoning requires enabling Firebase AI Logic.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 5. Security Audit Logs
        if (uiState.actionLogs.isNotEmpty()) {
            item(key = "audit_header") {
                Text(
                    text = "Security & Action Audit Log",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
            items(uiState.actionLogs.take(12), key = { it.id }) { log ->
                Card(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.actionType,
                                style = MaterialTheme.typography.labelMedium,
                                color = ArcCyan
                            )
                            Text(
                                text = log.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (log.status == "EXECUTED" || log.status == "ALLOWED") EmeraldLive else AmberCaution
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = log.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) EmeraldLive else AmberCaution,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(text = title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = if (granted) "GRANTED" else "ACTION REQUIRED",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) EmeraldLive else AmberCaution
                )
            }
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                modifier = Modifier
                    .height(48.dp)
                    .testTag(testTag)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
