package com.example.device

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import com.example.domain.model.InstalledAppInfo
import com.example.service.ActionResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppControlManager(private val context: Context) {

    private val aliasMap = mapOf(
        "यूट्यूब" to "youtube",
        "ইউটিউব" to "youtube",
        "क्रोम" to "chrome",
        "ক্রোম" to "chrome",
        "सेटिंग्स" to "settings",
        "সেটিংস" to "settings",
        "कैमरा" to "camera",
        "ক্যামেরা" to "camera",
        "मैप्स" to "maps",
        "ম্যাপস" to "maps",
        "व्हाट्सएप" to "whatsapp",
        "হোয়াটসঅ্যাপ" to "whatsapp"
    )

    fun listInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveList
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm).toString()
                InstalledAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun findBestAppMatch(query: String): InstalledAppInfo? {
        val normalized = aliasMap[query.trim()] ?: query.trim().lowercase()
        val apps = listInstalledApps()
        return apps.firstOrNull { it.label.equals(normalized, ignoreCase = true) }
            ?: apps.firstOrNull { it.label.lowercase().contains(normalized) }
            ?: apps.firstOrNull { it.packageName.lowercase().contains(normalized) }
    }

    fun launchAppByPackage(packageName: String): ActionResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ActionResult.Failure("App $packageName cannot be launched directly.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            ActionResult.Success("Opened $packageName.")
        } catch (e: Exception) {
            ActionResult.Failure(e.localizedMessage ?: "Failed to launch $packageName.")
        }
    }

    fun launchAppByQuery(appQuery: String): ActionResult {
        val match = findBestAppMatch(appQuery)
            ?: return ActionResult.Failure("No installed launcher app matched \"$appQuery\".")
        return launchAppByPackage(match.packageName).let { result ->
            if (result is ActionResult.Success) {
                ActionResult.Success("Opened ${match.label} (${match.packageName}).")
            } else result
        }
    }

    fun searchInApp(appQuery: String?, searchQuery: String): ActionResult {
        if (!appQuery.isNullOrBlank()) {
            val match = findBestAppMatch(appQuery)
            if (match != null) {
                val appSearchIntent = Intent(Intent.ACTION_SEARCH).apply {
                    setPackage(match.packageName)
                    putExtra(SearchManager.QUERY, searchQuery)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (appSearchIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(appSearchIntent)
                    return ActionResult.Success("Searched \"$searchQuery\" in ${match.label}.")
                }
                // Fallback: open the app so user/Accessibility can inspect & fill search
                val launch = launchAppByPackage(match.packageName)
                if (launch is ActionResult.Success) {
                    return ActionResult.Success("Opened ${match.label}. Tap or speak again on its search bar to enter \"$searchQuery\".")
                }
            }
        }

        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, searchQuery)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(webSearchIntent)
            ActionResult.Success("Launched system search for \"$searchQuery\".")
        } catch (e: Exception) {
            ActionResult.Failure("No search handler available: ${e.localizedMessage ?: "unknown error"}")
        }
    }
}

class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = true
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }
    }

    init {
        try {
            connectivityManager.registerDefaultNetworkCallback(callback)
        } catch (_: Exception) {
            // Fallback to initial check if callback registration fails
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun release() {
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }
}
