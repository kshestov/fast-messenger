package dev.meloda.fast.messageshistory.presentation

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.meloda.fast.ui.R
import kotlin.math.roundToInt
import kotlin.random.Random

/** Icons scattered over the wallpaper. */
private val WallpaperIcons = listOf(
    R.drawable.ic_sentiment_satisfied_round_24,
    R.drawable.ic_music_note_round_24,
    R.drawable.ic_photo_camera_round_24,
    R.drawable.ic_star_round_24,
    R.drawable.ic_mail_round_24,
    R.drawable.ic_mic_round_24,
    R.drawable.ic_call_round_24,
    R.drawable.ic_bookmark_round_24,
    R.drawable.ic_send_round_24,
    R.drawable.ic_sms_round_24,
    R.drawable.ic_schedule_round_24,
    R.drawable.ic_language_round_24,
    R.drawable.ic_cake_fill_round_24,
    R.drawable.ic_keep_round_24,
    R.drawable.ic_attachment_gift_old,
    R.drawable.ic_attach_file_round_24,
)

/** Side of the square tile that repeats over the whole wallpaper. */
private val TileSize = 320.dp

/** Number of cells per tile side; every cell holds one icon and one small sparkle. */
private const val CellsPerSide = 8

/** Black in the dark theme, so that the bubbles stand out. */
@Composable
internal fun chatBackgroundColor(): Color {
    val background = MaterialTheme.colorScheme.background
    return if (background.luminance() < 0.5f) Color.Black else background
}

/**
 * Chat background: the theme background with a dense, faint pattern of scattered
 * icons and small sparkles between them.
 *
 * The pattern is drawn once into a tile bitmap and then repeated, so scrolling
 * the message list does not redraw it. Shapes near the tile edges are also drawn
 * shifted by one tile, so they continue seamlessly on the neighbouring tile.
 */
@Composable
fun ChatWallpaper(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val backgroundColor = chatBackgroundColor()
    // Must stay fainter than the message bubbles, or they get lost in the pattern
    val patternColor = MaterialTheme.colorScheme.onBackground.copy(
        alpha = if (backgroundColor == Color.Black) 0.09f else 0.06f
    )

    val painters: List<Painter> = WallpaperIcons.map { painterResource(it) }

    val placements = remember {
        // A fixed seed keeps the pattern the same on every screen.
        val random = Random(seed = 20261222)
        val icons = IntArray(CellsPerSide * CellsPerSide)

        List(CellsPerSide * CellsPerSide) { index ->
            val column = index % CellsPerSide
            val row = index / CellsPerSide

            // Neighbours on the left and above get a different icon.
            var iconIndex: Int
            do {
                iconIndex = random.nextInt(WallpaperIcons.size)
            } while (
                (column > 0 && icons[index - 1] == iconIndex) ||
                (row > 0 && icons[index - CellsPerSide] == iconIndex)
            )
            icons[index] = iconIndex

            IconPlacement(
                iconIndex = iconIndex,
                column = column,
                row = row,
                jitterX = random.nextFloat() - 0.5f,
                jitterY = random.nextFloat() - 0.5f,
                sizeFraction = random.nextFloat(),
                rotation = random.nextFloat() * 70f - 35f,
                sparkleKind = random.nextInt(3),
                sparkleX = random.nextFloat(),
                sparkleY = random.nextFloat()
            )
        }
    }

    Box(
        modifier = modifier.drawWithCache {
            val tilePx = with(density) { TileSize.toPx() }.roundToInt()
            val tileSize = tilePx.toFloat()
            val cellPx = tileSize / CellsPerSide
            val strokePx = with(density) { 1.4.dp.toPx() }
            val tile = ImageBitmap(tilePx, tilePx)

            CanvasDrawScope().draw(
                density = density,
                layoutDirection = layoutDirection,
                canvas = Canvas(tile),
                size = Size(tileSize, tileSize)
            ) {
                val colorFilter = ColorFilter.tint(patternColor)

                // Draws [block] at its place and shifted by one tile in every
                // direction; the parts outside the tile are clipped by the bitmap.
                fun wrapped(block: DrawScope.() -> Unit) {
                    for (dx in -1..1) for (dy in -1..1) {
                        translate(left = dx * tileSize, top = dy * tileSize) { block() }
                    }
                }

                placements.forEach { placement ->
                    // Icon side is 65-90% of the cell, shifted by up to a quarter of a cell.
                    val iconPx = cellPx * (0.65f + 0.25f * placement.sizeFraction)
                    val centerX = (placement.column + 0.5f + placement.jitterX * 0.5f) * cellPx
                    val centerY = (placement.row + 0.5f + placement.jitterY * 0.5f) * cellPx

                    wrapped {
                        translate(left = centerX - iconPx / 2f, top = centerY - iconPx / 2f) {
                            rotate(
                                degrees = placement.rotation,
                                pivot = Offset(iconPx / 2f, iconPx / 2f)
                            ) {
                                with(painters[placement.iconIndex]) {
                                    draw(size = Size(iconPx, iconPx), colorFilter = colorFilter)
                                }
                            }
                        }
                    }

                    // A small sparkle near the cell corner fills the gaps between icons.
                    val sparkle = Offset(
                        x = (placement.column + 0.1f * placement.sparkleX) * cellPx,
                        y = (placement.row + 0.1f * placement.sparkleY) * cellPx
                    )
                    val sparklePx = cellPx * 0.09f

                    wrapped {
                        when (placement.sparkleKind) {
                            0 -> drawCircle(
                                color = patternColor,
                                radius = sparklePx,
                                center = sparkle,
                                style = Stroke(width = strokePx)
                            )

                            1 -> drawCircle(
                                color = patternColor,
                                radius = sparklePx * 0.45f,
                                center = sparkle
                            )

                            else -> {
                                drawLine(
                                    color = patternColor,
                                    start = sparkle - Offset(sparklePx, 0f),
                                    end = sparkle + Offset(sparklePx, 0f),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = patternColor,
                                    start = sparkle - Offset(0f, sparklePx),
                                    end = sparkle + Offset(0f, sparklePx),
                                    strokeWidth = strokePx,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }

            val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))

            onDrawBehind {
                drawRect(color = backgroundColor)
                drawRect(brush = brush)
            }
        }
    )
}

private class IconPlacement(
    val iconIndex: Int,
    val column: Int,
    val row: Int,
    val jitterX: Float,
    val jitterY: Float,
    val sizeFraction: Float,
    val rotation: Float,
    val sparkleKind: Int,
    val sparkleX: Float,
    val sparkleY: Float
)
