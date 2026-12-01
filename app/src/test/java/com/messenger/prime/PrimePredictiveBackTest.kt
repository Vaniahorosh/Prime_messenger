package com.messenger.prime

import com.messenger.prime.PrimePredictiveBack.SwipeCloseStrategy
import org.junit.Assert.assertEquals
import org.junit.Test

class PrimePredictiveBackTest {

    @Test
    fun resolveSwipeCloseStrategy_disabledAnimations_returnsNoneDisabled() {
        val strategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = true,
            isEmbedded = false,
            isTabletOrMultiPane = false,
            isFloatingModal = false,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = true
        )
        assertEquals(SwipeCloseStrategy.NONE_DISABLED, strategy)
    }

    @Test
    fun resolveSwipeCloseStrategy_floatingModalOrBottomSheet_returnsSystemOrModal() {
        val modalStrategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = false,
            isTabletOrMultiPane = true,
            isFloatingModal = true,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = true
        )
        assertEquals(SwipeCloseStrategy.SYSTEM_OR_MODAL, modalStrategy)

        val sheetStrategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = false,
            isTabletOrMultiPane = false,
            isFloatingModal = false,
            isBottomSheetOrDialog = true,
            canUseTranslucentOverlay = true
        )
        assertEquals(SwipeCloseStrategy.SYSTEM_OR_MODAL, sheetStrategy)
    }

    @Test
    fun resolveSwipeCloseStrategy_embeddedSplit_returnsEmbeddedSplit() {
        val strategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = true,
            isTabletOrMultiPane = true,
            isFloatingModal = false,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = false
        )
        assertEquals(SwipeCloseStrategy.EMBEDDED_SPLIT, strategy)
    }

    @Test
    fun resolveSwipeCloseStrategy_taskRootOrMissingPrevious_returnsRootOrNoPrevious() {
        assertEquals(
            SwipeCloseStrategy.ROOT_OR_NO_PREVIOUS,
            PrimePredictiveBack.resolveSwipeCloseStrategy(
                isTaskRoot = true,
                hasPreviousActivity = true,
                areAnimationsDisabled = false,
                isEmbedded = false,
                isTabletOrMultiPane = false,
                isFloatingModal = false,
                isBottomSheetOrDialog = false,
                canUseTranslucentOverlay = true
            )
        )
        assertEquals(
            SwipeCloseStrategy.ROOT_OR_NO_PREVIOUS,
            PrimePredictiveBack.resolveSwipeCloseStrategy(
                isTaskRoot = false,
                hasPreviousActivity = false,
                areAnimationsDisabled = false,
                isEmbedded = false,
                isTabletOrMultiPane = false,
                isFloatingModal = false,
                isBottomSheetOrDialog = false,
                canUseTranslucentOverlay = true
            )
        )
    }

    @Test
    fun resolveSwipeCloseStrategy_tabletOrNonTranslucentFallback_returnsXmlSideClose() {
        val tabletStrategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = false,
            isTabletOrMultiPane = true,
            isFloatingModal = false,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = true
        )
        assertEquals(SwipeCloseStrategy.XML_SIDE_CLOSE, tabletStrategy)

        val legacyApiStrategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = false,
            isTabletOrMultiPane = false,
            isFloatingModal = false,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = false
        )
        assertEquals(SwipeCloseStrategy.XML_SIDE_CLOSE, legacyApiStrategy)
    }

    @Test
    fun resolveSwipeCloseStrategy_singlePanePhoneWithTranslucent_returnsTranslucentSwipe() {
        val strategy = PrimePredictiveBack.resolveSwipeCloseStrategy(
            isTaskRoot = false,
            hasPreviousActivity = true,
            areAnimationsDisabled = false,
            isEmbedded = false,
            isTabletOrMultiPane = false,
            isFloatingModal = false,
            isBottomSheetOrDialog = false,
            canUseTranslucentOverlay = true
        )
        assertEquals(SwipeCloseStrategy.TRANSLUCENT_SWIPE, strategy)
    }
}
