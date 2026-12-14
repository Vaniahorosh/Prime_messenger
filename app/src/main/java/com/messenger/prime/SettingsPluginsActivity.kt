package com.messenger.prime

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.messenger.prime.databinding.ActivitySettingsPluginsBinding
import com.messenger.prime.shapes.M3EDrawable
import com.messenger.prime.shapes.M3EShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsPluginsActivity : BaseSettingsDetailActivity() {

    private lateinit var b: ActivitySettingsPluginsBinding

    private val pluginsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshPluginsList()
        }
    }

    private val pluginFilePickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isEmpty()) return@registerForActivityResult
            importSelectedUris(uris)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsPluginsBinding.inflate(layoutInflater)
        setContentView(b.root)

        setupDetailHeroChrome(
            rootView = b.root,
            heroStage = b.layoutPluginsHeroStage,
            heroOverlay = b.layoutPluginsHeroOverlay,
            scrollView = b.scrollPluginsSettings,
            title = getString(R.string.settings_plugins_title),
            subtitle = getString(R.string.settings_hub_plugins_default_sub),
            heroHeightFraction = 0.28f,
            heroMinDp = 208,
            heroMaxDp = 256,
            animatedCards = listOf(b.cardImportPlugin, b.cardPlugins)
        )

        configureDetailAction(
            rootView = b.root,
            iconRes = R.drawable.ic_add,
            contentDescription = getString(R.string.settings_plugins_add)
        ) {
            showAddPluginDialog()
        }

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val isDark = SettingsSupport.isDarkThemeActive(this)

        b.flPluginsHeroBadge.background = M3EDrawable(
            shape = M3EShapes.gem,
            color = ColorUtils.setAlphaComponent(accentColor, if (isDark) 68 else 36)
        )
        b.ivPluginsHeroIcon.imageTintList = ColorStateList.valueOf(accentColor)

        SettingsSupport.applyM3EBadgeIcon(b.ivIconImportCard, accentColor, M3EShapes.circle, isDark)
        SettingsSupport.applyM3EBadgeIcon(b.ivIconPluginsCard, accentColor, M3EShapes.gem, isDark)

        b.tvTitleImportCard.setTextColor(accentColor)
        b.tvTitlePluginsCard.setTextColor(accentColor)

        b.btnPickPluginFile.tag = "do_not_tint"
        b.btnPickPluginFile.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnPickPluginFile.setTextColor(onAccent)
        b.btnPickPluginFile.iconTint = ColorStateList.valueOf(onAccent)
        b.btnPickPluginFile.setOnClickListener { openPluginFilePicker() }

        b.btnPasteClipboardPlugin.tag = "do_not_tint"
        b.btnPasteClipboardPlugin.setOnClickListener { importFromClipboard() }

        b.btnAddPlugin.tag = "do_not_tint"
        b.btnAddPlugin.backgroundTintList = ColorStateList.valueOf(accentColor)
        b.btnAddPlugin.iconTint = ColorStateList.valueOf(onAccent)
        b.btnAddPlugin.setOnClickListener { showAddPluginDialog() }

        try {
            ContextCompat.registerReceiver(
                this,
                pluginsReceiver,
                IntentFilter(PluginManager.ACTION_PLUGINS_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        } catch (_: Exception) {}

        refreshPluginsList()
        ColorAccentManager.tintViewTree(b.root, accentColor)
        handleIncomingPluginIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingPluginIntent(intent)
    }

    private fun handleIncomingPluginIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return
        if (PluginRuntime.handleIncomingPluginIntent(this, incomingIntent)) {
            refreshPluginsList()
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(pluginsReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun openPluginFilePicker() {
        try {
            pluginFilePickerLauncher.launch(arrayOf("*/*"))
        } catch (_: Exception) {
            PrimeNotification.show(this, getString(R.string.settings_plugins_picker_error))
        }
    }

    private fun importSelectedUris(uris: List<Uri>) {
        lifecycleScope.launch(Dispatchers.IO) {
            var importedCount = 0
            var lastPlugin: PluginItem? = null
            for (uri in uris) {
                val fileName = resolveDisplayName(uri)
                val imported = PluginManager.importPluginFile(this@SettingsPluginsActivity, uri, fileName)
                if (imported != null) {
                    importedCount++
                    lastPlugin = imported
                }
            }
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                refreshPluginsList()
                when {
                    importedCount == 1 && lastPlugin != null -> {
                        PrimeNotification.show(
                            this@SettingsPluginsActivity,
                            getString(R.string.settings_plugins_imported_format, lastPlugin.effectiveTitle())
                        )
                    }
                    importedCount > 1 -> {
                        PrimeNotification.show(
                            this@SettingsPluginsActivity,
                            getString(R.string.settings_plugins_imported_many_format, importedCount)
                        )
                    }
                    else -> {
                        PrimeNotification.show(this@SettingsPluginsActivity, getString(R.string.settings_plugins_import_error))
                    }
                }
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        } catch (_: Exception) {}
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun importFromClipboard() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        val rawText = cm?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()

        if (rawText.isBlank()) {
            PrimeNotification.show(this, getString(R.string.settings_plugins_clipboard_empty))
            return
        }

        val (detectedType, detectedExt) = PluginManager.detectTypeFromContent(rawText)
        val parsed = PluginManifestParser.parseFromCode("plugin.$detectedExt", detectedType, rawText)
        val defaultName = (parsed.displayName.takeIf { it.isNotBlank() && it != "plugin" } ?: "plugin")
            .replace(Regex("[/\\\\:*?\"<>|\\s]+"), "_") + ".$detectedExt"

        val density = resources.displayMetrics.density
        val pad8 = (8 * density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad8, 0, pad8)
        }
        val etFileName = PrimeBlurDialog.createStyledInput(
            context = this,
            hint = defaultName,
            initialText = defaultName
        )
        container.addView(etFileName)

        PrimeBlurDialog.show(
            activity = this,
            title = getString(R.string.settings_plugins_add_source_clipboard),
            message = "$detectedType · ${rawText.lines().size} строк",
            positiveText = getString(R.string.settings_plugins_install_btn),
            negativeText = getString(R.string.action_cancel),
            iconRes = R.drawable.ic_copy,
            customView = container,
            onPositive = {
                val chosenName = etFileName.text.toString().trim().ifBlank { defaultName }
                val plugin = PluginManager.importPluginFromText(
                    context = this,
                    rawText = rawText,
                    suggestedName = chosenName,
                    explicitType = detectedType
                )
                if (plugin != null) {
                    refreshPluginsList()
                    PrimeNotification.show(
                        this,
                        getString(R.string.settings_plugins_imported_format, plugin.effectiveTitle())
                    )
                } else {
                    PrimeNotification.show(this, getString(R.string.settings_plugins_import_error))
                }
            }
        )
    }

    private fun refreshPluginsList() {
        val list = PluginManager.getAllPlugins(this)
        val activeCount = list.count { it.isEnabled }
        val commandCount = list.filter { it.isEnabled }.sumOf { it.commands.size }
        val summaryText = if (list.isEmpty()) {
            getString(R.string.settings_plugins_summary_empty)
        } else {
            getString(R.string.settings_plugins_summary_active_format, activeCount, list.size, commandCount)
        }
        updateDetailSubtitle(b.root, summaryText)
        b.tvHeroPluginsCount.text = summaryText

        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val density = resources.displayMetrics.density

        b.containerPluginsList.removeAllViews()
        if (list.isEmpty()) {
            b.tvEmptyPluginsNotice.visibility = View.VISIBLE
            b.containerPluginsList.visibility = View.GONE
        } else {
            b.tvEmptyPluginsNotice.visibility = View.GONE
            b.containerPluginsList.visibility = View.VISIBLE

            list.forEach { plugin ->
                val row = layoutInflater.inflate(R.layout.item_plugin_row, b.containerPluginsList, false)
                val tvBadge = row.findViewById<TextView>(R.id.tvPluginLangBadge)
                val tvName = row.findViewById<TextView>(R.id.tvPluginName)
                val tvSubtitle = row.findViewById<TextView>(R.id.tvPluginSubtitle)
                val switchEnable = row.findViewById<MaterialSwitch>(R.id.switchPluginEnable)
                val btnDelete = row.findViewById<View>(R.id.btnDeletePlugin)
                val btnRun = row.findViewById<ImageView>(R.id.btnRunPlugin)

                tvBadge?.apply {
                    text = plugin.shortBadgeLabel()
                    val badgeColor = if (plugin.isEnabled) accentColor else ContextCompat.getColor(
                        this@SettingsPluginsActivity,
                        R.color.prime_text_secondary
                    )
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 10f * density
                        setColor(badgeColor)
                    }
                    setTextColor(if (plugin.isEnabled) onAccent else Color.WHITE)
                }

                btnRun?.imageTintList = ColorStateList.valueOf(accentColor)
                tvName.text = plugin.effectiveTitle()

                val statusStr = getString(
                    if (plugin.isEnabled) R.string.settings_plugins_status_active
                    else R.string.settings_plugins_status_disabled
                )
                val metaParts = mutableListOf(plugin.engineDisplayLabel())
                if (plugin.commands.isNotEmpty()) {
                    metaParts.add(plugin.commands.joinToString(", "))
                }
                metaParts.add(statusStr)
                if (plugin.lastDurationMs > 0L) {
                    metaParts.add("${plugin.lastDurationMs} ms")
                }
                tvSubtitle.text = metaParts.joinToString(" · ")

                switchEnable.setOnCheckedChangeListener(null)
                switchEnable.isChecked = plugin.isEnabled
                switchEnable.setOnCheckedChangeListener { _, isChecked ->
                    PluginManager.togglePlugin(this, plugin.id, isChecked)
                    refreshPluginsList()
                }

                btnRun?.setOnClickListener {
                    btnRun.isEnabled = false
                    btnRun.alpha = 0.45f
                    PluginExecutor.executeDetailedAsync(
                        context = this,
                        plugin = plugin,
                        event = PluginEventContext(hook = "manual")
                    ) { res ->
                        if (!isFinishing && !isDestroyed) {
                            btnRun.isEnabled = true
                            btnRun.alpha = 1f
                            val msg = if (res.success) {
                                res.output.ifBlank { getString(R.string.settings_plugins_result_empty) }
                            } else {
                                res.error.ifBlank { getString(R.string.settings_plugins_import_error) }
                            }
                            PrimeNotification.show(this, msg.take(140))
                            refreshPluginsList()
                        }
                    }
                }

                btnDelete.setOnClickListener {
                    PrimeBlurDialog.show(
                        activity = this,
                        title = getString(R.string.settings_plugins_delete_dialog_title),
                        message = getString(R.string.settings_plugins_delete_dialog_msg, plugin.effectiveTitle()),
                        positiveText = getString(R.string.action_delete),
                        negativeText = getString(R.string.action_cancel),
                        isPositiveDanger = true,
                        onPositive = {
                            PluginManager.deletePlugin(this, plugin.id)
                            refreshPluginsList()
                            PrimeNotification.show(this, getString(R.string.settings_plugins_deleted))
                        }
                    )
                }

                row.setOnClickListener { showPluginInspectorDialog(plugin) }
                b.containerPluginsList.addView(row)
            }
        }
    }

    private fun showAddPluginDialog() {
        PrimeBlurDialog.showList(
            activity = this,
            title = getString(R.string.settings_plugins_add_dialog_title),
            items = arrayOf(
                getString(R.string.settings_plugins_add_source_file),
                getString(R.string.settings_plugins_add_source_clipboard)
            ),
            iconRes = R.drawable.ic_add,
            onItemSelected = { index, _ ->
                if (index == 0) {
                    openPluginFilePicker()
                } else {
                    importFromClipboard()
                }
            }
        )
    }

    private fun showPluginInspectorDialog(plugin: PluginItem) {
        val density = resources.displayMetrics.density
        val pad4 = (4 * density).toInt()
        val pad8 = (8 * density).toInt()
        val pad12 = (12 * density).toInt()
        val pad16 = (16 * density).toInt()

        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val textSecondary = ContextCompat.getColor(this, R.color.prime_text_secondary)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)
        val searchBg = ContextCompat.getColor(this, R.color.prime_search_bg)
        val accentColor = ColorAccentManager.getCurrentAccentColor(this)
        val onAccent = ColorAccentManager.getOnAccentColor(accentColor)
        val mediumFont = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, pad4, 0, pad4)
        }
        scroll.addView(root)

        // Metadata summary block
        val metaLines = buildList {
            add("${plugin.engineDisplayLabel()} · v${plugin.version}")
            if (plugin.author.isNotBlank()) add("Автор: ${plugin.author}")
            add("Файл: ${plugin.name}")
            if (plugin.description.isNotBlank()) add(plugin.description)
            if (plugin.commands.isNotEmpty()) add("Команды: ${plugin.commands.joinToString(", ")}")
            if (plugin.hooks.isNotEmpty()) add("Хуки: ${plugin.hooks.joinToString(", ")}")
        }
        val tvMeta = TextView(this).apply {
            text = metaLines.joinToString("\n")
            setTextColor(textSecondary)
            textSize = 12.5f
            fontFeatureSettings = "tnum"
            setLineSpacing(0f, 1.25f)
        }
        root.addView(tvMeta)

        // Optional arguments input
        val etArgs = PrimeBlurDialog.createStyledInput(
            context = this,
            hint = getString(R.string.settings_plugins_inspector_args_hint)
        ).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = pad12
            }
        }
        root.addView(etArgs)

        // Output console label + read-only box
        val tvConsoleLabel = TextView(this).apply {
            text = getString(R.string.settings_plugins_inspector_output)
            setTextColor(textPrimary)
            textSize = 13f
            typeface = mediumFont
            setPadding(0, pad16, 0, pad8)
        }
        root.addView(tvConsoleLabel)

        val tvConsole = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            fontFeatureSettings = "tnum"
            textSize = 12f
            setTextColor(textPrimary)
            setTextIsSelectable(true)
            setPadding(pad12, pad12, pad12, pad12)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * density
                setColor(searchBg)
                setStroke((1 * density).toInt(), dividerColor)
            }
            text = formatInspectorConsole(plugin)
        }
        root.addView(tvConsole)

        // Action row: Run | Source (read-only) | Share
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = pad12
            }
        }

        val btnRun = MaterialButton(this).apply {
            tag = "do_not_tint"
            text = getString(R.string.settings_plugins_inspector_run)
            isAllCaps = false
            textSize = 13f
            typeface = mediumFont
            minimumHeight = (48 * density).toInt()
            cornerRadius = (14 * density).toInt()
            stateListAnimator = null
            elevation = 0f
            backgroundTintList = ColorStateList.valueOf(accentColor)
            setTextColor(onAccent)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        btnRun.setOnClickListener {
            val argsInput = etArgs.text.toString().trim()
            btnRun.isEnabled = false
            btnRun.text = getString(R.string.settings_plugins_inspector_running)
            PluginExecutor.executeDetailedAsync(
                context = this,
                plugin = plugin,
                event = PluginEventContext(hook = "manual", args = argsInput)
            ) { res ->
                if (!isFinishing && !isDestroyed) {
                    btnRun.isEnabled = true
                    btnRun.text = getString(R.string.settings_plugins_inspector_run)
                    val updated = PluginManager.getAllPlugins(this).find { it.id == plugin.id } ?: plugin
                    tvConsole.text = formatExecutionResultConsole(res, updated)
                    refreshPluginsList()
                }
            }
        }
        actionsRow.addView(btnRun)

        if (!plugin.isBinaryRuntime()) {
            val btnSource = MaterialButton(this).apply {
                tag = "do_not_tint"
                text = getString(R.string.settings_plugins_inspector_view_code)
                isAllCaps = false
                textSize = 13f
                typeface = mediumFont
                minimumHeight = (48 * density).toInt()
                cornerRadius = (14 * density).toInt()
                stateListAnimator = null
                elevation = 0f
                backgroundTintList = ColorStateList.valueOf(searchBg)
                setTextColor(textPrimary)
                strokeColor = ColorStateList.valueOf(dividerColor)
                strokeWidth = (1 * density).toInt()
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = pad8
                }
                setOnClickListener { showReadOnlySourceDialog(plugin) }
            }
            actionsRow.addView(btnSource)
        }

        val btnShare = MaterialButton(this).apply {
            tag = "do_not_tint"
            text = getString(R.string.settings_plugins_inspector_share)
            isAllCaps = false
            textSize = 13f
            typeface = mediumFont
            minimumHeight = (48 * density).toInt()
            cornerRadius = (14 * density).toInt()
            stateListAnimator = null
            elevation = 0f
            backgroundTintList = ColorStateList.valueOf(searchBg)
            setTextColor(textPrimary)
            strokeColor = ColorStateList.valueOf(dividerColor)
            strokeWidth = (1 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = pad8
            }
            setOnClickListener { sharePluginFile(plugin) }
        }
        actionsRow.addView(btnShare)
        root.addView(actionsRow)

        // Permissions section
        val tvPermsLabel = TextView(this).apply {
            text = getString(R.string.settings_plugins_inspector_perms)
            setTextColor(textPrimary)
            textSize = 13f
            typeface = mediumFont
            setPadding(0, pad16, 0, pad8)
        }
        root.addView(tvPermsLabel)

        val currentPerms = plugin.permissions.toMutableSet()
        for (perm in PluginPermission.ALL) {
            val permRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = (48 * density).toInt()
            }
            val tvPerm = TextView(this).apply {
                text = permissionDisplayName(perm)
                setTextColor(textPrimary)
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val sw = MaterialSwitch(this).apply {
                isChecked = currentPerms.contains(perm)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) currentPerms.add(perm) else currentPerms.remove(perm)
                    PluginManager.updatePluginPermissions(this@SettingsPluginsActivity, plugin.id, currentPerms)
                    plugin.permissions = currentPerms.toMutableSet()
                }
            }
            permRow.addView(tvPerm)
            permRow.addView(sw)
            root.addView(permRow)
        }

        PrimeBlurDialog.show(
            activity = this,
            title = plugin.effectiveTitle(),
            message = null,
            positiveText = getString(R.string.settings_close),
            negativeText = null,
            iconRes = R.drawable.ic_extension,
            customView = scroll
        )
    }

    private fun showReadOnlySourceDialog(plugin: PluginItem) {
        val density = resources.displayMetrics.density
        val pad12 = (12 * density).toInt()
        val textPrimary = ContextCompat.getColor(this, R.color.prime_text_primary)
        val searchBg = ContextCompat.getColor(this, R.color.prime_search_bg)
        val dividerColor = ContextCompat.getColor(this, R.color.prime_divider)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
        }
        val tvCode = TextView(this).apply {
            text = plugin.codeContent.ifBlank { getString(R.string.plugin_ai_section_empty).trim() }
            typeface = Typeface.MONOSPACE
            textSize = 12f
            setTextColor(textPrimary)
            setTextIsSelectable(true)
            setPadding(pad12, pad12, pad12, pad12)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * density
                setColor(searchBg)
                setStroke((1 * density).toInt(), dividerColor)
            }
        }
        scroll.addView(tvCode)

        PrimeBlurDialog.show(
            activity = this,
            title = plugin.name,
            message = getString(R.string.settings_plugins_source_readonly_title),
            positiveText = getString(R.string.settings_plugins_copy),
            negativeText = getString(R.string.settings_close),
            iconRes = R.drawable.ic_file,
            customView = scroll,
            onPositive = {
                val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(plugin.name, plugin.codeContent))
                PrimeNotification.show(this, getString(R.string.plugin_copied_format, plugin.name))
            }
        )
    }

    private fun sharePluginFile(plugin: PluginItem) {
        lifecycleScope.launch(Dispatchers.IO) {
            val file = PluginManager.exportPluginToCacheFile(this@SettingsPluginsActivity, plugin)
            withContext(Dispatchers.Main) {
                if (isFinishing || isDestroyed) return@withContext
                if (file == null || !file.exists()) {
                    PrimeNotification.show(this@SettingsPluginsActivity, getString(R.string.settings_plugins_import_error))
                    return@withContext
                }
                try {
                    val uri = FileProvider.getUriForFile(this@SettingsPluginsActivity, "${packageName}.fileprovider", file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "*/*"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivity(Intent.createChooser(intent, plugin.name))
                } catch (_: Exception) {
                    PrimeNotification.show(this@SettingsPluginsActivity, getString(R.string.settings_plugins_import_error))
                }
            }
        }
    }

    private fun formatInspectorConsole(plugin: PluginItem): String {
        val logs = PluginLogBuffer.getLogs(plugin.id)
        val parts = mutableListOf<String>()
        if (plugin.lastDurationMs > 0L) {
            parts.add("Последний запуск: ${plugin.lastDurationMs} ms")
        }
        if (plugin.lastError.isNotBlank()) {
            parts.add("ERROR: ${plugin.lastError}")
        } else if (plugin.lastOutput.isNotBlank()) {
            parts.add(plugin.lastOutput)
        }
        if (logs.isNotEmpty()) {
            parts.add("--- Logs ---")
            parts.addAll(logs.takeLast(12))
        }
        return if (parts.isEmpty()) getString(R.string.settings_plugins_result_empty)
        else parts.joinToString("\n")
    }

    private fun formatExecutionResultConsole(res: PluginExecutionResult, plugin: PluginItem): String {
        val parts = mutableListOf<String>()
        parts.add("Время: ${res.durationMs} ms")
        if (!res.success) {
            parts.add("ERROR: ${res.error}")
        } else {
            parts.add(res.output.ifBlank { getString(R.string.settings_plugins_result_empty) })
        }
        val logs = (res.logs + PluginLogBuffer.getLogs(plugin.id)).distinct().takeLast(12)
        if (logs.isNotEmpty()) {
            parts.add("--- Logs ---")
            parts.addAll(logs)
        }
        return parts.joinToString("\n")
    }

    private fun permissionDisplayName(perm: String): String = when (perm) {
        PluginPermission.UI -> "Интерфейс и диалоги (ui)"
        PluginPermission.NETWORK -> "Сеть и HTTP-запросы (network)"
        PluginPermission.CHATS_READ -> "Чтение чатов и сообщений (chats_read)"
        PluginPermission.CHATS_WRITE -> "Отправка сообщений (chats_write)"
        PluginPermission.FILES -> "Локальные файлы песочницы (files)"
        PluginPermission.DEVICE -> "Данные устройства и темы (device)"
        PluginPermission.SHELL -> "Shell-команды (shell)"
        else -> perm
    }
}
