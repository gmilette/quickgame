package com.greenopal.quickgames.games.rpg

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.greenopal.quickgames.core.ui.PixelImage
import com.greenopal.quickgames.core.ui.PixelPalette

/** How big a monster is drawn, and how far above its place's middle, in map pixels. */
internal const val MARKER_SIZE = 28
internal const val MARKER_LIFT = 3

private const val HERO_SIZE = 26
private const val TAP_SIZE = 32
private const val CASTLE_TAP_SIZE = 46
private const val GUARDIAN_SIZE = 20
private const val DOT_SPACING = 12
private const val WALK_MILLIS = 800

/**
 * The world with both heroes at [positions]. Roads the player can take now ([moves]) are dotted
 * with light running away from their hero. Any place can be tapped.
 */
@Composable
internal fun WorldMap(
    state: RpgState,
    myUid: String,
    positions: Map<String, Int>,
    moves: List<Int>,
    selected: Int?,
    onTap: (Int) -> Unit,
    modifier: Modifier
) {
    BoxWithConstraints(modifier.aspectRatio(1f).border(2.dp, PixelPalette.surface)) {
        val unit = maxWidth / RpgWorld.SIZE
        PixelImage(remember(state.roads) { WorldImages[state.roads] }, Modifier.fillMaxSize())
        state.positions[myUid]?.let { OpenRoads(it, moves, state.roads) }

        for (place in state.places.sortedBy { RpgWorld.sites[it.id].y }) {
            val site = RpgWorld.sites[place.id]
            val castle = place.id == RpgWorld.CASTLE
            val tapSize = if (castle) CASTLE_TAP_SIZE else TAP_SIZE
            Box(
                Modifier.centredAt(site.x.toFloat(), site.y.toFloat(), tapSize, unit)
                    .clickable { onTap(place.id) }
                    .then(if (place.id == selected) Modifier.border(2.dp, PixelPalette.text) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                val guard = place.guard()
                if (guard != null) {
                    PixelImage(
                        MonsterImages[guard.id],
                        // The guardian stands before the castle gate, so the castle still shows.
                        if (castle) {
                            Modifier.align(Alignment.BottomCenter).size(unit * GUARDIAN_SIZE)
                        } else {
                            Modifier.offset(y = -unit * MARKER_LIFT).size(unit * MARKER_SIZE)
                        }
                    )
                    if (place.wounds > 0) {
                        // The guardian's HP left, so both players can see it is weakened.
                        Box(
                            Modifier.align(Alignment.BottomCenter).size(unit * GUARDIAN_SIZE, 4.dp)
                                .background(PixelPalette.background)
                        ) {
                            Box(
                                Modifier.fillMaxHeight()
                                    .fillMaxWidth((guard.maxHp - place.wounds).toFloat() / guard.maxHp)
                                    .background(PixelPalette.danger)
                            )
                        }
                    }
                    TierPips(place.tier, Modifier.align(Alignment.TopStart))
                } else if (place.clearedBy != null && place.id !in positions.values) {
                    val owner = if (place.clearedBy == myUid) PixelPalette.primary else PixelPalette.danger
                    PixelImage(
                        BattleIcon.image,
                        Modifier.size(unit * 14)
                            .background(PixelPalette.background.copy(alpha = 0.6f))
                            .border(1.dp, owner)
                            .padding(2.dp)
                    )
                }
            }
        }

        val shared = positions.values.toSet().size < positions.size
        // Yours is drawn last, so it is never hidden.
        for (uid in positions.keys.sortedBy { it == myUid }) {
            key(uid) {
                val site = RpgWorld.sites[positions.getValue(uid)]
                val mine = uid == myUid
                val aside = if (!shared) 0 else if (mine) -8 else 8
                val x by animateFloatAsState((site.x + aside).toFloat(), tween(WALK_MILLIS))
                val y by animateFloatAsState((site.y - MARKER_LIFT).toFloat(), tween(WALK_MILLIS))
                PixelImage(
                    HeroImages.get(state.heroes.getValue(uid), mine),
                    Modifier.centredAt(x, y, HERO_SIZE, unit)
                )
            }
        }
    }
}

/** A box [size] map pixels wide with its middle at ([x], [y]) on the map. */
private fun Modifier.centredAt(x: Float, y: Float, size: Int, unit: Dp): Modifier =
    offset(unit * (x - size / 2f), unit * (y - size / 2f)).size(unit * size)

/** Dots of light running from [from] along the road to each of [moves], and a ring where it ends. */
@Composable
private fun OpenRoads(from: Int, moves: List<Int>, roads: List<Road>) {
    if (moves.isEmpty()) return
    val paths = remember(from, moves) { moves.map { to -> RpgWorldArt.roadPoints(from, to, roads) } }
    val flow by rememberInfiniteTransition().animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing))
    )
    Canvas(Modifier.fillMaxSize()) {
        val unit = size.width / RpgWorld.SIZE
        for (path in paths) {
            var i = (flow * DOT_SPACING).toInt()
            while (i < path.size) {
                val (x, y) = path[i]
                drawRect(PixelPalette.secondary, Offset((x - 1) * unit, (y - 1) * unit), Size(3 * unit, 3 * unit))
                i += DOT_SPACING
            }
        }
        for (to in moves) {
            val site = RpgWorld.sites[to]
            val halfWidth = if (to == RpgWorld.CASTLE) 23f else 14f
            drawOval(
                PixelPalette.secondary,
                Offset((site.x - halfWidth) * unit, (site.y + 0f) * unit),
                Size(halfWidth * 2 * unit, 14 * unit),
                style = Stroke(2 * unit)
            )
        }
    }
}

/** One small square per tier, in the tier's colour, so difficulty shows without the name. */
@Composable
internal fun TierPips(tier: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(tier) {
            Box(
                Modifier.size(7.dp)
                    .background(PixelPalette.background)
                    .padding(1.dp)
                    .background(tierColor(tier))
            )
        }
    }
}

internal fun tierColor(tier: Int): Color = when (tier) {
    1 -> PixelPalette.primary
    2 -> PixelPalette.accent
    3 -> PixelPalette.secondary
    else -> PixelPalette.danger
}
