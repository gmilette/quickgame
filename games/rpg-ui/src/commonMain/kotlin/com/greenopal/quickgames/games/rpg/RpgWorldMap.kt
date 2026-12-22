package com.greenopal.quickgames.games.rpg

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.greenopal.quickgames.core.ui.PixelImage
import com.greenopal.quickgames.core.ui.PixelPalette
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How big a monster is drawn, and how far above its place's middle, in map pixels. */
internal const val MARKER_SIZE = 28
internal const val MARKER_LIFT = 3

private const val HERO_SIZE = 26
private const val TAP_SIZE = 32
private const val CASTLE_TAP_SIZE = 46
private const val GUARDIAN_SIZE = 20
private const val DOT_SPACING = 12
private const val WALK_MILLIS = 800
private const val LOOK_MILLIS = 300

/** How big a map pixel is on screen, and the shape of the window onto the map. */
private val MAP_PIXEL = 1.5.dp
private const val WINDOW_ASPECT = 0.8f
private val OVERVIEW_SIZE = 84.dp
private val SEA = Color(0xFF1B3A66)

/**
 * A window onto the world, which is bigger than the screen. Drag to look around; the view follows
 * the player's hero when they move, and the overview in the corner shows the whole island and
 * jumps to wherever it is tapped.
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
    val image by produceState(WorldImages.cached(state.roads), state.roads) { value = WorldImages.load(state.roads) }
    BoxWithConstraints(
        modifier.aspectRatio(WINDOW_ASPECT).clipToBounds().background(SEA).border(2.dp, PixelPalette.surface)
    ) {
        // Wide screens show the whole width of the world instead of leaving a gap.
        val unit = maxOf(MAP_PIXEL, maxWidth / RpgWorld.SIZE)
        val unitPx = with(LocalDensity.current) { unit.toPx() }
        val window = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())

        /** The camera position (the window's top left corner) nearest to [wanted] that stays on the map. */
        fun onMap(wanted: Offset): Offset {
            val side = unitPx * RpgWorld.SIZE
            return Offset(
                wanted.x.coerceIn(0f, (side - window.width).coerceAtLeast(0f)),
                wanted.y.coerceIn(0f, (side - window.height).coerceAtLeast(0f))
            )
        }

        fun lookingAt(x: Float, y: Float): Offset =
            onMap(Offset(x * unitPx - window.width / 2, y * unitPx - window.height / 2))

        val home = RpgWorld.sites[positions[myUid] ?: RpgWorld.CASTLE]
        val camera = remember(unitPx, window) {
            Animatable(lookingAt(home.x.toFloat(), home.y.toFloat()), Offset.VectorConverter)
        }
        LaunchedEffect(camera, home) {
            camera.animateTo(lookingAt(home.x.toFloat(), home.y.toFloat()), tween(WALK_MILLIS))
        }
        val scope = rememberCoroutineScope()
        Box(
            Modifier.fillMaxSize().pointerInput(camera) {
                detectDragGestures { change, drag ->
                    change.consume()
                    scope.launch { camera.snapTo(onMap(camera.value - drag)) }
                }
            }
        ) {
            WorldContent(
                state, myUid, positions, moves, selected, image, unit, onTap,
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset { IntOffset(-camera.value.x.roundToInt(), -camera.value.y.roundToInt()) }
                    .size(unit * RpgWorld.SIZE)
            )
        }
        Overview(
            positions, myUid, image,
            view = { Rect(camera.value / unitPx, window / unitPx) },
            onLook = { x, y -> scope.launch { camera.animateTo(lookingAt(x, y), tween(LOOK_MILLIS)) } },
            Modifier.align(Alignment.TopEnd).padding(6.dp)
        )
    }
}

/** The whole island in the corner: both heroes, the castle, and a frame round what the window shows. */
@Composable
private fun Overview(
    positions: Map<String, Int>,
    myUid: String,
    image: ImageBitmap?,
    view: () -> Rect,
    onLook: (Float, Float) -> Unit,
    modifier: Modifier
) {
    Box(
        modifier.size(OVERVIEW_SIZE).background(SEA).border(1.dp, PixelPalette.text)
            .pointerInput(Unit) {
                detectTapGestures { onLook(it.x / size.width * RpgWorld.SIZE, it.y / size.height * RpgWorld.SIZE) }
            }
    ) {
        image?.let { PixelImage(it, Modifier.fillMaxSize()) }
        Canvas(Modifier.fillMaxSize()) {
            val scale = size.width / RpgWorld.SIZE
            fun dot(place: Int, color: Color, radius: Float) {
                val at = Offset(RpgWorld.sites[place].x * scale, RpgWorld.sites[place].y * scale)
                drawCircle(PixelPalette.background, radius + 1.dp.toPx(), at)
                drawCircle(color, radius, at)
            }
            dot(RpgWorld.CASTLE, PixelPalette.text, 2.5.dp.toPx())
            for ((uid, place) in positions.entries.sortedBy { it.key == myUid }) {
                dot(place, if (uid == myUid) PixelPalette.primary else PixelPalette.danger, 3.5.dp.toPx())
            }
            val shown = view()
            drawRect(
                PixelPalette.secondary,
                Offset(shown.left * scale, shown.top * scale),
                Size(shown.width * scale, shown.height * scale),
                style = Stroke(1.dp.toPx())
            )
        }
    }
}

/**
 * The whole world with both heroes at [positions]. Roads the player can take now ([moves]) are
 * dotted with light running away from their hero. Any place can be tapped.
 */
@Composable
private fun WorldContent(
    state: RpgState,
    myUid: String,
    positions: Map<String, Int>,
    moves: List<Int>,
    selected: Int?,
    image: ImageBitmap?,
    unit: Dp,
    onTap: (Int) -> Unit,
    modifier: Modifier
) {
    Box(modifier) {
        image?.let { PixelImage(it, Modifier.fillMaxSize()) }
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
