package com.messenger.prime

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import java.util.Locale

internal enum class SettingsBackAction {
    CLOSE_PHOTO_MENU,
    DISMISS_SEARCH_KEYBOARD_ONLY,
    CLEAR_SEARCH_QUERY,
    NONE
}

internal fun resolveSettingsBackAction(
    isPhotoMenuOpen: Boolean,
    isImeVisible: Boolean,
    isSearchFocused: Boolean,
    activeSearchQuery: String
): SettingsBackAction {
    return when {
        isPhotoMenuOpen -> SettingsBackAction.CLOSE_PHOTO_MENU
        isImeVisible || isSearchFocused -> SettingsBackAction.DISMISS_SEARCH_KEYBOARD_ONLY
        activeSearchQuery.isNotBlank() -> SettingsBackAction.CLEAR_SEARCH_QUERY
        else -> SettingsBackAction.NONE
    }
}

object SettingsSearchRegistry {

    data class SettingsSearchEntry(
        val id: String,
        val activityClass: Class<out BaseSettingsDetailActivity>,
        val targetViewIdName: String,
        val fallbackViewIdName: String? = null,
        @StringRes val sectionTitleRes: Int,
        @StringRes val titleRes: Int,
        @StringRes val subtitleRes: Int,
        @DrawableRes val iconRes: Int,
        val keywords: List<String>
    )

    data class ResolvedSearchEntry(
        val entry: SettingsSearchEntry,
        val sectionTitle: String,
        val title: String,
        val subtitle: String,
        val normalizedSection: String,
        val normalizedTitle: String,
        val normalizedSubtitle: String,
        val normalizedKeywords: List<String>
    )

    val ENTRIES: List<SettingsSearchEntry> = listOf(
        // Account
        SettingsSearchEntry(
            id = "account_name",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "inputLayoutName",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_name_label,
            subtitleRes = R.string.settings_account_card_title,
            iconRes = R.drawable.ic_person,
            keywords = listOf("имя", "профиль", "отображаемое имя", "ник", "display name", "profile name")
        ),
        SettingsSearchEntry(
            id = "account_username",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "inputLayoutUsername",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_username_label,
            subtitleRes = R.string.settings_account_card_title,
            iconRes = R.drawable.ic_person,
            keywords = listOf("юзернейм", "никнейм", "логин", "username", "handle", "@")
        ),
        SettingsSearchEntry(
            id = "account_status",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "inputLayoutStatus",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_status_label,
            subtitleRes = R.string.settings_account_status_hint,
            iconRes = R.drawable.ic_person,
            keywords = listOf("о себе", "статус", "био", "описание", "bio", "status", "about me")
        ),
        SettingsSearchEntry(
            id = "account_email",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "inputLayoutEmail",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_email_label,
            subtitleRes = R.string.settings_account_card_title,
            iconRes = R.drawable.ic_person,
            keywords = listOf("почта", "email", "mail", "адрес", "электронная почта")
        ),
        SettingsSearchEntry(
            id = "account_password",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "inputLayoutPassword",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_password_label,
            subtitleRes = R.string.settings_account_card_title,
            iconRes = R.drawable.ic_lock_closed,
            keywords = listOf("пароль", "password", "безопасность", "вход", "security")
        ),
        SettingsSearchEntry(
            id = "account_avatar_frame",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "cardAccountAvatarFrame",
            fallbackViewIdName = "cardAccountForm",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_frame_title,
            subtitleRes = R.string.settings_account_frame_subtitle,
            iconRes = R.drawable.ic_star,
            keywords = listOf("рамка", "рамка аватара", "фигура", "m3e", "форма", "печенье", "цветок", "звезда", "контур", "avatar frame", "frame", "shape")
        ),
        SettingsSearchEntry(
            id = "account_profiles",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "cardAccountProfiles",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_profiles_title,
            subtitleRes = R.string.settings_account_profiles_subtitle,
            iconRes = R.drawable.ic_person,
            keywords = listOf("профили", "аккаунты", "переключить", "добавить профиль", "создать профиль", "profiles", "accounts", "switch")
        ),
        SettingsSearchEntry(
            id = "account_logout",
            activityClass = SettingsAccountActivity::class.java,
            targetViewIdName = "rowAccountLogout",
            fallbackViewIdName = "cardAccountSession",
            sectionTitleRes = R.string.settings_hub_account_title,
            titleRes = R.string.settings_account_logout_btn,
            subtitleRes = R.string.settings_account_session_subtitle,
            iconRes = R.drawable.ic_exit_to_app,
            keywords = listOf("выход", "выйти", "сессия", "аккаунт", "logout", "sign out", "exit")
        ),

        // Appearance
        SettingsSearchEntry(
            id = "appearance_theme",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardTheme",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_theme_title,
            subtitleRes = R.string.settings_search_theme_sub,
            iconRes = R.drawable.ic_tema,
            keywords = listOf("тема", "светлая", "темная", "системная", "тето", "зимняя", "ночная", "theme", "light", "dark", "system", "winter", "teto")
        ),
        SettingsSearchEntry(
            id = "appearance_winter_snow",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardWinterBanner",
            fallbackViewIdName = "cardTheme",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_winter_banner_title,
            subtitleRes = R.string.settings_winter_snow_title,
            iconRes = R.drawable.ic_winter_snow,
            keywords = listOf("зима", "снег", "снежинки", "сугробы", "ветер", "зимняя тема", "winter", "snow", "drifts")
        ),
        SettingsSearchEntry(
            id = "appearance_nav_style",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardNavStyleSection",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_nav_style_title,
            subtitleRes = R.string.settings_search_nav_style_sub,
            iconRes = R.drawable.ic_perspective,
            keywords = listOf("навигация", "островок", "нижняя панель", "панель", "кнопки", "вкладки", "ai", "navigation", "island", "bottom bar", "tabs")
        ),
        SettingsSearchEntry(
            id = "appearance_categories_notes",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardCategoriesAndNotes",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_categories_notes_title,
            subtitleRes = R.string.settings_search_categories_notes_sub,
            iconRes = R.drawable.ic_file,
            keywords = listOf("категории", "заметки", "папки", "чипы", "чаты", "categories", "notes", "chips", "folders")
        ),
        SettingsSearchEntry(
            id = "appearance_accent_color",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardColorAccent",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_accent_title,
            subtitleRes = R.string.settings_search_accent_sub,
            iconRes = R.drawable.ic_pipette,
            keywords = listOf("цвет", "акцент", "monet", "системный цвет", "спектр", "палитра", "color", "accent", "palette", "picker")
        ),
        SettingsSearchEntry(
            id = "appearance_blur_intensity",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardBlurIntensity",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_blur_title,
            subtitleRes = R.string.settings_blur_level_balanced,
            iconRes = R.drawable.ic_perspective,
            keywords = listOf("размытие", "стекло", "блюр", "прозрачность", "эффект", "blur", "glass", "transparency")
        ),
        SettingsSearchEntry(
            id = "appearance_lava_bg",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardLavaBg",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_lava_title,
            subtitleRes = R.string.settings_search_lava_sub,
            iconRes = R.drawable.ic_live_fon,
            keywords = listOf("живой фон", "лава", "анимация фона", "фигуры", "live background", "lava", "animated")
        ),
        SettingsSearchEntry(
            id = "appearance_avatar_frame_rotation",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardAvatarFrameRotation",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_appearance_frame_rotation_title,
            subtitleRes = R.string.settings_appearance_frame_rotation_sub,
            iconRes = R.drawable.ic_repeat,
            keywords = listOf(
                "рамка", "вращение", "кручение", "анимация рамки", "скорость", "скорость вращения",
                "аватар", "фигура", "frame", "rotation", "spin", "speed", "rotation speed", "animation"
            )
        ),
        SettingsSearchEntry(
            id = "appearance_disable_animations",
            activityClass = SettingsAppearanceActivity::class.java,
            targetViewIdName = "cardDisableAnimations",
            sectionTitleRes = R.string.settings_hub_appearance_title,
            titleRes = R.string.settings_search_disable_anims_title,
            subtitleRes = R.string.settings_search_disable_anims_sub,
            iconRes = R.drawable.ic_clock,
            keywords = listOf("отключить анимации", "анимации", "быстродействие", "слабые устройства", "animations", "disable", "performance", "motion")
        ),

        // Chat
        SettingsSearchEntry(
            id = "chat_wallpaper",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "cardWallpaperSection",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_wallpaper_title,
            subtitleRes = R.string.settings_search_wallpaper_sub,
            iconRes = R.drawable.ic_photo,
            keywords = listOf("обои", "фон чата", "узор", "картинка", "переписка", "wallpaper", "background", "pattern")
        ),
        SettingsSearchEntry(
            id = "chat_bubble_radius",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "sliderBubbleRadius",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_bubble_radius_title,
            subtitleRes = R.string.settings_search_bubble_radius_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("скругление сообщений", "пузырьки", "углы", "сообщения", "bubble", "corner radius", "messages")
        ),
        SettingsSearchEntry(
            id = "chat_bubble_style",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "chipGroupBubbleStyle",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_bubble_style_title,
            subtitleRes = R.string.settings_search_bubble_style_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("стиль пузырей", "стекло", "градиент", "контур", "классика", "прозрачность", "bubble style", "glass", "gradient", "outlined")
        ),
        SettingsSearchEntry(
            id = "chat_bubble_tails_grouping",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "layoutBubbleTailsAndGrouping",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_bubble_tails_title,
            subtitleRes = R.string.settings_search_bubble_tails_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("хвостики", "группировка", "склейка", "обводка", "контур", "tails", "grouping", "border")
        ),
        SettingsSearchEntry(
            id = "chat_bubble_text_size",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "layoutBubbleTypographyAndDensity",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_bubble_text_size_title,
            subtitleRes = R.string.settings_search_bubble_text_size_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("размер текста", "шрифт", "плотность", "отступы", "компактно", "просторно", "text size", "font", "density", "padding")
        ),
        SettingsSearchEntry(
            id = "chat_bubble_colors",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "layoutBubbleColorOptions",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_bubble_color_title,
            subtitleRes = R.string.settings_search_bubble_color_sub,
            iconRes = R.drawable.ic_pipette,
            keywords = listOf("цвет исходящих", "цвет сообщений", "фон входящих", "оттенок", "bubble color", "outgoing color", "incoming tint")
        ),
        SettingsSearchEntry(
            id = "chat_avatar_radius",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "sliderAvatarRadius",
            fallbackViewIdName = "cardChatBubblesAndAvatars",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_avatar_radius_title,
            subtitleRes = R.string.settings_search_avatar_radius_sub,
            iconRes = R.drawable.ic_person,
            keywords = listOf("скругление аватарки", "аватарки", "форма аватара", "круг", "avatar radius", "corner")
        ),
        SettingsSearchEntry(
            id = "chat_header_style",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "cardChatStyleSection",
            fallbackViewIdName = "cardChatUiAndGestures",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_chat_header_title,
            subtitleRes = R.string.settings_search_chat_header_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("верхняя панель", "шапка чата", "блок", "header style", "top bar")
        ),
        SettingsSearchEntry(
            id = "chat_partner_info_gesture",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "cardPartnerInfoOpenModeSection",
            fallbackViewIdName = "cardChatUiAndGestures",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_chat_partner_info_open_title,
            subtitleRes = R.string.settings_chat_partner_info_prompt_sub,
            iconRes = R.drawable.ic_person,
            keywords = listOf("собеседник", "профиль собеседника", "жест", "свайп", "перетягивание", "partner info", "swipe", "pull")
        ),
        SettingsSearchEntry(
            id = "chat_m3e_buttons",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "rowM3EShapesChat",
            fallbackViewIdName = "cardChatUiAndGestures",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_m3e_chat_buttons_title,
            subtitleRes = R.string.settings_search_m3e_chat_buttons_sub,
            iconRes = R.drawable.ic_star,
            keywords = listOf("кнопки m3e", "формы кнопок", "отправка", "медиа", "назад", "chat buttons", "shapes")
        ),
        SettingsSearchEntry(
            id = "chat_media_pip",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "rowMediaPip",
            fallbackViewIdName = "cardChatUiAndGestures",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_chat_media_pip_title,
            subtitleRes = R.string.settings_chat_media_pip_sub,
            iconRes = R.drawable.ic_video,
            keywords = listOf("мини-плеер", "мини проигрыватель", "картинка в картинке", "pip", "mini player", "видео", "окно", "фон")
        ),
        SettingsSearchEntry(
            id = "chat_blocks_radius",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "sliderBottomBarRadius",
            fallbackViewIdName = "cardChatUiAndGestures",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_chat_blocks_radius_title,
            subtitleRes = R.string.settings_search_chat_blocks_radius_sub,
            iconRes = R.drawable.ic_nav_chats,
            keywords = listOf("скругление блоков", "строка ввода", "панель ввода", "composer", "input radius")
        ),
        SettingsSearchEntry(
            id = "chat_video_notes",
            activityClass = SettingsChatActivity::class.java,
            targetViewIdName = "cardVideoNotesSection",
            sectionTitleRes = R.string.settings_hub_chat_title,
            titleRes = R.string.settings_search_video_notes_title,
            subtitleRes = R.string.settings_search_video_notes_sub,
            iconRes = R.drawable.ic_camera,
            keywords = listOf("видеокружки", "кружочки", "кружки", "камера", "fps", "качество", "стабилизация", "camerax", "camera2", "video notes", "camera")
        ),

        // Browser
        SettingsSearchEntry(
            id = "browser_internal",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "rowUseInternalBrowser",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_in_app_title,
            subtitleRes = R.string.settings_browser_in_app_short_desc,
            iconRes = R.drawable.ic_globe,
            keywords = listOf("встроенный браузер", "браузер", "ссылки", "внешний", "browser", "links", "in-app")
        ),
        SettingsSearchEntry(
            id = "browser_search_engine",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "rowSearchEngine",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_engine_title,
            subtitleRes = R.string.settings_browser_card_subtitle,
            iconRes = R.drawable.ic_search,
            keywords = listOf("поисковик", "поисковая система", "google", "яндекс", "duckduckgo", "bing", "search engine", "yandex")
        ),
        SettingsSearchEntry(
            id = "browser_js",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "rowBrowserJs",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_js_title,
            subtitleRes = R.string.settings_browser_js_desc,
            iconRes = R.drawable.ic_format_code,
            keywords = listOf("javascript", "js", "скрипты", "браузер", "scripts")
        ),
        SettingsSearchEntry(
            id = "browser_cookies",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "rowBrowserCookies",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_cookies_title,
            subtitleRes = R.string.settings_browser_cookies_desc,
            iconRes = R.drawable.ic_globe,
            keywords = listOf("куки", "cookies", "кэш браузера", "авторизация", "сайты")
        ),
        SettingsSearchEntry(
            id = "browser_desktop",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "rowBrowserDesktopMode",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_desktop_title,
            subtitleRes = R.string.settings_browser_desktop_short_desc,
            iconRes = R.drawable.ic_desktop,
            keywords = listOf("версия для пк", "пк", "десктоп", "desktop site", "computer")
        ),
        SettingsSearchEntry(
            id = "browser_clear_cache",
            activityClass = SettingsBrowserActivity::class.java,
            targetViewIdName = "cardBrowserClearCache",
            sectionTitleRes = R.string.settings_hub_browser_title,
            titleRes = R.string.settings_browser_clear_cache_row_title,
            subtitleRes = R.string.settings_browser_clear_cache_row_desc,
            iconRes = R.drawable.ic_trash,
            keywords = listOf("очистить кэш браузера", "удалить куки", "история браузера", "clear browser cache")
        ),

        // Storage
        SettingsSearchEntry(
            id = "storage_cache",
            activityClass = SettingsStorageActivity::class.java,
            targetViewIdName = "cardStorage",
            sectionTitleRes = R.string.settings_hub_storage_title,
            titleRes = R.string.settings_hub_storage_title,
            subtitleRes = R.string.settings_hub_storage_default_sub,
            iconRes = R.drawable.ic_file,
            keywords = listOf("память", "данные", "кэш", "очистка", "место", "фото", "видео", "аудио", "gif", "документы", "аватары", "storage", "cache", "clear", "files")
        ),

        // Plugins
        SettingsSearchEntry(
            id = "plugins_import",
            activityClass = SettingsPluginsActivity::class.java,
            targetViewIdName = "cardImportPlugin",
            sectionTitleRes = R.string.settings_hub_plugins_title,
            titleRes = R.string.settings_plugins_import_card_title,
            subtitleRes = R.string.settings_plugins_import_card_sub,
            iconRes = R.drawable.ic_add,
            keywords = listOf("добавить плагин", "импорт", "расширение", "буфер", "файл", "import plugin", "add extension")
        ),
        SettingsSearchEntry(
            id = "plugins_list",
            activityClass = SettingsPluginsActivity::class.java,
            targetViewIdName = "cardPlugins",
            sectionTitleRes = R.string.settings_hub_plugins_title,
            titleRes = R.string.settings_plugins_card_title,
            subtitleRes = R.string.settings_plugins_card_sub,
            iconRes = R.drawable.ic_extension,
            keywords = listOf("плагины", "расширения", "команды", "скрипты", "js", "lua", "python", "plugins", "scripts", "commands")
        ),

        // Language
        SettingsSearchEntry(
            id = "language_app",
            activityClass = SettingsLanguageActivity::class.java,
            targetViewIdName = "cardLangSystem",
            sectionTitleRes = R.string.settings_hub_language_title,
            titleRes = R.string.settings_language_title,
            subtitleRes = R.string.settings_language_section_header,
            iconRes = R.drawable.ic_language,
            keywords = listOf("язык", "русский", "английский", "системный", "перевод", "локализация", "language", "russian", "english", "locale")
        ),

        // About
        SettingsSearchEntry(
            id = "about_updates",
            activityClass = SettingsAboutActivity::class.java,
            targetViewIdName = "cardCheckUpdate",
            sectionTitleRes = R.string.settings_hub_about_title,
            titleRes = R.string.settings_about_update_title,
            subtitleRes = R.string.settings_about_update_action_sub,
            iconRes = R.drawable.ic_download,
            keywords = listOf("обновление", "обновления", "версия", "проверить", "апдейт", "apk", "update", "version", "check updates")
        ),
        SettingsSearchEntry(
            id = "about_github",
            activityClass = SettingsAboutActivity::class.java,
            targetViewIdName = "cardGithub",
            sectionTitleRes = R.string.settings_hub_about_title,
            titleRes = R.string.settings_about_github_title,
            subtitleRes = R.string.settings_about_github_desc,
            iconRes = R.drawable.ic_github_logo,
            keywords = listOf("github", "гитхаб", "исходный код", "репозиторий", "source code")
        ),
        SettingsSearchEntry(
            id = "about_thanks",
            activityClass = SettingsAboutActivity::class.java,
            targetViewIdName = "cardThanks",
            sectionTitleRes = R.string.settings_hub_about_title,
            titleRes = R.string.settings_about_thanks_title,
            subtitleRes = R.string.settings_about_other_credits_title,
            iconRes = R.drawable.ic_prime_logo_vector,
            keywords = listOf("благодарности", "разработчики", "авторы", "о приложении", "информация", "credits", "about", "developers")
        )
    )

    @JvmStatic
    fun resolveEntries(context: Context): List<ResolvedSearchEntry> {
        return ENTRIES.map { entry ->
            val section = context.getString(entry.sectionTitleRes)
            val title = context.getString(entry.titleRes)
            val subtitle = context.getString(entry.subtitleRes)
            ResolvedSearchEntry(
                entry = entry,
                sectionTitle = section,
                title = title,
                subtitle = subtitle,
                normalizedSection = normalizeQuery(section),
                normalizedTitle = normalizeQuery(title),
                normalizedSubtitle = normalizeQuery(subtitle),
                normalizedKeywords = entry.keywords.map(::normalizeQuery)
            )
        }
    }

    @JvmStatic
    fun normalizeQuery(input: String): String {
        return input.trim()
            .lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace(Regex("\\s+"), " ")
    }

    @JvmStatic
    fun filterEntries(
        resolved: List<ResolvedSearchEntry>,
        rawQuery: String
    ): List<ResolvedSearchEntry> {
        val normalized = normalizeQuery(rawQuery)
        if (normalized.isEmpty()) return emptyList()

        val tokens = normalized.split(' ').filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        val scored = ArrayList<Pair<ResolvedSearchEntry, Int>>()
        for (item in resolved) {
            var totalScore = 0
            var allMatched = true
            for (token in tokens) {
                val tokenScore = scoreToken(item, token)
                if (tokenScore <= 0) {
                    allMatched = false
                    break
                }
                totalScore += tokenScore
            }
            if (allMatched) {
                if (item.normalizedTitle.startsWith(normalized)) {
                    totalScore += 50
                } else if (item.normalizedTitle.contains(normalized)) {
                    totalScore += 25
                }
                scored.add(item to totalScore)
            }
        }

        return scored
            .sortedWith(
                compareByDescending<Pair<ResolvedSearchEntry, Int>> { it.second }
                    .thenBy { it.first.title.lowercase(Locale.ROOT) }
            )
            .map { it.first }
    }

    private fun scoreToken(item: ResolvedSearchEntry, token: String): Int {
        return when {
            item.normalizedTitle.startsWith(token) -> 120
            item.normalizedTitle.contains(" $token") -> 105
            item.normalizedTitle.contains(token) -> 90
            item.normalizedKeywords.any { it == token } -> 80
            item.normalizedKeywords.any { it.startsWith(token) } -> 70
            item.normalizedKeywords.any { it.contains(token) } -> 55
            item.normalizedSubtitle.contains(token) -> 40
            item.normalizedSection.contains(token) -> 25
            else -> 0
        }
    }
}
