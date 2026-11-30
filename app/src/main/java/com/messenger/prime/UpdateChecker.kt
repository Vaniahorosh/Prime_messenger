package com.messenger.prime

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object UpdateChecker {

    fun checkForUpdates(activity: Activity, manualCheck: Boolean = false) {
        thread {
            try {
                val url = URL("https://api.github.com/repos/Vaniahorosh/Prime_messenger/releases/latest")
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 5000
                connection.readTimeout = 5000

                if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                    val reader = BufferedReader(InputStreamReader(connection.inputStream))
                    val response = reader.readText()
                    reader.close()

                    val json = JSONObject(response)
                    val tagName = json.optString("tag_name", "")
                    
                    // Игнорируем релизы ПК версии (пометка Desk), чтобы не запрашивать мобильное обновление
                    if (tagName.contains("Desk", ignoreCase = true)) {
                        return@thread
                    }

                    val releaseUrl = json.optString("html_url", "https://github.com/Vaniahorosh/Prime_messenger/releases/")
                    val releaseNotes = json.optString("body", PrimeLocaleManager.getString(activity, R.string.update_default_notes))

                    var apkDownloadUrl: String? = null
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i)
                            val name = asset?.optString("name", "") ?: ""
                            if (name.endsWith(".apk")) {
                                apkDownloadUrl = asset?.optString("browser_download_url")
                                break
                            }
                        }
                    }

                    val currentVersion = activity.packageManager.getPackageInfo(activity.packageName, 0).versionName ?: "0.0"
                    
                    val remoteVersion = tagName.replace("v", "").replace("V", "").trim()
                    val localVersion = currentVersion.replace("v", "").replace("V", "").trim()

                    val sp = activity.getSharedPreferences("PrimeLocalDB", Activity.MODE_PRIVATE)
                    val ignoredVersion = sp.getString("ignored_update_version", "")

                    if (isNewerVersion(localVersion, remoteVersion)) {
                        if (!manualCheck && ignoredVersion == remoteVersion) {
                            return@thread
                        }
                        Handler(Looper.getMainLooper()).post {
                            showUpdateDialog(activity, remoteVersion, releaseNotes, releaseUrl, apkDownloadUrl)
                        }
                    } else if (manualCheck) {
                        Handler(Looper.getMainLooper()).post {
                            PrimeNotification.show(
                                activity,
                                PrimeLocaleManager.getString(activity, R.string.update_latest_version_format, localVersion)
                            )
                        }
                    }
                } else if (manualCheck) {
                    Handler(Looper.getMainLooper()).post {
                        PrimeNotification.show(
                            activity,
                            PrimeLocaleManager.getString(activity, R.string.update_check_error)
                        )
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                if (manualCheck) {
                    Handler(Looper.getMainLooper()).post {
                        PrimeNotification.show(
                            activity,
                            PrimeLocaleManager.getString(activity, R.string.update_network_error)
                        )
                    }
                }
            }
        }
    }

    private fun isNewerVersion(local: String, remote: String): Boolean {
        try {
            val localParts = local.split(".").map { it.toIntOrNull() ?: 0 }
            val remoteParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
            
            val maxLength = maxOf(localParts.size, remoteParts.size)
            for (i in 0 until maxLength) {
                val l = localParts.getOrElse(i) { 0 }
                val r = remoteParts.getOrElse(i) { 0 }
                if (r > l) return true
                if (r < l) return false
            }
        } catch (e: Exception) {
            return remote > local
        }
        return false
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
        val isDark = (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val textPrimary = androidx.core.content.ContextCompat.getColor(activity, R.color.prime_text_primary)
        val textSecondary = androidx.core.content.ContextCompat.getColor(activity, R.color.prime_text_secondary)
        val mediumFont = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val maxScrollHeight = (activity.resources.displayMetrics.heightPixels * 0.32).toInt()
        val scrollView = androidx.core.widget.NestedScrollView(activity).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isNestedScrollingEnabled = true
            overScrollMode = android.view.View.OVER_SCROLL_IF_CONTENT_SCROLLS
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

        val btnDownload = com.google.android.material.button.MaterialButton(activity).apply {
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
                backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE)
                setTextColor(android.graphics.Color.parseColor("#0F172A"))
            } else {
                backgroundTintList = android.content.res.ColorStateList.valueOf(accentColor)
                setTextColor(ColorAccentManager.getOnAccentColor(accentColor))
            }
            setOnClickListener {
                alertDialog?.dismiss()
                if (apkUrl != null) {
                    downloadAndInstallApk(activity, apkUrl)
                } else {
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl))
                        activity.startActivity(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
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

        val btnLater = com.google.android.material.button.MaterialButton(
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

        val btnIgnore = com.google.android.material.button.MaterialButton(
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
                val sp = activity.getSharedPreferences("PrimeLocalDB", Activity.MODE_PRIVATE)
                sp.edit().putString("ignored_update_version", version).apply()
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

    private fun downloadAndInstallApk(activity: Activity, downloadUrl: String) {
        val uiContainer = createProgressDialog(activity)
        val progressDialog = uiContainer.dialog
        val progressBar = uiContainer.progressBar
        val tvProgress = uiContainer.tvProgress

        thread {
            try {
                val url = URL(downloadUrl)
                val connection = url.openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.connect()

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw Exception("Server returned HTTP ${connection.responseCode}")
                }

                val fileLength = connection.contentLength
                val tempFile = File(activity.cacheDir, "prime_update.apk")
                if (tempFile.exists()) {
                    tempFile.delete()
                }

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val data = ByteArray(4096)
                        var total: Long = 0
                        var count: Int

                        while (input.read(data).also { count = it } != -1) {
                            total += count
                            if (fileLength > 0) {
                                val progress = (total * 100 / fileLength).toInt()
                                Handler(Looper.getMainLooper()).post {
                                    progressBar.isIndeterminate = false
                                    progressBar.progress = progress
                                    tvProgress.text = PrimeLocaleManager.getString(
                                        activity,
                                        R.string.update_downloaded_progress_format,
                                        progress
                                    )
                                }
                            }
                            output.write(data, 0, count)
                        }
                        output.flush()
                    }
                }

                DownloadsManager.addDownload(
                    context = activity,
                    fileName = "prime_update.apk",
                    filePath = tempFile.absolutePath,
                    fileSize = tempFile.length(),
                    mimeType = "application/vnd.android.package-archive",
                    sourceType = DownloadSourceType.UPDATE,
                    sourceName = PrimeLocaleManager.getString(activity, R.string.update_source_name)
                )

                Handler(Looper.getMainLooper()).post {
                    progressDialog?.dismiss()
                    installApk(activity, tempFile)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Handler(Looper.getMainLooper()).post {
                    progressDialog?.dismiss()
                    try {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl))
                        activity.startActivity(intent)
                    } catch (ex: Exception) {
                        ex.printStackTrace()
                    }
                }
            }
        }
    }

    private fun installApk(activity: Activity, apkFile: File) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                if (!activity.packageManager.canRequestPackageInstalls()) {
                    val settingsIntent = Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${activity.packageName}")
                    }
                    activity.startActivity(settingsIntent)
                    PrimeNotification.show(
                        activity,
                        PrimeLocaleManager.getString(activity, R.string.update_unknown_sources_prompt)
                    )
                    return
                }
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

            val resInfoList = activity.packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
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

    private class ProgressUI(
        val dialog: AlertDialog?,
        val progressBar: ProgressBar,
        val tvProgress: TextView
    )

    private fun createProgressDialog(activity: Activity): ProgressUI {
        val density = activity.resources.displayMetrics.density
        val accentColor = ColorAccentManager.getCurrentAccentColor(activity)
        val textSecondary = androidx.core.content.ContextCompat.getColor(activity, R.color.prime_text_secondary)

        val layout = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (8 * density).toInt(), 0, (4 * density).toInt())
            gravity = Gravity.CENTER
        }

        val progressBar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            progressTintList = android.content.res.ColorStateList.valueOf(accentColor)
            indeterminateTintList = android.content.res.ColorStateList.valueOf(accentColor)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val tvProgress = TextView(activity).apply {
            text = PrimeLocaleManager.getString(activity, R.string.update_downloading_prep)
            setTextColor(textSecondary)
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(0, (12 * density).toInt(), 0, 0)
        }

        layout.addView(progressBar)
        layout.addView(tvProgress)

        val dialog = PrimeBlurDialog.show(
            activity = activity,
            title = PrimeLocaleManager.getString(activity, R.string.update_downloading_title),
            message = null,
            positiveText = PrimeLocaleManager.getString(activity, R.string.update_background_btn),
            negativeText = null,
            iconRes = R.drawable.ic_download,
            customView = layout,
            onPositive = {
                // Диалог просто закроется, а поток скачивания продолжит работу
            }
        )

        return ProgressUI(dialog, progressBar, tvProgress)
    }
}
