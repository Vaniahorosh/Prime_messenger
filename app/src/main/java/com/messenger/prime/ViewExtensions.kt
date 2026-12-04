package com.messenger.prime

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Расширение для анимации "дрожания" вьюхи и тактильной отдачи.
 * Используется при ошибках ввода.
 */
fun View.shake() {
    // Тактильный отклик (вибрация ошибки)
    if (Build.VERSION.SDK_INT >= 30) {
        this.performHapticFeedback(HapticFeedbackConstants.REJECT)
    } else {
        @Suppress("DEPRECATION")
        this.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    // Анимация дрожания по горизонтали
    val shake = ObjectAnimator.ofPropertyValuesHolder(
        this,
        PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, 25f, -25f, 20f, -20f, 15f, -15f, 10f, -10f, 0f)
    )
    shake.duration = 500
    shake.start()
}
