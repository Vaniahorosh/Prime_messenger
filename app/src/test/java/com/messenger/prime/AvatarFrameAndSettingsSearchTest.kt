package com.messenger.prime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarFrameAndSettingsSearchTest {

    private fun fakeResolvedEntries(): List<SettingsSearchRegistry.ResolvedSearchEntry> {
        val fakeLabels = mapOf(
            "account_name" to Triple("Аккаунт", "Имя", "Профиль"),
            "account_username" to Triple("Аккаунт", "Юзернейм", "Профиль"),
            "account_status" to Triple("Аккаунт", "О себе", "Статус профиля"),
            "account_email" to Triple("Аккаунт", "Электронная почта", "Профиль"),
            "account_password" to Triple("Аккаунт", "Пароль", "Профиль"),
            "account_avatar_frame" to Triple("Аккаунт", "Рамка аватара", "Фигура M3E вокруг фото"),
            "account_profiles" to Triple("Аккаунт", "Профили на устройстве", "Смена и добавление профилей"),
            "account_logout" to Triple("Аккаунт", "Выйти из аккаунта", "Завершение сессии"),
            "appearance_theme" to Triple("Оформление", "Тема приложения", "Системная, светлая, тёмная, Тето и зимняя"),
            "appearance_winter_snow" to Triple("Оформление", "Зимняя тема", "Падающий снег"),
            "appearance_nav_style" to Triple("Оформление", "Стиль навигации", "Верхний островок или нижняя панель"),
            "appearance_categories_notes" to Triple("Оформление", "Категории и Заметки", "Панель категорий чатов"),
            "appearance_accent_color" to Triple("Оформление", "Цветовой акцент", "Пресеты, системный Monet и спектр"),
            "appearance_blur_intensity" to Triple("Оформление", "Интенсивность стекла", "Сбалансированное размытие"),
            "appearance_lava_bg" to Triple("Оформление", "Живой фон", "Анимированные фигуры на фоне"),
            "appearance_avatar_frame_rotation" to Triple("Оформление", "Анимация рамки аватара", "Плавное вращение фигуры M3E вокруг фото"),
            "appearance_disable_animations" to Triple("Оформление", "Отключение анимаций", "Упрощение эффектов"),
            "chat_wallpaper" to Triple("Чаты", "Обои в чате", "Фон переписок"),
            "chat_bubble_radius" to Triple("Чаты", "Скругление сообщений", "Углы пузырьков"),
            "chat_bubble_style" to Triple("Чаты", "Стиль пузырей", "Классика, стекло, градиент или контур"),
            "chat_bubble_tails_grouping" to Triple("Чаты", "Хвостики и группировка", "Режим хвостиков, склейка подряд и обводка"),
            "chat_bubble_text_size" to Triple("Чаты", "Размер текста сообщений", "Кегль текста и плотность отступов в пузырях"),
            "chat_bubble_colors" to Triple("Чаты", "Цвет исходящих и входящих пузырей", "Оттенок исходящих и тон входящих сообщений"),
            "chat_avatar_radius" to Triple("Чаты", "Скругление аватарки", "Форма миниатюр"),
            "chat_header_style" to Triple("Чаты", "Стиль верхней панели чата", "Островок шапки"),
            "chat_partner_info_gesture" to Triple("Чаты", "Профиль собеседника", "Жест перехода"),
            "chat_m3e_buttons" to Triple("Чаты", "M3E формы кнопок в чате", "Фигуры кнопок"),
            "chat_media_pip" to Triple("Чаты", "Мини-проигрыватель видео", "Продолжать воспроизведение в маленьком окне при выходе из приложения"),
            "chat_blocks_radius" to Triple("Чаты", "Скругление блоков в чате", "Радиус строки ввода"),
            "chat_video_notes" to Triple("Чаты", "Видеокружки и камера", "Форма M3E и качество"),
            "browser_internal" to Triple("Браузер", "Встроенный браузер", "Открывать ссылки в Prime"),
            "browser_search_engine" to Triple("Браузер", "Поисковая система", "Выбор поисковика"),
            "browser_js" to Triple("Браузер", "JavaScript", "Выполнение скриптов"),
            "browser_cookies" to Triple("Браузер", "Файлы Cookie", "Сохранять вход"),
            "browser_desktop" to Triple("Браузер", "Версия для ПК", "Режим рабочего стола"),
            "browser_clear_cache" to Triple("Браузер", "Очистить кэш браузера", "Удалить данные сайтов"),
            "storage_cache" to Triple("Данные и память", "Данные и память", "Память и кэш"),
            "plugins_import" to Triple("Плагины", "Добавить плагин", "Импорт из файла"),
            "plugins_list" to Triple("Плагины", "Установленные плагины", "Расширения и команды"),
            "language_app" to Triple("Язык", "Язык", "Выбор языка интерфейса"),
            "about_updates" to Triple("О приложении", "Обновления", "Проверка новой версии"),
            "about_github" to Triple("О приложении", "GitHub", "Исходный код"),
            "about_thanks" to Triple("О приложении", "Благодарности", "Авторы и контрибьюторы")
        )

        return SettingsSearchRegistry.ENTRIES.map { entry ->
            val (section, title, sub) = fakeLabels.getValue(entry.id)
            SettingsSearchRegistry.ResolvedSearchEntry(
                entry = entry,
                sectionTitle = section,
                title = title,
                subtitle = sub,
                normalizedSection = SettingsSearchRegistry.normalizeQuery(section),
                normalizedTitle = SettingsSearchRegistry.normalizeQuery(title),
                normalizedSubtitle = SettingsSearchRegistry.normalizeQuery(sub),
                normalizedKeywords = entry.keywords.map(SettingsSearchRegistry::normalizeQuery)
            )
        }
    }

    @Test
    fun avatarFrameOptions_defaultIsFirstAndReasonablyBounded() {
        val frames = AvatarFrameHelper.AVAILABLE_FRAMES
        assertTrue(frames.size in 8..18)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, frames.first().key)
        assertNull(frames.first().polygonProvider)
        assertEquals(frames.map { it.key }.distinct().size, frames.size)
        assertTrue(frames.none { it.key == "circle" || it.key == "triangle" || it.key == "boom" })
    }

    @Test
    fun resolveOption_fallsBackToDefaultForUnknownOrBlankKey() {
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, AvatarFrameHelper.resolveOption(null).key)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, AvatarFrameHelper.resolveOption("").key)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, AvatarFrameHelper.resolveOption("non_existent_shape").key)
        assertEquals("cookie6Sided", AvatarFrameHelper.resolveOption(" cookie6Sided ").key)
    }

    @Test
    fun searchRegistry_entriesHaveUniqueIdsAndValidTargets() {
        val entries = SettingsSearchRegistry.ENTRIES
        assertTrue(entries.isNotEmpty())
        assertEquals(entries.map { it.id }.distinct().size, entries.size)
        assertTrue(entries.all { it.targetViewIdName.isNotBlank() && it.keywords.isNotEmpty() })
    }

    @Test
    fun rotationSpeed_normalizesAndComputesExpectedDurationAndLabels() {
        assertEquals(50, AvatarFrameHelper.normalizeRotationSpeedPercent(10))
        assertEquals(300, AvatarFrameHelper.normalizeRotationSpeedPercent(999))
        assertEquals(100, AvatarFrameHelper.normalizeRotationSpeedPercent(105))
        assertEquals(125, AvatarFrameHelper.normalizeRotationSpeedPercent(120))

        assertEquals(22000L, AvatarFrameHelper.computeRotationDurationMs(100))
        assertEquals(11000L, AvatarFrameHelper.computeRotationDurationMs(200))
        assertEquals(44000L, AvatarFrameHelper.computeRotationDurationMs(50))

        assertEquals("0.5", AvatarFrameHelper.formatRotationSpeedLabel(50))
        assertEquals("0.75", AvatarFrameHelper.formatRotationSpeedLabel(75))
        assertEquals("1.0", AvatarFrameHelper.formatRotationSpeedLabel(100))
        assertEquals("1.5", AvatarFrameHelper.formatRotationSpeedLabel(150))
        assertEquals("3.0", AvatarFrameHelper.formatRotationSpeedLabel(300))
    }

    @Test
    fun filterEntries_matchesFrameRotationAndAccountFrameDirectly() {
        val resolved = fakeResolvedEntries()

        val frameResults = SettingsSearchRegistry.filterEntries(resolved, "рамка")
        assertTrue(frameResults.any { it.entry.id == "account_avatar_frame" })
        assertTrue(frameResults.any { it.entry.id == "appearance_avatar_frame_rotation" })

        val rotationResults = SettingsSearchRegistry.filterEntries(resolved, "вращение рамка")
        assertEquals("appearance_avatar_frame_rotation", rotationResults.first().entry.id)

        val speedResults = SettingsSearchRegistry.filterEntries(resolved, "скорость рамки")
        assertEquals("appearance_avatar_frame_rotation", speedResults.first().entry.id)
    }

    @Test
    fun filterEntries_normalizesYoAndCaseAndMultiWordQueries() {
        val resolved = fakeResolvedEntries()

        val darkTheme = SettingsSearchRegistry.filterEntries(resolved, "ТЁМНАЯ")
        assertEquals("appearance_theme", darkTheme.first().entry.id)

        val videoNotes = SettingsSearchRegistry.filterEntries(resolved, "видеокружки")
        assertEquals("chat_video_notes", videoNotes.first().entry.id)

        val pipResults = SettingsSearchRegistry.filterEntries(resolved, "мини-плеер")
        assertEquals("chat_media_pip", pipResults.first().entry.id)

        val bubbleGlass = SettingsSearchRegistry.filterEntries(resolved, "стекло")
        assertTrue(bubbleGlass.any { it.entry.id == "chat_bubble_style" })

        val bubbleTails = SettingsSearchRegistry.filterEntries(resolved, "хвостики")
        assertEquals("chat_bubble_tails_grouping", bubbleTails.first().entry.id)

        assertTrue(SettingsSearchRegistry.filterEntries(resolved, "   ").isEmpty())
        assertTrue(SettingsSearchRegistry.filterEntries(resolved, "несуществующий_запрос_xyz").isEmpty())
    }

    @Test
    fun parseProfilePayload_extractsAvatarFrameFromHandshakeAndProfileUpdate() {
        val withCookie = AccountManager.parseProfilePayload(
            "HANDSHAKE:name=Alice;login=alice_1;avatar_frame=cookie6Sided;presence=ONLINE"
        )
        assertTrue(withCookie.hasAvatarFrameField)
        assertEquals("cookie6Sided", withCookie.avatarFrame)
        assertEquals("Alice", withCookie.name)
        assertEquals("alice_1", withCookie.login)

        val ackDefault = AccountManager.parseProfilePayload(
            "HANDSHAKE_ACK:name=Bob;avatar_frame=default;presence=ONLINE"
        )
        assertTrue(ackDefault.hasAvatarFrameField)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, ackDefault.avatarFrame)

        val unknownFrame = AccountManager.parseProfilePayload(
            "HANDSHAKE:name=Bob;avatar_frame=unknown_shape_xyz"
        )
        assertTrue(unknownFrame.hasAvatarFrameField)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, unknownFrame.avatarFrame)

        val frameOnlyUpdate = AccountManager.parseProfilePayload("avatar_frame=sunny")
        assertTrue(frameOnlyUpdate.hasAvatarFrameField)
        assertEquals("sunny", frameOnlyUpdate.avatarFrame)

        val legacyPayload = AccountManager.parseProfilePayload("HANDSHAKE:name=Legacy;presence=ONLINE")
        assertFalse(legacyPayload.hasAvatarFrameField)
        assertEquals(AvatarFrameHelper.DEFAULT_FRAME_KEY, legacyPayload.avatarFrame)
    }

    @Test
    fun resolveSettingsBackAction_hidesKeyboardWithoutClearingQueryWhenImeOrFocusActive() {
        assertEquals(
            SettingsBackAction.DISMISS_SEARCH_KEYBOARD_ONLY,
            resolveSettingsBackAction(
                isPhotoMenuOpen = false,
                isImeVisible = true,
                isSearchFocused = true,
                activeSearchQuery = "тема"
            )
        )
        assertEquals(
            SettingsBackAction.DISMISS_SEARCH_KEYBOARD_ONLY,
            resolveSettingsBackAction(
                isPhotoMenuOpen = false,
                isImeVisible = false,
                isSearchFocused = true,
                activeSearchQuery = "тема"
            )
        )
        assertEquals(
            SettingsBackAction.CLEAR_SEARCH_QUERY,
            resolveSettingsBackAction(
                isPhotoMenuOpen = false,
                isImeVisible = false,
                isSearchFocused = false,
                activeSearchQuery = "тема"
            )
        )
        assertEquals(
            SettingsBackAction.CLOSE_PHOTO_MENU,
            resolveSettingsBackAction(
                isPhotoMenuOpen = true,
                isImeVisible = true,
                isSearchFocused = true,
                activeSearchQuery = "тема"
            )
        )
    }
}
