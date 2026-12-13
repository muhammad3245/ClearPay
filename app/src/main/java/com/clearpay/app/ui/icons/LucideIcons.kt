package com.clearpay.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lucide-style SVG vector icons (24x24 viewport, 1.5px stroke, rounded caps/joins).
 * Strictly no emoji or icon fonts anywhere in the UI.
 */
object LucideIcons {
    private val strokeBrush = SolidColor(Color.Black)

    private fun lucide(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()

    private fun ImageVector.Builder.strokePath(pathBlock: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit) {
        path(
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = pathBlock
        )
    }

    val Home: ImageVector by lazy {
        lucide("home") {
            strokePath {
                moveTo(3f, 9f)
                lineTo(12f, 2f)
                lineTo(21f, 9f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                close()
            }
            strokePath {
                moveTo(9f, 22f)
                verticalLineTo(12f)
                horizontalLineTo(15f)
                verticalLineTo(22f)
            }
        }
    }

    val Calendar: ImageVector by lazy {
        lucide("calendar") {
            strokePath {
                moveTo(5f, 4f)
                horizontalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 21f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 19f, 22f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 20f)
                verticalLineTo(6f)
                arcTo(2f, 2f, 0f, false, true, 5f, 4f)
                close()
                moveTo(16f, 2f)
                verticalLineTo(6f)
                moveTo(8f, 2f)
                verticalLineTo(6f)
                moveTo(3f, 10f)
                horizontalLineTo(21f)
            }
        }
    }

    val Activity: ImageVector by lazy {
        lucide("activity") {
            strokePath {
                moveTo(22f, 12f)
                horizontalLineTo(18f)
                lineTo(15f, 21f)
                lineTo(9f, 3f)
                lineTo(6f, 12f)
                horizontalLineTo(2f)
            }
        }
    }

    val PieChart: ImageVector by lazy {
        lucide("pie_chart") {
            strokePath {
                moveTo(21.21f, 15.89f)
                arcTo(10f, 10f, 0f, true, true, 8f, 2.83f)
            }
            strokePath {
                moveTo(22f, 12f)
                arcTo(10f, 10f, 0f, false, false, 12f, 2f)
                verticalLineTo(12f)
                close()
            }
        }
    }

    val Target: ImageVector by lazy {
        lucide("target") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
            }
            strokePath {
                moveTo(12f, 18f)
                arcTo(6f, 6f, 0f, true, false, 12f, 6f)
                arcTo(6f, 6f, 0f, true, false, 12f, 18f)
            }
            strokePath {
                moveTo(12f, 14f)
                arcTo(2f, 2f, 0f, true, false, 12f, 10f)
                arcTo(2f, 2f, 0f, true, false, 12f, 14f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        lucide("settings") {
            strokePath {
                moveTo(12f, 15f)
                arcTo(3f, 3f, 0f, true, false, 12f, 9f)
                arcTo(3f, 3f, 0f, true, false, 12f, 15f)
            }
            strokePath {
                moveTo(19.4f, 15f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.73f, 16.82f)
                lineTo(19.79f, 16.88f)
                arcTo(2f, 2f, 0f, true, true, 16.96f, 19.71f)
                lineTo(16.9f, 19.65f)
                arcTo(1.65f, 1.65f, 0f, false, false, 15.08f, 19.32f)
                arcTo(1.65f, 1.65f, 0f, false, false, 14f, 20.84f)
                verticalLineTo(21f)
                arcTo(2f, 2f, 0f, true, true, 10f, 21f)
                verticalLineTo(20.91f)
                arcTo(1.65f, 1.65f, 0f, false, false, 8.92f, 19.4f)
                arcTo(1.65f, 1.65f, 0f, false, false, 7.1f, 19.73f)
                lineTo(7.04f, 19.79f)
                arcTo(2f, 2f, 0f, true, true, 4.21f, 16.96f)
                lineTo(4.27f, 16.9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.6f, 15.08f)
                arcTo(1.65f, 1.65f, 0f, false, false, 3.09f, 14f)
                horizontalLineTo(3f)
                arcTo(2f, 2f, 0f, true, true, 3f, 10f)
                horizontalLineTo(3.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.6f, 8.92f)
                arcTo(1.65f, 1.65f, 0f, false, false, 4.27f, 7.1f)
                lineTo(4.21f, 7.04f)
                arcTo(2f, 2f, 0f, true, true, 7.04f, 4.21f)
                lineTo(7.1f, 4.27f)
                arcTo(1.65f, 1.65f, 0f, false, false, 8.92f, 4.6f)
                horizontalLineTo(9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 10f, 3.09f)
                verticalLineTo(3f)
                arcTo(2f, 2f, 0f, true, true, 14f, 3f)
                verticalLineTo(3.09f)
                arcTo(1.65f, 1.65f, 0f, false, false, 15.08f, 4.6f)
                arcTo(1.65f, 1.65f, 0f, false, false, 16.9f, 4.27f)
                lineTo(16.96f, 4.21f)
                arcTo(2f, 2f, 0f, true, true, 19.79f, 7.04f)
                lineTo(19.73f, 7.1f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.4f, 8.92f)
                verticalLineTo(9f)
                arcTo(1.65f, 1.65f, 0f, false, false, 20.91f, 10f)
                horizontalLineTo(21f)
                arcTo(2f, 2f, 0f, true, true, 21f, 14f)
                horizontalLineTo(20.91f)
                arcTo(1.65f, 1.65f, 0f, false, false, 19.4f, 15f)
                close()
            }
        }
    }

    val Plus: ImageVector by lazy {
        lucide("plus") {
            strokePath {
                moveTo(12f, 5f)
                verticalLineTo(19f)
                moveTo(5f, 12f)
                horizontalLineTo(19f)
            }
        }
    }

    val Check: ImageVector by lazy {
        lucide("check") {
            strokePath {
                moveTo(20f, 6f)
                lineTo(9f, 17f)
                lineTo(4f, 12f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        lucide("chevron_right") {
            strokePath {
                moveTo(9f, 18f)
                lineTo(15f, 12f)
                lineTo(9f, 6f)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        lucide("chevron_left") {
            strokePath {
                moveTo(15f, 18f)
                lineTo(9f, 12f)
                lineTo(15f, 6f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        lucide("chevron_down") {
            strokePath {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Search: ImageVector by lazy {
        lucide("search") {
            strokePath {
                moveTo(11f, 19f)
                arcTo(8f, 8f, 0f, true, false, 11f, 3f)
                arcTo(8f, 8f, 0f, true, false, 11f, 19f)
                moveTo(21f, 21f)
                lineTo(16.65f, 16.65f)
            }
        }
    }

    val Bell: ImageVector by lazy {
        lucide("bell") {
            strokePath {
                moveTo(18f, 8f)
                arcTo(6f, 6f, 0f, false, false, 6f, 8f)
                curveTo(6f, 15f, 3f, 17f, 3f, 17f)
                horizontalLineTo(21f)
                reflectiveCurveTo(18f, 15f, 18f, 8f)
                moveTo(13.73f, 21f)
                arcTo(2f, 2f, 0f, false, true, 10.27f, 21f)
            }
        }
    }

    val Clock: ImageVector by lazy {
        lucide("clock") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                moveTo(12f, 6f)
                verticalLineTo(12f)
                lineTo(16f, 14f)
            }
        }
    }

    val DollarSign: ImageVector by lazy {
        lucide("dollar") {
            strokePath {
                moveTo(12f, 2f)
                verticalLineTo(22f)
                moveTo(17f, 5f)
                horizontalLineTo(9.5f)
                arcTo(3.5f, 3.5f, 0f, false, false, 9.5f, 12f)
                horizontalLineTo(14.5f)
                arcTo(3.5f, 3.5f, 0f, false, true, 14.5f, 19f)
                horizontalLineTo(6f)
            }
        }
    }

    val ArrowUpRight: ImageVector by lazy {
        lucide("arrow_up_right") {
            strokePath {
                moveTo(7f, 17f)
                lineTo(17f, 7f)
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
            }
        }
    }

    val ArrowDownLeft: ImageVector by lazy {
        lucide("arrow_down_left") {
            strokePath {
                moveTo(17f, 7f)
                lineTo(7f, 17f)
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineTo(7f)
            }
        }
    }

    val Palette: ImageVector by lazy {
        lucide("palette") {
            strokePath {
                moveTo(12f, 2f)
                arcTo(10f, 10f, 0f, false, false, 2f, 12f)
                curveTo(2f, 17.5f, 6.5f, 22f, 12f, 22f)
                arcTo(2f, 2f, 0f, false, false, 14f, 20f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 16f, 17f)
                horizontalLineTo(18f)
                arcTo(4f, 4f, 0f, false, false, 22f, 13f)
                arcTo(10f, 10f, 0f, false, false, 12f, 2f)
                close()
            }
        }
    }

    val Briefcase: ImageVector by lazy {
        lucide("briefcase") {
            strokePath {
                moveTo(4f, 7f)
                horizontalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 22f, 9f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 20f, 21f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 2f, 19f)
                verticalLineTo(9f)
                arcTo(2f, 2f, 0f, false, true, 4f, 7f)
                close()
                moveTo(16f, 21f)
                verticalLineTo(5f)
                arcTo(2f, 2f, 0f, false, false, 14f, 3f)
                horizontalLineTo(10f)
                arcTo(2f, 2f, 0f, false, false, 8f, 5f)
                verticalLineTo(21f)
            }
        }
    }

    val Shield: ImageVector by lazy {
        lucide("shield") {
            strokePath {
                moveTo(12f, 22f)
                reflectiveCurveTo(20f, 18f, 20f, 12f)
                verticalLineTo(5f)
                lineTo(12f, 2f)
                lineTo(4f, 5f)
                verticalLineTo(12f)
                curveTo(4f, 18f, 12f, 22f, 12f, 22f)
                close()
            }
        }
    }

    val Download: ImageVector by lazy {
        lucide("download") {
            strokePath {
                moveTo(21f, 15f)
                verticalLineTo(19f)
                arcTo(2f, 2f, 0f, false, true, 19f, 21f)
                horizontalLineTo(5f)
                arcTo(2f, 2f, 0f, false, true, 3f, 19f)
                verticalLineTo(15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(12f, 15f)
                verticalLineTo(3f)
            }
        }
    }

    val Trash: ImageVector by lazy {
        lucide("trash") {
            strokePath {
                moveTo(3f, 6f)
                horizontalLineTo(21f)
                moveTo(19f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, true, 17f, 22f)
                horizontalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 5f, 20f)
                verticalLineTo(6f)
                moveTo(8f, 6f)
                verticalLineTo(4f)
                arcTo(2f, 2f, 0f, false, true, 10f, 2f)
                horizontalLineTo(14f)
                arcTo(2f, 2f, 0f, false, true, 16f, 4f)
                verticalLineTo(6f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        lucide("edit") {
            strokePath {
                moveTo(11f, 4f)
                horizontalLineTo(4f)
                arcTo(2f, 2f, 0f, false, false, 2f, 6f)
                verticalLineTo(20f)
                arcTo(2f, 2f, 0f, false, false, 4f, 22f)
                horizontalLineTo(18f)
                arcTo(2f, 2f, 0f, false, false, 20f, 20f)
                verticalLineTo(13f)
                moveTo(18.5f, 2.5f)
                arcTo(2.121f, 2.121f, 0f, false, true, 21.5f, 5.5f)
                lineTo(12f, 15f)
                lineTo(8f, 16f)
                lineTo(9f, 12f)
                close()
            }
        }
    }

    val Eye: ImageVector by lazy {
        lucide("eye") {
            strokePath {
                moveTo(1f, 12f)
                reflectiveCurveTo(5f, 4f, 12f, 4f)
                reflectiveCurveTo(23f, 12f, 23f, 12f)
                reflectiveCurveTo(19f, 20f, 12f, 20f)
                reflectiveCurveTo(1f, 12f, 1f, 12f)
                close()
            }
            strokePath {
                moveTo(12f, 15f)
                arcTo(3f, 3f, 0f, true, false, 12f, 9f)
                arcTo(3f, 3f, 0f, true, false, 12f, 15f)
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        lucide("eye_off") {
            strokePath {
                moveTo(17.94f, 17.94f)
                arcTo(10.07f, 10.07f, 0f, false, true, 12f, 20f)
                curveTo(5f, 20f, 1f, 12f, 1f, 12f)
                arcTo(18.45f, 18.45f, 0f, false, true, 5.06f, 6.06f)
                moveTo(9.9f, 4.24f)
                arcTo(9.12f, 9.12f, 0f, false, true, 12f, 4f)
                curveTo(19f, 4f, 23f, 12f, 23f, 12f)
                arcTo(18.5f, 18.5f, 0f, false, true, 19.77f, 16.23f)
                moveTo(1f, 1f)
                lineTo(23f, 23f)
            }
        }
    }

    val CreditCard: ImageVector by lazy {
        lucide("credit_card") {
            strokePath {
                moveTo(3f, 5f)
                horizontalLineTo(21f)
                arcTo(2f, 2f, 0f, false, true, 23f, 7f)
                verticalLineTo(17f)
                arcTo(2f, 2f, 0f, false, true, 21f, 19f)
                horizontalLineTo(3f)
                arcTo(2f, 2f, 0f, false, true, 1f, 17f)
                verticalLineTo(7f)
                arcTo(2f, 2f, 0f, false, true, 3f, 5f)
                close()
                moveTo(1f, 10f)
                horizontalLineTo(23f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        lucide("sparkles") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(13.8f, 8.2f)
                lineTo(19f, 10f)
                lineTo(13.8f, 11.8f)
                lineTo(12f, 17f)
                lineTo(10.2f, 11.8f)
                lineTo(5f, 10f)
                lineTo(10.2f, 8.2f)
                close()
            }
        }
    }

    val Info: ImageVector by lazy {
        lucide("info") {
            strokePath {
                moveTo(12f, 22f)
                arcTo(10f, 10f, 0f, true, false, 12f, 2f)
                arcTo(10f, 10f, 0f, true, false, 12f, 22f)
                moveTo(12f, 16f)
                verticalLineTo(12f)
                moveTo(12f, 8f)
                horizontalLineTo(12.01f)
            }
        }
    }

    val Close: ImageVector by lazy {
        lucide("close") {
            strokePath {
                moveTo(18f, 6f)
                lineTo(6f, 18f)
                moveTo(6f, 6f)
                lineTo(18f, 18f)
            }
        }
    }

    val Sliders: ImageVector by lazy {
        lucide("sliders") {
            strokePath {
                moveTo(4f, 21f)
                verticalLineTo(14f)
                moveTo(4f, 10f)
                verticalLineTo(3f)
                moveTo(12f, 21f)
                verticalLineTo(12f)
                moveTo(12f, 8f)
                verticalLineTo(3f)
                moveTo(20f, 21f)
                verticalLineTo(16f)
                moveTo(20f, 12f)
                verticalLineTo(3f)
                moveTo(1f, 14f)
                horizontalLineTo(7f)
                moveTo(9f, 8f)
                horizontalLineTo(15f)
                moveTo(17f, 16f)
                horizontalLineTo(23f)
            }
        }
    }

    val Refresh: ImageVector by lazy {
        lucide("refresh") {
            strokePath {
                moveTo(23f, 4f)
                verticalLineTo(10f)
                horizontalLineTo(17f)
                moveTo(1f, 20f)
                verticalLineTo(14f)
                horizontalLineTo(7f)
                moveTo(3.51f, 9f)
                arcTo(9f, 9f, 0f, false, true, 18.36f, 5.64f)
                lineTo(23f, 10f)
                moveTo(1f, 14f)
                lineTo(5.64f, 18.36f)
                arcTo(9f, 9f, 0f, false, false, 20.49f, 15f)
            }
        }
    }
}
