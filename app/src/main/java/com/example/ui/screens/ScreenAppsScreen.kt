package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.ScrollDirection
import com.example.ui.JarvisUiState
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.EmeraldLive

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreenAppsScreen(
    uiState: JarvisUiState,
    onToggleScreenContext: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRefreshSnapshot: () -> Unit,
    onTestScroll: (ScrollDirection) -> Unit,
    onTestTapElement: (String, String?) -> Unit,
    onRequestScreenCapture: () -> Unit,
    onAnalyzeScreenshot: () -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onSearchInApp: (InstalledAppInfo?, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var appFilter by rememberSaveable { mutableStateOf("") }
    var appSearchQuery by rememberSaveable { mutableStateOf("") }

    val filteredApps = remember(uiState.installedApps, appFilter) {
        if (appFilter.isBlank()) uiState.installedApps
        else uiState.installedApps.filter {
            it.label.contains(appFilter, ignoreCase = true) ||
                it.packageName.contains(appFilter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "vision_notice") {
            FirebaseNoticeBanner(modifier = Modifier.widthIn(max = 720.dp))
        }

        // 1. Accessibility Screen Control Card
        item(key = "accessibility_card") {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = ArcCyan
                            )
                            Column {
                                Text(
                                    text = "Accessibility Screen Control",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (uiState.isAccessibilityConnected) {
                                        "Service Connected • Passwords/OTPs Auto-Redacted"
                                    } else {
                                        "Service Not Enabled in Android Settings"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.isAccessibilityConnected) EmeraldLive else AmberCaution
                                )
                            }
                        }
                        if (!uiState.isAccessibilityConnected) {
                            OutlinedButton(
                                onClick = onOpenAccessibilitySettings,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("enable_accessibility_button")
                            ) {
                                Text("Enable")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Allow Screen Reading & Context",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Only reads non-sensitive text when enabled by you.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.settings.screenContextAllowed,
                            onCheckedChange = onToggleScreenContext,
                            modifier = Modifier.testTag("screen_context_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshSnapshot,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("scan_screen_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Scan Screen")
                        }
                        OutlinedButton(
                            onClick = { onTestScroll(ScrollDirection.DOWN) },
                            enabled = uiState.isAccessibilityConnected,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("scroll_down_button")
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Scroll down", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { onTestScroll(ScrollDirection.UP) },
                            enabled = uiState.isAccessibilityConnected,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("scroll_up_button")
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Scroll up", modifier = Modifier.size(18.dp))
                        }
                    }

                    val snapshot = uiState.screenSnapshot
                    if (snapshot != null) {
                        Text(
                            text = "Active Window: ${snapshot.appName} (${snapshot.packageName}) • Redacted: ${snapshot.redactedFieldCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                        val clickableElements = snapshot.elements.filter { it.displayLabel.isNotBlank() }.take(8)
                        if (clickableElements.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                clickableElements.forEach { el ->
                                    AssistChip(
                                        onClick = { onTestTapElement(el.displayLabel, snapshot.packageName) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.TouchApp,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = el.displayLabel.take(24),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. MediaProjection Screen Capture & Vision Card
        item(key = "screen_capture_card") {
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
                        text = "Screen Capture & AI Vision",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Captures a single screen frame via Android MediaProjection only when you grant OS permission.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onRequestScreenCapture,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("capture_screen_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Capture Screen")
                        }
                        OutlinedButton(
                            onClick = onAnalyzeScreenshot,
                            enabled = uiState.latestScreenshot != null || uiState.screenSnapshot != null,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("analyze_vision_button")
                        ) {
                            Text("Analyze Vision")
                        }
                    }

                    if (!uiState.captureError.isNullOrBlank()) {
                        Text(
                            text = uiState.captureError,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberCaution
                        )
                    }

                    val bmp = uiState.latestScreenshot
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Latest captured screen frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        }

        // 3. Installed Apps & Search Card
        item(key = "installed_apps_header") {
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Apps, contentDescription = null, tint = ArcCyan)
                            Text(
                                text = "Installed Apps (${uiState.installedApps.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        IconButton(
                            onClick = onRefreshApps,
                            modifier = Modifier.testTag("refresh_apps_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh installed apps")
                        }
                    }

                    OutlinedTextField(
                        value = appFilter,
                        onValueChange = { appFilter = it },
                        label = { Text("Filter installed apps") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("filter_apps_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            label = { Text("Search web / app content") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_content_input")
                        )
                        Button(
                            onClick = { onSearchInApp(null, appSearchQuery) },
                            enabled = appSearchQuery.isNotBlank(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("run_search_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        items(filteredApps.take(25), key = { it.packageName }) { app ->
            Card(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = app.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onLaunchApp(app) },
                        modifier = Modifier.testTag("launch_app_${app.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Launch ${app.label}",
                            tint = ArcCyan
                        )
                    }
                }
            }
        }
    }
}
