package com.messenger.prime

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

object UpdateChecker {

    const val UPDATE_TRANSFER_ID = "prime_update_apk"
    private const val REPO_PATH = "Vaniahorosh/Prime_messenger"
    private const val DEFAULT_RELEASES_URL = "https://github.com/$REPO_PATH/releases"
    private const val CONNECT_TIMEOUT_MS = 7000
    private const val READ_TIMEOUT_MS = 15000
    private const val MIN_APK_BYTES = 10_000L
    private const val SILENT_CHECK_COOLDOWN_MS = 10 * 60 * 1000L

    enum class UpdatePhase {
        IDLE,
        AVAILABLE,
        DOWNLOADING,
        WAITING_PERMISSION,
        READY_TO_INSTALL,
        FAILED
    }

    data class UpdateMirror(
        val id: String,
        val label: String,
        val url: String
    )

    data class ParsedRelease(
        val version: String,
        val notes: String,
        val releaseUrl: String,
        val apkDownloadUrl: String?
    )

    data class UpdateSessionState(
        val phase: UpdatePhase = UpdatePhase.IDLE,
        val version: String = "",
        val notes: String = "",
        val releaseUrl: String = DEFAULT_RELEASES_URL,
        val primaryApkUrl: String? = null,
        val mirrors: List<UpdateMirror> = emptyList(),
        val activeMirrorIndex: Int = 0,
        val activeMirrorLabel: String = "",
        val progress: Int = 0,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val apkFilePath: String? = null,
        val errorMessage: String? = null,
        val autoInstallTriggered: Boolean = false
    )

    interface UpdateStateListener {
        fun onUpdateStateChanged(state: UpdateSessionState)
    }

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private val listeners = CopyOnWriteArrayList<WeakReference<UpdateStateListener>>()
    private val sessionCounter = AtomicLong(0L)
    private val isCheckingMetadata = AtomicBoolean(false)

    @Volatile
    private var lastMetadataCheckTimeMs: Long = 0L

    @Volatile
    private var sessionDismissedVersion: String? = null

    @Volatile
    private var currentState = UpdateSessionState()

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    @JvmStatic
    fun getSessionState(): UpdateSessionState = currentState

    @JvmStatic
    fun registerStateListener(listener: UpdateStateListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
        listeners.add(WeakReference(listener))
        listener.onUpdateStateChanged(currentState)
    }

    @JvmStatic
    fun unregisterStateListener(listener: UpdateStateListener) {
        listeners.removeAll { it.get() == null || it.get() === listener }
    }

    private fun updateState(newState: UpdateSessionState) {
        currentState = newState
        mainHandler.post {
            val stale = mutableListOf<WeakReference<UpdateStateListener>>()
            for (ref in listeners) {
                val listener = ref.get()
                if (listener != null) {
                    try {
                        listener.onUpdateStateChanged(newState)
                    } catch (_: Throwable) {}
                } else {
                    stale.add(ref)
                }
            }
            if (stale.isNotEmpty()) {
                listeners.removeAll(stale)
            }
        }
    }

    @JvmStatic
    fun buildMetadataMirrors(): List<UpdateMirror> {
        val latestApi = "https://api.github.com/repos/$REPO_PATH/releases/latest"
        val listApi = "https://api.github.com/repos/$REPO_PATH/releases?per_page=5"
        return listOf(
            UpdateMirror("github_latest", "GitHub API", latestApi),
            UpdateMirror("ghproxy_latest", "gh-proxy.org", "https://gh-proxy.org/$latestApi"),
            UpdateMirror("ghfast_latest", "ghfast.top", "https://ghfast.top/$latestApi"),
            UpdateMirror("ghproxy_net_latest", "ghproxy.net", "https://ghproxy.net/$latestApi"),
            UpdateMirror("github_list", "GitHub Releases", listApi),
            UpdateMirror("ghproxy_list", "gh-proxy.org (list)", "https://gh-proxy.org/$listApi")
        )
    }

    @JvmStatic
    fun buildApkMirrors(primaryApkUrl: String?): List<UpdateMirror> {
        if (primaryApkUrl.isNullOrBlank()) return emptyList()
        val trimmed = primaryApkUrl.trim()
        val mirrors = ArrayList<UpdateMirror>()
        val seenUrls = LinkedHashSet<String>()

        fun addUnique(id: String, label: String, url: String) {
            if (url.isNotBlank() && seenUrls.add(url)) {
                mirrors.add(UpdateMirror(id, label, url))
            }
        }

        addUnique("github", "GitHub", trimmed)

        val isGitHubAsset = trimmed.startsWith("https://github.com/", ignoreCase = true) ||
            trimmed.contains("githubusercontent.com", ignoreCase = true)
        if (isGitHubAsset) {
            addUnique("gh_proxy_org", "Зеркало 1 (gh-proxy.org)", "https://gh-proxy.org/$trimmed")
            addUnique("ghfast_top", "Зеркало 2 (ghfast.top)", "https://ghfast.top/$trimmed")
            addUnique("ghproxy_net", "Зеркало 3 (ghproxy.net)", "https://ghproxy.net/$trimmed")
            if (trimmed.startsWith("https://github.com/", ignoreCase = true)) {
                val bgithub = trimmed.replaceFirst("https://github.com/", "https://bgithub.xyz/", ignoreCase = true)
                addUnique("bgithub", "Зеркало 4 (bgithub.xyz)", bgithub)
            }
        }
        return mirrors
    }

    @JvmStatic
    fun isValidApkHeader(buffer: ByteArray, bytesRead: Int): Boolean {
        return bytesRead >= 2 && buffer[0] == 0x50.toByte() && buffer[1] == 0x4B.toByte()
    }

    @JvmStatic
    fun parseReleaseJson(rawJson: String, defaultNotes: String = ""): ParsedRelease? {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return null

        return try {
            val root = JsonParser.parseString(trimmed)
            when {
                root.isJsonArray -> {
                    for (item in root.asJsonArray) {
                        if (!item.isJsonObject) continue
                        val parsed = parseSingleReleaseObject(item.asJsonObject, defaultNotes)
                        if (parsed != null) return parsed
                    }
                    null
                }
                root.isJsonObject -> {
                    parseSingleReleaseObject(root.asJsonObject, defaultNotes)
                }
                else -> null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun JsonObject.optStringSafe(key: String, fallback: String = ""): String {
        val el = get(key) ?: return fallback
        if (el.isJsonNull || !el.isJsonPrimitive) return fallback
        return el.asString ?: fallback
    }

    private fun JsonObject.optBooleanSafe(key: String, fallback: Boolean = false): Boolean {
        val el = get(key) ?: return fallback
        if (el.isJsonNull || !el.isJsonPrimitive) return fallback
        return try {
            el.asBoolean
        } catch (_: Throwable) {
            fallback
        }
    }

    private fun parseSingleReleaseObject(json: JsonObject, defaultNotes: String): ParsedRelease? {
        if (json.optBooleanSafe("draft", false)) return null
        val tagName = json.optStringSafe("tag_name").trim()
        if (tagName.isEmpty()) return null
        // Игнорируем релизы ПК версии (пометка Desk)
        if (tagName.contains("Desk", ignoreCase = true)) return null

        val remoteVersion = tagName.removePrefix("v").removePrefix("V").trim()
        if (remoteVersion.isEmpty()) return null

        val releaseUrl = json.optStringSafe("html_url", DEFAULT_RELEASES_URL).ifBlank { DEFAULT_RELEASES_URL }
        val releaseNotes = json.optStringSafe("body").ifBlank { defaultNotes }

        var apkDownloadUrl: String? = null
        val assetsElement = json.get("assets")
        if (assetsElement != null && assetsElement.isJsonArray) {
            for (assetEl in assetsElement.asJsonArray) {
                if (!assetEl.isJsonObject) continue
                val asset = assetEl.asJsonObject
                val name = asset.optStringSafe("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    val candidate = asset.optStringSafe("browser_download_url")
                    if (candidate.isNotBlank()) {
                        apkDownloadUrl = candidate
                        break
                    }
                }
            }
        }

        return ParsedRelease(
            version = remoteVersion,
            notes = releaseNotes,
            releaseUrl = releaseUrl,
            apkDownloadUrl = apkDownloadUrl
        )
    }

    @JvmStatic
    @JvmOverloads
    fun checkForUpdates(activity: Activity, manualCheck: Boolean = false) {
        val appContext = activity.applicationContext
        val activityRef = WeakReference(activity)
        val defaultNotes = PrimeLocaleManager.getString(activity, R.string.update_default_notes)

        thread(name = "PrimeUpdateCheck") {
            isCheckingMetadata.set(true)
            try {
                val parsed = fetchLatestReleaseAcrossMirrors(defaultNotes)
                if (parsed == null) {
                    if (manualCheck) {
                        mainHandler.post {
                            activityRef.get()?.let { act ->
                                if (!act.isFinishing && !act.isDestroyed) {
                                    PrimeNotification.show(
                                        act,
                                        PrimeLocaleManager.getString(act, R.string.update_check_error)
                                    )
                                }
                            }
                        }
                    }
                    return@thread
                }

                lastMetadataCheckTimeMs = System.currentTimeMillis()

                val currentVersion = appContext.packageManager
                    .getPackageInfo(appContext.packageName, 0).versionName ?: "0.0"
                val localVersion = currentVersion.removePrefix("v").removePrefix("V").trim()

                val sp = appContext.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                val ignoredVersion = sp.getString("ignored_update_version", "")

                if (isNewerVersion(localVersion, parsed.version)) {
                    if (manualCheck) {
                        sessionDismissedVersion = null
                        if (ignoredVersion == parsed.version) {
                            sp.edit().remove("ignored_update_version").apply()
                        }
                    } else if (ignoredVersion == parsed.version) {
                        val state = currentState
                        if (state.phase == UpdatePhase.AVAILABLE && state.version == parsed.version) {
                            updateState(UpdateSessionState())
                        }
                        return@thread
                    }

                    publishAvailableUpdateIfIdle(
                        parsed = parsed,
                        ignoredVersion = if (manualCheck) null else ignoredVersion,
                        manualCheck = manualCheck
                    )

                    mainHandler.post {
                        val act = activityRef.get() ?: return@post
                        if (!act.isFinishing && !act.isDestroyed) {
                            showUpdateDialog(
                                activity = act,
                                version = parsed.version,
                                notes = parsed.notes,
                                releaseUrl = parsed.releaseUrl,
                                apkUrl = parsed.apkDownloadUrl
                            )
                        }
                    }
                } else {
                    if (currentState.phase == UpdatePhase.AVAILABLE) {
                        updateState(UpdateSessionState())
                    }
                    if (manualCheck) {
                        mainHandler.post {
                            activityRef.get()?.let { act ->
                                if (!act.isFinishing && !act.isDestroyed) {
                                    PrimeNotification.show(
                                        act,
                                        PrimeLocaleManager.getString(act, R.string.update_latest_version_format, localVersion)
                                    )
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (manualCheck) {
                    mainHandler.post {
                        activityRef.get()?.let { act ->
                            if (!act.isFinishing && !act.isDestroyed) {
                                PrimeNotification.show(
                                    act,
                                    PrimeLocaleManager.getString(act, R.string.update_network_error)
                                )
                            }
                        }
                    }
                }
            } finally {
                isCheckingMetadata.set(false)
            }
        }
    }

    @JvmStatic
    fun checkForUpdatesForHub(activity: Activity) {
        if (currentState.phase != UpdatePhase.IDLE) return
        if (System.currentTimeMillis() - lastMetadataCheckTimeMs < SILENT_CHECK_COOLDOWN_MS) return
        if (!isCheckingMetadata.compareAndSet(false, true)) return

        val appContext = activity.applicationContext
        val defaultNotes = PrimeLocaleManager.getString(activity, R.string.update_default_notes)

        thread(name = "PrimeHubUpdateCheck") {
            try {
                val parsed = fetchLatestReleaseAcrossMirrors(defaultNotes) ?: return@thread
                lastMetadataCheckTimeMs = System.currentTimeMillis()

                val currentVersion = appContext.packageManager
                    .getPackageInfo(appContext.packageName, 0).versionName ?: "0.0"
                val localVersion = currentVersion.removePrefix("v").removePrefix("V").trim()

                val sp = appContext.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                val ignoredVersion = sp.getString("ignored_update_version", "")

                if (isNewerVersion(localVersion, parsed.version)) {
                    publishAvailableUpdateIfIdle(
                        parsed = parsed,
                        ignoredVersion = ignoredVersion,
                        manualCheck = false
                    )
                }
            } catch (_: Throwable) {
            } finally {
                isCheckingMetadata.set(false)
            }
        }
    }

    @JvmStatic
    fun showAvailableUpdateDialog(activity: Activity) {
        val state = currentState
        if (state.version.isBlank()) return
        showUpdateDialog(
            activity = activity,
            version = state.version,
            notes = state.notes,
            releaseUrl = state.releaseUrl,
            apkUrl = state.primaryApkUrl
        )
    }

    @JvmStatic
    fun shouldPublishAvailableUpdate(
        state: UpdateSessionState,
        remoteVersion: String,
        ignoredVersion: String? = null,
        dismissedVersion: String? = null,
        manualCheck: Boolean = false
    ): Boolean {
        if (remoteVersion.isBlank()) return false
        if (!manualCheck) {
            if (ignoredVersion == remoteVersion || dismissedVersion == remoteVersion) {
                return false
            }
        }
        return when (state.phase) {
            UpdatePhase.IDLE -> true
            UpdatePhase.AVAILABLE -> state.version != remoteVersion
            UpdatePhase.FAILED -> isNewerVersion(state.version, remoteVersion)
            UpdatePhase.DOWNLOADING,
            UpdatePhase.WAITING_PERMISSION,
            UpdatePhase.READY_TO_INSTALL -> false
        }
    }

    private fun publishAvailableUpdateIfIdle(
        parsed: ParsedRelease,
        ignoredVersion: String?,
        manualCheck: Boolean
    ) {
        if (!shouldPublishAvailableUpdate(
                state = currentState,
                remoteVersion = parsed.version,
                ignoredVersion = ignoredVersion,
                dismissedVersion = sessionDismissedVersion,
                manualCheck = manualCheck
            )
        ) {
            return
        }

        val safeReleaseUrl = parsed.releaseUrl.ifBlank { DEFAULT_RELEASES_URL }
        val mirrors = buildApkMirrors(parsed.apkDownloadUrl)
        updateState(
            UpdateSessionState(
                phase = UpdatePhase.AVAILABLE,
                version = parsed.version,
                notes = parsed.notes,
                releaseUrl = safeReleaseUrl,
                primaryApkUrl = parsed.apkDownloadUrl,
                mirrors = mirrors,
                activeMirrorIndex = 0,
                activeMirrorLabel = mirrors.firstOrNull()?.label ?: "GitHub"
            )
        )
    }

    private fun fetchLatestReleaseAcrossMirrors(defaultNotes: String): ParsedRelease? {
        val mirrors = buildMetadataMirrors()
        for (mirror in mirrors) {
            var conn: HttpURLConnection? = null
            try {
                conn = openConnectionWithRedirects(mirror.url, acceptHeader = "application/vnd.github+json")
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val body = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
                    val parsed = parseReleaseJson(body, defaultNotes)
                    if (parsed != null) {
                        return parsed
                    }
                }
            } catch (_: Throwable) {
                // Попробовать следующее зеркало
            } finally {
                try {
                    conn?.disconnect()
                } catch (_: Throwable) {}
            }
        }
        return null
    }

    data class ParsedVersionInfo(
        val segments: List<Int>,
        val patchNumber: Int? = null,
        val isPatch: Boolean = false
    )

    private val PATCH_SUFFIX_REGEX = Regex(
        """(?i)[\s._\-(]*\b(?:patch|hotfix)(?=[\s._\-:\d)]|$)[\s._\-:]*(\d*)\)?"""
    )
    private val FIRST_INT_REGEX = Regex("""\d+""")

    @JvmStatic
    fun parseVersionInfo(rawVersion: String): ParsedVersionInfo {
        var cleaned = rawVersion.trim().removePrefix("v").removePrefix("V").trim()
        if (cleaned.isEmpty()) {
            return ParsedVersionInfo(segments = listOf(0), patchNumber = null, isPatch = false)
        }

        val patchMatch = PATCH_SUFFIX_REGEX.find(cleaned)
        val explicitPatchNum: Int? = if (patchMatch != null) {
            val rawNum = patchMatch.groupValues.getOrNull(1).orEmpty()
            val num = rawNum.toIntOrNull() ?: 1
            cleaned = cleaned.removeRange(patchMatch.range).trim()
            num
        } else {
            null
        }

        val baseSegments = cleaned
            .split(".")
            .map { part -> FIRST_INT_REGEX.find(part)?.value?.toIntOrNull() ?: 0 }
            .ifEmpty { listOf(0) }
            .toMutableList()

        val finalPatchNumber: Int?
        val isPatch: Boolean
        if (explicitPatchNum != null) {
            val hasExplicitDigits = !patchMatch?.groupValues?.getOrNull(1).isNullOrEmpty()
            if (hasExplicitDigits || baseSegments.size <= 2) {
                baseSegments.add(explicitPatchNum)
                finalPatchNumber = explicitPatchNum
            } else {
                finalPatchNumber = baseSegments.lastOrNull()?.takeIf { it > 0 } ?: explicitPatchNum
            }
            isPatch = true
        } else if (baseSegments.size >= 3 && baseSegments[2] > 0) {
            finalPatchNumber = baseSegments[2]
            isPatch = true
        } else {
            finalPatchNumber = null
            isPatch = false
        }

        return ParsedVersionInfo(
            segments = baseSegments,
            patchNumber = finalPatchNumber,
            isPatch = isPatch
        )
    }

    @JvmStatic
    fun isNewerVersion(local: String, remote: String): Boolean {
        return try {
            val localParts = parseVersionInfo(local).segments
            val remoteParts = parseVersionInfo(remote).segments

            val maxLength = maxOf(localParts.size, remoteParts.size)
            for (i in 0 until maxLength) {
                val l = localParts.getOrElse(i) { 0 }
                val r = remoteParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
            false
        } catch (_: Exception) {
            remote > local
        }
    }

    private fun showUpdateDialog(
        activity: Activity,
        version: String,
        notes: String,
        releaseUrl: String,
        apkUrl: String?
    ) {
        if (activity.isFinishing || activity.isDestroyed) return

        val density = activity.resources.displayMetrics.density
        val isDark = (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val textPrimary = ContextCompat.getColor(activity, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(activity, R.color.prime_text_secondary)
        val mediumFont = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val maxScrollHeight = (activity.resources.displayMetrics.heightPixels * 0.32).toInt()
        val scrollView = NestedScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isNestedScrollingEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }

        val scrollContent = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, (4 * density).toInt())
        }

        val tvIntro = TextView(activity).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_dialog_intro)
            setTextColor(textSecondary)
            textSize = 14f
            setPadding(0, 0, 0, (12 * density).toInt())
        }

        val tvNotesHeader = TextView(activity).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_whats_new_format, version)
            setTextColor(textPrimary)
            textSize = 14f
            typeface = mediumFont
            setPadding(0, (4 * density).toInt(), 0, (8 * density).toInt())
        }

        val tvNotesBody = TextView(activity).apply {
            text = notes.trim().ifEmpty { PrimeLocaleManager.getString(activity, R.string.update_default_notes) }
            setTextColor(textPrimary)
            textSize = 13.5f
            setLineSpacing(2f * density, 1.2f)
        }

        scrollContent.addView(tvIntro)
        scrollContent.addView(tvNotesHeader)
        scrollContent.addView(tvNotesBody)
        scrollView.addView(scrollContent)

        scrollView.post {
            if (scrollView.height > maxScrollHeight) {
                val params = scrollView.layoutParams
                params.height = maxScrollHeight
                scrollView.layoutParams = params
            }
        }

        container.addView(scrollView)

        var alertDialog: AlertDialog? = null

        val btnDownload = MaterialButton(activity).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_download_btn)
            cornerRadius = (16 * density).toInt()
            typeface = mediumFont
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (48 * density).toInt()
            ).apply {
                topMargin = (16 * density).toInt()
            }
            if (isDark) {
                backgroundTintList = ColorStateList.valueOf(Color.WHITE)
                setTextColor(Color.parseColor("#0F172A"))
            } else {
                backgroundTintList = ColorStateList.valueOf(accentColor)
                setTextColor(ColorAccentManager.getOnAccentColor(accentColor))
            }
            setOnClickListener {
                alertDialog?.dismiss()
                startUpdateInHub(
                    activity = activity,
                    version = version,
                    notes = notes,
                    releaseUrl = releaseUrl,
                    apkUrl = apkUrl
                )
            }
        }

        val secondaryRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (8 * density).toInt()
            }
        }

        val btnLater = MaterialButton(
            activity, null, android.R.attr.borderlessButtonStyle
        ).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_later_btn)
            textSize = 13f
            typeface = mediumFont
            isAllCaps = false
            setTextColor(textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                0,
                (48 * density).toInt(),
                1f
            ).apply {
                marginEnd = (4 * density).toInt()
            }
            setOnClickListener {
                alertDialog?.dismiss()
            }
        }

        val btnIgnore = MaterialButton(
            activity, null, android.R.attr.borderlessButtonStyle
        ).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_ignore_btn)
            textSize = 13f
            typeface = mediumFont
            isAllCaps = false
            setTextColor(textSecondary)
            layoutParams = LinearLayout.LayoutParams(
                0,
                (48 * density).toInt(),
                1.3f
            ).apply {
                marginStart = (4 * density).toInt()
            }
            setOnClickListener {
                val sp = activity.getSharedPreferences("PrimeLocalDB", Context.MODE_PRIVATE)
                sp.edit().putString("ignored_update_version", version).apply()
                if (currentState.phase == UpdatePhase.AVAILABLE && currentState.version == version) {
                    updateState(UpdateSessionState())
                }
                PrimeNotification.show(
                    activity,
                    PrimeLocaleManager.getString(activity, R.string.update_ignored_toast, version)
                )
                alertDialog?.dismiss()
            }
        }

        secondaryRow.addView(btnLater)
        secondaryRow.addView(btnIgnore)

        container.addView(btnDownload)
        container.addView(secondaryRow)

        alertDialog = PrimeBlurDialog.show(
            activity = activity,
            title = PrimeLocaleManager.getString(activity, R.string.update_available_title_format, version),
            customView = container,
            positiveText = "",
            negativeText = null,
            iconRes = R.drawable.ic_download
        )
    }

    @JvmStatic
    fun startUpdateInHub(
        activity: Activity,
        version: String,
        notes: String,
        releaseUrl: String,
        apkUrl: String?,
        startMirrorIndex: Int = 0
    ) {
        val appContext = activity.applicationContext
        val safeReleaseUrl = releaseUrl.ifBlank { DEFAULT_RELEASES_URL }
        val mirrors = buildApkMirrors(apkUrl)
        val initialMirror = mirrors.getOrNull(startMirrorIndex) ?: mirrors.firstOrNull()

        val token = sessionCounter.incrementAndGet()
        abortActiveConnection()

        // Если этот файл уже полностью скачан в Хаб, сразу переходим к установке
        val existingApk = resolveUpdateApkFile(appContext, version)
        if (existingApk.exists() && isValidApkFile(existingApk)) {
            val canInstall = canInstallPackages(appContext)
            updateState(
                UpdateSessionState(
                    phase = if (canInstall) UpdatePhase.READY_TO_INSTALL else UpdatePhase.WAITING_PERMISSION,
                    version = version,
                    notes = notes,
                    releaseUrl = safeReleaseUrl,
                    primaryApkUrl = apkUrl,
                    mirrors = mirrors,
                    activeMirrorIndex = startMirrorIndex.coerceAtLeast(0),
                    activeMirrorLabel = initialMirror?.label ?: "GitHub",
                    progress = 100,
                    downloadedBytes = existingApk.length(),
                    totalBytes = existingApk.length(),
                    apkFilePath = existingApk.absolutePath,
                    autoInstallTriggered = false
                )
            )
            if (activity !is SearchHubActivity) {
                SearchHubActivity.openForUpdate(activity)
            }
            return
        }

        updateState(
            UpdateSessionState(
                phase = UpdatePhase.DOWNLOADING,
                version = version,
                notes = notes,
                releaseUrl = safeReleaseUrl,
                primaryApkUrl = apkUrl,
                mirrors = mirrors,
                activeMirrorIndex = startMirrorIndex.coerceAtLeast(0),
                activeMirrorLabel = initialMirror?.label ?: "GitHub API",
                progress = 0
            )
        )

        if (activity !is SearchHubActivity) {
            SearchHubActivity.openForUpdate(activity)
        }

        beginDownloadThread(
            appContext = appContext,
            token = token,
            version = version,
            notes = notes,
            releaseUrl = safeReleaseUrl,
            primaryApkUrl = apkUrl,
            startMirrorIndex = startMirrorIndex
        )
    }

    @JvmStatic
    fun retryUpdateDownload(activity: Activity, preferredMirrorIndex: Int? = null) {
        val state = currentState
        if (state.version.isBlank()) return
        val index = preferredMirrorIndex ?: 0
        startUpdateInHub(
            activity = activity,
            version = state.version,
            notes = state.notes,
            releaseUrl = state.releaseUrl,
            apkUrl = state.primaryApkUrl,
            startMirrorIndex = index
        )
    }

    @JvmStatic
    fun selectMirrorAndDownload(activity: Activity, mirrorIndex: Int) {
        val state = currentState
        if (state.version.isBlank()) return
        val mirrors = state.mirrors
        if (mirrorIndex !in mirrors.indices) return
        val target = mirrors[mirrorIndex]
        PrimeNotification.show(
            activity,
            PrimeLocaleManager.getString(activity, R.string.update_hub_mirror_fallback_toast, target.label)
        )
        val token = sessionCounter.incrementAndGet()
        abortActiveConnection()
        TransferManager.removeTransfer(UPDATE_TRANSFER_ID)

        updateState(
            state.copy(
                phase = UpdatePhase.DOWNLOADING,
                activeMirrorIndex = mirrorIndex,
                activeMirrorLabel = target.label,
                progress = 0,
                downloadedBytes = 0L,
                totalBytes = 0L,
                errorMessage = null,
                autoInstallTriggered = false
            )
        )

        beginDownloadThread(
            appContext = activity.applicationContext,
            token = token,
            version = state.version,
            notes = state.notes,
            releaseUrl = state.releaseUrl,
            primaryApkUrl = state.primaryApkUrl,
            startMirrorIndex = mirrorIndex
        )
    }

    @JvmStatic
    fun cancelActiveUpdate(context: Context) {
        sessionCounter.incrementAndGet()
        abortActiveConnection()
        TransferManager.removeTransfer(UPDATE_TRANSFER_ID)
        val partFile = File(context.applicationContext.filesDir, "prime_update_pending.apk.part")
        if (partFile.exists()) {
            partFile.delete()
        }
        updateState(UpdateSessionState())
    }

    @JvmStatic
    fun dismissUpdateCard() {
        val state = currentState
        if (state.phase != UpdatePhase.DOWNLOADING) {
            if (state.version.isNotBlank()) {
                sessionDismissedVersion = state.version
            }
            updateState(UpdateSessionState())
        }
    }

    @JvmStatic
    fun syncPermissionAndMaybeInstall(activity: Activity) {
        val state = currentState
        if (state.phase == UpdatePhase.WAITING_PERMISSION && canInstallPackages(activity)) {
            val path = state.apkFilePath
            if (!path.isNullOrBlank() && File(path).exists()) {
                val readyState = state.copy(
                    phase = UpdatePhase.READY_TO_INSTALL,
                    autoInstallTriggered = true
                )
                updateState(readyState)
                installApk(activity, File(path))
            }
        }
    }

    @JvmStatic
    fun continuePendingInstall(activity: Activity, forceLaunch: Boolean = false) {
        val state = currentState
        val path = state.apkFilePath ?: return
        val file = File(path)
        if (!file.exists()) {
            updateState(
                state.copy(
                    phase = UpdatePhase.FAILED,
                    errorMessage = PrimeLocaleManager.getString(activity, R.string.hub_file_not_found)
                )
            )
            return
        }

        if (!canInstallPackages(activity)) {
            updateState(state.copy(phase = UpdatePhase.WAITING_PERMISSION))
            if (forceLaunch) {
                openUnknownSourcesSettings(activity)
            }
            return
        }

        if (forceLaunch || !state.autoInstallTriggered) {
            updateState(state.copy(phase = UpdatePhase.READY_TO_INSTALL, autoInstallTriggered = true))
            installApk(activity, file)
        }
    }

    @JvmStatic
    fun openUnknownSourcesSettings(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${activity.packageName}")
                }
                activity.startActivity(settingsIntent)
                PrimeNotification.show(
                    activity,
                    PrimeLocaleManager.getString(activity, R.string.update_unknown_sources_prompt)
                )
            } catch (_: Throwable) {
                PrimeNotification.show(
                    activity,
                    PrimeLocaleManager.getString(activity, R.string.update_install_error)
                )
            }
        }
    }

    private fun beginDownloadThread(
        appContext: Context,
        token: Long,
        version: String,
        notes: String,
        releaseUrl: String,
        primaryApkUrl: String?,
        startMirrorIndex: Int
    ) {
        val currentUser = DownloadsManager.getCurrentUser(appContext)
            .ifEmpty { DownloadsManager.SYSTEM_UPDATE_USER }
        val fileName = "Prime_v${sanitizeVersionForFile(version)}.apk"
        val destFile = resolveUpdateApkFile(appContext, version)
        val partFile = File(appContext.filesDir, "prime_update_pending.apk.part")

        val cancelAction = Runnable {
            cancelActiveUpdate(appContext)
        }

        thread(name = "PrimeApkDownloader") {
            try {
                var resolvedApkUrl = primaryApkUrl
                if (resolvedApkUrl.isNullOrBlank()) {
                    val defaultNotes = PrimeLocaleManager.getString(appContext, R.string.update_default_notes)
                    val refreshed = fetchLatestReleaseAcrossMirrors(defaultNotes)
                    if (token != sessionCounter.get()) return@thread
                    resolvedApkUrl = refreshed?.apkDownloadUrl
                }

                val mirrors = buildApkMirrors(resolvedApkUrl)
                if (mirrors.isEmpty()) {
                    TransferManager.removeTransfer(UPDATE_TRANSFER_ID)
                    if (token == sessionCounter.get()) {
                        updateState(
                            currentState.copy(
                                phase = UpdatePhase.FAILED,
                                releaseUrl = releaseUrl,
                                errorMessage = PrimeLocaleManager.getString(appContext, R.string.update_hub_status_failed)
                            )
                        )
                    }
                    return@thread
                }

                val orderedIndices = buildMirrorOrder(mirrors.size, startMirrorIndex)
                var downloaded = false
                var winningMirrorLabel = mirrors[orderedIndices.first()].label
                var winningMirrorIdx = orderedIndices.first()
                var lastError: String? = null

                for (mirrorIdx in orderedIndices) {
                    if (token != sessionCounter.get()) return@thread
                    val mirror = mirrors[mirrorIdx]

                    updateState(
                        currentState.copy(
                            phase = UpdatePhase.DOWNLOADING,
                            primaryApkUrl = resolvedApkUrl,
                            mirrors = mirrors,
                            activeMirrorIndex = mirrorIdx,
                            activeMirrorLabel = mirror.label,
                            progress = 0,
                            downloadedBytes = 0L,
                            totalBytes = 0L,
                            errorMessage = null
                        )
                    )

                    TransferManager.updateTransferProgress(
                        id = UPDATE_TRANSFER_ID,
                        fileName = fileName,
                        filePath = destFile.absolutePath,
                        fileSize = 0L,
                        progress = 0,
                        isSending = false,
                        sourceName = mirror.label,
                        sourceType = DownloadSourceType.UPDATE,
                        userLogin = currentUser,
                        cancelAction = cancelAction
                    )

                    try {
                        downloadFromMirror(
                            urlString = mirror.url,
                            partFile = partFile,
                            token = token,
                            onProgress = { progress, readBytes, totalBytes ->
                                if (token != sessionCounter.get()) return@downloadFromMirror
                                TransferManager.updateTransferProgress(
                                    id = UPDATE_TRANSFER_ID,
                                    fileName = fileName,
                                    filePath = destFile.absolutePath,
                                    fileSize = totalBytes,
                                    progress = progress,
                                    isSending = false,
                                    sourceName = mirror.label,
                                    sourceType = DownloadSourceType.UPDATE,
                                    userLogin = currentUser,
                                    cancelAction = cancelAction
                                )
                                updateState(
                                    currentState.copy(
                                        phase = UpdatePhase.DOWNLOADING,
                                        mirrors = mirrors,
                                        activeMirrorIndex = mirrorIdx,
                                        activeMirrorLabel = mirror.label,
                                        progress = progress,
                                        downloadedBytes = readBytes,
                                        totalBytes = totalBytes
                                    )
                                )
                            }
                        )
                        downloaded = true
                        winningMirrorLabel = mirror.label
                        winningMirrorIdx = mirrorIdx
                        break
                    } catch (ex: Throwable) {
                        lastError = ex.message
                        if (partFile.exists()) {
                            partFile.delete()
                        }
                        if (token != sessionCounter.get()) return@thread
                    }
                }

                if (token != sessionCounter.get()) return@thread

                TransferManager.removeTransfer(UPDATE_TRANSFER_ID)

                if (!downloaded) {
                    updateState(
                        currentState.copy(
                            phase = UpdatePhase.FAILED,
                            primaryApkUrl = resolvedApkUrl,
                            mirrors = mirrors,
                            errorMessage = lastError ?: PrimeLocaleManager.getString(appContext, R.string.update_hub_status_failed)
                        )
                    )
                    return@thread
                }

                if (destFile.exists()) {
                    destFile.delete()
                }
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }

                DownloadsManager.addDownload(
                    context = appContext,
                    fileName = destFile.name,
                    filePath = destFile.absolutePath,
                    fileSize = destFile.length(),
                    mimeType = "application/vnd.android.package-archive",
                    sourceType = DownloadSourceType.UPDATE,
                    sourceName = PrimeLocaleManager.getString(appContext, R.string.update_source_name)
                )

                val canInstall = canInstallPackages(appContext)
                updateState(
                    UpdateSessionState(
                        phase = if (canInstall) UpdatePhase.READY_TO_INSTALL else UpdatePhase.WAITING_PERMISSION,
                        version = version,
                        notes = notes,
                        releaseUrl = releaseUrl,
                        primaryApkUrl = resolvedApkUrl,
                        mirrors = mirrors,
                        activeMirrorIndex = winningMirrorIdx,
                        activeMirrorLabel = winningMirrorLabel,
                        progress = 100,
                        downloadedBytes = destFile.length(),
                        totalBytes = destFile.length(),
                        apkFilePath = destFile.absolutePath,
                        errorMessage = null,
                        autoInstallTriggered = false
                    )
                )
            } catch (e: Throwable) {
                if (token != sessionCounter.get()) return@thread
                TransferManager.removeTransfer(UPDATE_TRANSFER_ID)
                if (partFile.exists()) {
                    partFile.delete()
                }
                updateState(
                    currentState.copy(
                        phase = UpdatePhase.FAILED,
                        errorMessage = e.localizedMessage
                            ?: PrimeLocaleManager.getString(appContext, R.string.update_hub_status_failed)
                    )
                )
            }
        }
    }

    private fun buildMirrorOrder(size: Int, startIndex: Int): List<Int> {
        if (size <= 0) return emptyList()
        val safeStart = startIndex.coerceIn(0, size - 1)
        val result = ArrayList<Int>(size)
        for (offset in 0 until size) {
            result.add((safeStart + offset) % size)
        }
        return result
    }

    private fun downloadFromMirror(
        urlString: String,
        partFile: File,
        token: Long,
        onProgress: (progress: Int, readBytes: Long, totalBytes: Long) -> Unit
    ) {
        if (partFile.exists()) {
            partFile.delete()
        }
        var connection: HttpURLConnection? = null
        try {
            connection = openConnectionWithRedirects(urlString, acceptHeader = "*/*")
            activeConnection = connection

            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                throw IllegalStateException("HTTP $code")
            }

            val contentType = connection.contentType.orEmpty()
            if (contentType.contains("text/html", ignoreCase = true)) {
                throw IllegalStateException("HTML response instead of APK")
            }

            val contentLength = connection.contentLengthLong
            val buffer = ByteArray(8192)
            var totalRead = 0L
            var firstChunkValidated = false
            var lastNotifiedProgress = -1
            var lastNotifiedTimeMs = 0L

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    var count: Int
                    while (input.read(buffer).also { count = it } != -1) {
                        if (token != sessionCounter.get()) {
                            throw InterruptedException("Cancelled")
                        }
                        if (!firstChunkValidated) {
                            if (!isValidApkHeader(buffer, count)) {
                                throw IllegalStateException("Invalid APK header")
                            }
                            firstChunkValidated = true
                        }
                        output.write(buffer, 0, count)
                        totalRead += count

                        val now = System.currentTimeMillis()
                        val progress = if (contentLength > 0L) {
                            ((totalRead * 100L) / contentLength).toInt().coerceIn(0, 99)
                        } else {
                            0
                        }
                        if (progress != lastNotifiedProgress && (now - lastNotifiedTimeMs >= 120L || progress == 99)) {
                            lastNotifiedProgress = progress
                            lastNotifiedTimeMs = now
                            onProgress(progress, totalRead, contentLength.coerceAtLeast(totalRead))
                        }
                    }
                    output.flush()
                }
            }

            if (totalRead < MIN_APK_BYTES) {
                throw IllegalStateException("Incomplete APK ($totalRead bytes)")
            }
        } finally {
            if (activeConnection === connection) {
                activeConnection = null
            }
            try {
                connection?.disconnect()
            } catch (_: Throwable) {}
        }
    }

    private fun openConnectionWithRedirects(
        startUrl: String,
        acceptHeader: String
    ): HttpURLConnection {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects <= 6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PrimeMessenger-Android")
                setRequestProperty("Accept", acceptHeader)
            }
            conn.connect()
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Empty redirect location")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun abortActiveConnection() {
        val conn = activeConnection
        activeConnection = null
        if (conn != null) {
            thread(name = "PrimeAbortConn") {
                try {
                    conn.disconnect()
                } catch (_: Throwable) {}
            }
        }
    }

    private fun sanitizeVersionForFile(version: String): String {
        val cleaned = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return cleaned.ifBlank { "latest" }
    }

    private fun resolveUpdateApkFile(context: Context, version: String): File {
        return File(context.filesDir, "prime_update_v${sanitizeVersionForFile(version)}.apk")
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < MIN_APK_BYTES) return false
        return try {
            val header = ByteArray(2)
            val read = file.inputStream().use { it.read(header) }
            isValidApkHeader(header, read)
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    @JvmStatic
    fun installApk(activity: Activity, apkFile: File) {
        try {
            if (!canInstallPackages(activity)) {
                openUnknownSourcesSettings(activity)
                return
            }

            val intent = Intent(Intent.ACTION_VIEW)
            val apkUri = FileProvider.getUriForFile(
                activity,
                "${activity.packageName}.fileprovider",
                apkFile
            )
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            val resInfoList = activity.packageManager.queryIntentActivities(
                intent,
                android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
            )
            for (resolveInfo in resInfoList) {
                val packageName = resolveInfo.activityInfo.packageName
                activity.grantUriPermission(packageName, apkUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            activity.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            PrimeNotification.show(
                activity,
                PrimeLocaleManager.getString(activity, R.string.update_install_error)
            )
        }
    }
}
