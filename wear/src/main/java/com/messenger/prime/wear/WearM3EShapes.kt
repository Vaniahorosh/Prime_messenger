package com.messenger.prime.wear

import android.graphics.Matrix
import android.graphics.RectF
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/**
 * Compose Shape wrapper for androidx.graphics.shapes.RoundedPolygon,
 * matching the phone app's M3 Expressive avatar/badge geometry.
 */
class WearPolygonShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val androidPath = polygon.toPath()
        val bounds = RectF()
        androidPath.computeBounds(bounds, true)

        if (bounds.width() > 0f && bounds.height() > 0f) {
            val matrix = Matrix().apply {
                postTranslate(-bounds.left, -bounds.top)
                postScale(size.width / bounds.width(), size.height / bounds.height())
            }
            androidPath.transform(matrix)
        }

        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Curated Material 3 Expressive shapes for Prime Lite on Wear OS.
 */
object WearM3EShapes {
    val cookie6: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 6,
                innerRadius = 0.72f,
                rounding = CornerRounding(0.32f),
                innerRounding = CornerRounding(0.32f)
            )
        )
    }

    val cookie7: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 7,
                innerRadius = 0.74f,
                rounding = CornerRounding(0.30f),
                innerRounding = CornerRounding(0.30f)
            )
        )
    }

    val cookie9: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 9,
                innerRadius = 0.78f,
                rounding = CornerRounding(0.26f),
                innerRounding = CornerRounding(0.26f)
            )
        )
    }

    val clover4: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 4,
                innerRadius = 0.62f,
                rounding = CornerRounding(0.45f),
                innerRounding = CornerRounding(0.28f)
            )
        )
    }

    val sunny: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 8,
                innerRadius = 0.76f,
                rounding = CornerRounding(0.22f),
                innerRounding = CornerRounding(0.22f)
            )
        )
    }

    val softBurst: Shape by lazy {
        WearPolygonShape(
            RoundedPolygon.star(
                numVerticesPerRadius = 10,
                innerRadius = 0.80f,
                rounding = CornerRounding(0.24f),
                innerRounding = CornerRounding(0.24f)
            )
        )
    }

    val rotatingCycle: List<Shape> by lazy {
        listOf(cookie7, clover4, cookie6, sunny, cookie9, softBurst)
    }

    /**
     * Inverted droplet ("капля") shape that emerges cleanly under the watch clock.
     */
    val droplet: Shape by lazy {
        androidx.compose.foundation.shape.RoundedCornerShape(
            topStartPercent = 28,
            topEndPercent = 28,
            bottomStartPercent = 50,
            bottomEndPercent = 50
        )
    }
}
