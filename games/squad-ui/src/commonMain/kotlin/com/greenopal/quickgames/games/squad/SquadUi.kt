package com.greenopal.quickgames.games.squad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenopal.quickgames.core.model.GameDoc
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.GameType
import com.greenopal.quickgames.core.ui.GameUi
import com.greenopal.quickgames.core.ui.PixelPalette
import kotlinx.coroutines.delay

private const val REPLAY_STEP_MILLIS = 600L
private const val CORE_PULSE_MILLIS = 650L
private const val COLLAPSED_LOG_LINES = 4

private enum class Mode { NONE, FACE, GRENADE }

/** Your own soldiers' steps and turns, which play back instantly: you just watched them happen. */
private val quietKinds = setOf(EventKind.MOVE, EventKind.TURN, EventKind.SKIP)

private val reasonText = mapOf(
    "noAp" to "Not enough AP",
    "blocked" to "That square is blocked",
    "notInView" to "Not in view: face it first",
    "noTarget" to "No enemy there",
    "outOfRange" to "Too far to throw",
    "noGrenade" to "No grenades left",
    "badSquare" to "Can't throw there",
    "noCore" to "No core there",
    "noShot" to "This weapon can't do that",
    "dead" to "That soldier is down",
    "halted" to "Stopped after spotting an enemy"
)

object SquadUi : GameUi {
    override val gameType = GameType.SQUAD

    @Composable
    override fun GameScreen(game: GameDoc, myUid: String, onSubmit: (String) -> Unit) {
        val state = remember(game.stateJson) { SquadJson.json.decodeFromString<SquadState>(game.stateJson) }
        if (state.units.isEmpty()) {
            Text("Loading your view...", Modifier.padding(16.dp))
            return
        }
        val roster = remember(state.mode, state.players) {
            SquadContent.startUnits(state.mode, state.players).associateBy { it.id }
        }
        val rivalUid = state.opponentOf(myUid)
        val rivalName = game.opponentOf(myUid)?.displayName ?: "Opponent"

        // Selection lasts the whole turn, across the orders sent during it.
        var selected by remember(state.turn) { mutableStateOf<Int?>(null) }
        var target by remember(state.turn) { mutableStateOf<Int?>(null) }
        var message by remember(state.turn) { mutableStateOf<String?>(null) }
        var mode by remember(game.round) { mutableStateOf(Mode.NONE) }
        var submitted by remember(game.round) { mutableStateOf(false) }
        // A move shown on the board, waiting for a second tap on the same square.
        var pendingMove by remember(game.round) { mutableStateOf<PendingMove?>(null) }
        var showLog by remember { mutableStateOf(false) }

        val canAct = game.isMyTurn(myUid) && !submitted && !state.complete
        val grid = remember(state) { Grid(state) }
        val selectedUnit = selected?.let { state.unit(it) }?.takeIf { it.alive && it.owner == myUid && canAct }
        val targetUnit = target?.let { state.unit(it) }?.takeIf { it.alive && it.owner != myUid }
        val targets = remember(state, selectedUnit) { selectedUnit?.let { shootable(state, grid, it, myUid) }.orEmpty() }

        // The opponent's last turn and this one so far. Each event plays once, as it arrives.
        val report = remember(state) { state.events.filter { it.turn >= state.turn - 1 } }
        val seen = remember { mutableStateMapOf<Int, Int>() }
        val currentIndex = firstUnseen(report, seen)
        val current = currentIndex?.let { report[it] }
        LaunchedEffect(currentIndex, report) {
            if (current != null) {
                val ownStep = current.kind in quietKinds && roster[current.unit]?.owner == myUid
                if (!ownStep) delay(REPLAY_STEP_MILLIS)
                seen[current.turn] = (seen[current.turn] ?: 0) + 1
            }
        }
        fun skipReplay() {
            report.groupingBy { it.turn }.eachCount().forEach { (turn, n) -> seen[turn] = n }
        }

        /** Runs [orders] now, as far as they can go; the turn stays mine unless [end]. */
        fun send(orders: List<Order>, end: Boolean = false) {
            val tried = SquadRules.preview(state, myUid, orders)
            val firstFail = tried.failed.keys.minOrNull()
            val kept = if (firstFail == null) orders else orders.take(firstFail)
            message = firstFail?.let {
                val reason = reasonText[tried.failed.getValue(it)] ?: "Can't do that"
                if (kept.isEmpty()) reason else "$reason: stopped part way"
            }
            if (kept.isEmpty() && !end) return
            submitted = true
            mode = Mode.NONE
            pendingMove = null
            onSubmit(SquadJson.json.encodeToString(SquadTurn(kept, end)))
        }

        fun onCell(x: Int, y: Int) {
            if (!canAct) return
            message = null
            val there = state.unitAt(x, y)
            val sel = selectedUnit
            val pending = pendingMove
            when {
                mode == Mode.FACE && sel != null -> {
                    mode = Mode.NONE
                    if (x != sel.x || y != sel.y) send(listOf(Order(sel.id, OrderType.FACE, dir = Dir.toward(x - sel.x, y - sel.y))))
                }
                mode == Mode.GRENADE && sel != null -> {
                    mode = Mode.NONE
                    send(listOf(Order(sel.id, OrderType.THROW, x = x, y = y)))
                }
                there != null && there.owner == myUid -> {
                    selected = there.id
                    target = null
                    mode = Mode.NONE
                    pendingMove = null
                }
                sel == null -> message = "Tap one of your soldiers first"
                there != null -> {
                    target = there.id
                    pendingMove = null
                }
                grid.terrain(x, y) == SquadContent.CORE && Dir.distance(sel.x, sel.y, x, y) == 1 ->
                    send(listOf(Order(sel.id, OrderType.SABOTAGE, dir = Dir.toward(x - sel.x, y - sel.y))))
                pending != null && pending.unit == sel.id && pending.x == x && pending.y == y ->
                    send(pending.route.dirs.map { Order(sel.id, OrderType.MOVE, dir = it) })
                else -> {
                    target = null
                    val route = SquadRules.route(state, sel, x, y)
                    if (route == null || route.dirs.isEmpty()) {
                        pendingMove = null
                        message = "Can't get there"
                    } else {
                        pendingMove = PendingMove(sel.id, x, y, route)
                    }
                }
            }
        }

        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Header(state, myUid, rivalUid, rivalName)
                Board(
                    state = state,
                    grid = grid,
                    myUid = myUid,
                    path = pendingMove?.takeIf { it.unit == selectedUnit?.id }?.let { move -> routeSquares(selectedUnit!!, move.route) },
                    targets = targets,
                    selected = selectedUnit?.id,
                    target = targetUnit?.id,
                    current = current,
                    roster = roster,
                    // A lambda, not ::onCell: references to a local function compare equal across
                    // recompositions, so the board would keep calling the first one.
                    onCell = { x, y -> onCell(x, y) }
                )
                ReportPanel(
                    events = if (currentIndex != null) report.take(currentIndex + 1) else report,
                    state = state,
                    replaying = current != null,
                    roster = roster,
                    myUid = myUid,
                    rivalName = rivalName,
                    expanded = showLog,
                    onSkip = { skipReplay() }
                ) { showLog = !showLog }
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(PixelPalette.surface).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val finished = game.status != GameStatus.ACTIVE || state.complete
                val sel = selectedUnit
                val move = pendingMove?.takeIf { sel != null && it.unit == sel.id }
                Text(
                    text = message ?: statusText(game, state, myUid, rivalName, submitted, mode, sel, move, targets.isNotEmpty()),
                    style = MaterialTheme.typography.titleMedium,
                    color = when {
                        message != null -> PixelPalette.danger
                        canAct || finished -> PixelPalette.primary
                        else -> PixelPalette.text
                    }
                )
                if (canAct) {
                    if (sel != null) {
                        Text(unitLine(sel), style = MaterialTheme.typography.bodyMedium)
                        val tgt = targetUnit
                        when {
                            tgt != null -> AttackButtons(state, grid, sel, tgt, { send(it) }) { target = null }
                            move != null -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BarButton("GO ${move.route.cost}AP", true, false, Modifier.weight(1f)) {
                                    send(move.route.dirs.map { Order(sel.id, OrderType.MOVE, dir = it) })
                                }
                                BarButton("CANCEL", true, false, Modifier.weight(1f)) { pendingMove = null }
                            }
                            else -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                BarButton("FACE", true, mode == Mode.FACE, Modifier.weight(1f)) {
                                    mode = if (mode == Mode.FACE) Mode.NONE else Mode.FACE
                                }
                                BarButton(
                                    "GRENADE ${SquadRules.throwCost(sel)}AP", sel.grenades > 0, mode == Mode.GRENADE, Modifier.weight(1f)
                                ) { mode = if (mode == Mode.GRENADE) Mode.NONE else Mode.GRENADE }
                            }
                        }
                    }
                    BarButton("END TURN", true, false, Modifier.fillMaxWidth()) { send(emptyList(), end = true) }
                }
            }
        }
    }

    private fun unitLine(u: SquadUnit): String =
        "${u.name} (${u.stats.name}, ${u.stats.weapon.name})  AP ${u.ap}/${u.stats.ap}  HP ${u.health}/${u.stats.health}" +
            if (u.grenades > 0) "  Grenades ${u.grenades}" else ""

    private fun statusText(
        game: GameDoc,
        state: SquadState,
        myUid: String,
        rivalName: String,
        submitted: Boolean,
        mode: Mode,
        selected: SquadUnit?,
        move: PendingMove?,
        canShoot: Boolean
    ): String = when {
        game.status == GameStatus.FORFEITED && game.winnerUid == myUid -> "Opponent forfeited - you win!"
        game.status == GameStatus.FORFEITED -> "Forfeited - you lose"
        state.complete && state.winner == myUid -> "You win!"
        state.complete && state.winner == null -> "Draw"
        state.complete -> "$rivalName wins"
        submitted -> "Sending..."
        !game.isMyTurn(myUid) -> "Waiting for $rivalName"
        mode == Mode.FACE -> "Tap a square to face towards"
        mode == Mode.GRENADE -> "Tap a square to throw at (range ${SquadContent.THROW_RANGE})"
        selected == null -> "Your turn: tap a soldier"
        move != null && move.route.cost > selected.ap ->
            "Needs ${move.route.cost} AP, has ${selected.ap}: tap again to go as far as you can"
        move != null -> "Tap the square again (or GO) to move there"
        canShoot -> "Tap a marked enemy to shoot, or a square to move"
        else -> "Tap a square to move there"
    }

    /** A move shown on the board before it is confirmed. */
    private class PendingMove(val unit: Int, val x: Int, val y: Int, val route: Route)

    /** The squares [u] passes through along [route], starting where it stands. */
    private fun routeSquares(u: SquadUnit, route: Route): List<Pair<Int, Int>> =
        route.dirs.runningFold(u.x to u.y) { (x, y), dir -> (x + Dir.dx[dir]) to (y + Dir.dy[dir]) }

    /**
     * The enemies [u] can attack from where it stands, each with its best hit chance for the AP it
     * has left (null when it can see them but can't afford any attack).
     */
    private fun shootable(state: SquadState, grid: Grid, u: SquadUnit, myUid: String): Map<Int, Int?> =
        state.units.filter { it.alive && it.owner != myUid }.mapNotNull { enemy ->
            val adjacent = Dir.distance(u.x, u.y, enemy.x, enemy.y) == 1
            val inView = Vision.canTarget(grid, u, enemy)
            if (!inView && !adjacent) return@mapNotNull null
            val shots = if (!inView) emptyList() else listOf(OrderType.SNAP, OrderType.AIM, OrderType.AUTO).mapNotNull { type ->
                val cost = SquadRules.shotCost(u, type) ?: return@mapNotNull null
                if (u.ap >= cost) SquadRules.hitChance(grid, u, enemy, type) else null
            }
            val melee = if (adjacent) {
                val dir = Dir.toward(enemy.x - u.x, enemy.y - u.y)
                val cost = SquadRules.turnCost(u.facing, dir) + SquadRules.meleeCost(u)
                if (u.ap >= cost) SquadRules.meleeChance(u.copy(facing = dir), enemy) else null
            } else {
                null
            }
            enemy.id to (shots + listOfNotNull(melee)).maxOrNull()
        }.toMap()

    /** The index in [report] of the first event not yet played, counting per turn in [seen]. */
    private fun firstUnseen(report: List<Event>, seen: Map<Int, Int>): Int? {
        val counts = mutableMapOf<Int, Int>()
        report.forEachIndexed { i, e ->
            val n = counts[e.turn] ?: 0
            counts[e.turn] = n + 1
            if (n >= (seen[e.turn] ?: 0)) return i
        }
        return null
    }

    // ---- Header ----

    @Composable
    private fun Header(state: SquadState, myUid: String, rivalUid: String, rivalName: String) {
        Column(Modifier.fillMaxWidth().background(PixelPalette.surface).padding(8.dp)) {
            val raid = state.mode == SquadContent.RAID
            Text(
                "${if (raid) "Raid" else "Skirmish"}  Round ${minOf(state.round, state.maxRounds)}/${state.maxRounds}",
                style = MaterialTheme.typography.titleMedium
            )
            if (raid) {
                val attacking = state.attacker() == myUid
                Text(
                    (if (attacking) "You attack. " else "You defend. ") +
                        "Cores destroyed ${state.cores.count { it.destroyed }}/${SquadContent.CORES_TO_WIN}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PixelPalette.secondary
                )
            } else {
                Text(
                    "You ${state.scores[myUid] ?: 0} - ${state.scores[rivalUid] ?: 0} $rivalName  (first to ${SquadContent.WIN_POINTS})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PixelPalette.secondary
                )
            }
            Text(
                "Soldiers left: you ${state.remaining[myUid] ?: 0}, $rivalName ${state.remaining[rivalUid] ?: 0}",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }

    // ---- Board ----

    @Composable
    private fun Board(
        state: SquadState,
        grid: Grid,
        myUid: String,
        path: List<Pair<Int, Int>>?,
        targets: Map<Int, Int?>,
        selected: Int?,
        target: Int?,
        current: Event?,
        roster: Map<Int, SquadUnit>,
        onCell: (Int, Int) -> Unit
    ) {
        var pulse by remember { mutableStateOf(false) }
        if (state.mode == SquadContent.RAID) {
            LaunchedEffect(Unit) {
                while (true) {
                    delay(CORE_PULSE_MILLIS)
                    pulse = !pulse
                }
            }
        }
        val seen = remember(state) {
            (0 until grid.height).flatMap { y ->
                (0 until grid.width).filter { x -> Vision.playerSeesSquare(grid, state.units, myUid, x, y) }.map { x -> x to y }
            }.toSet()
        }
        val lastSeen = state.lastSeen[myUid].orEmpty()
        // The tap detector lives across recompositions, so it must always call the latest handler.
        val currentOnCell by rememberUpdatedState(onCell)

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cell = maxWidth / grid.width
            Box(
                Modifier.fillMaxWidth().height(cell * grid.height)
                    .pointerInput(grid) {
                        detectTapGestures { offset ->
                            val side = size.width.toFloat() / grid.width
                            val x = (offset.x / side).toInt()
                            val y = (offset.y / side).toInt()
                            if (grid.inside(x, y)) currentOnCell(x, y)
                        }
                    }
            ) {
                Canvas(Modifier.matchParentSize()) {
                    val side = size.width / grid.width
                    fun centre(x: Int, y: Int) = Offset((x + 0.5f) * side, (y + 0.5f) * side)

                    val skirmish = state.mode == SquadContent.SKIRMISH
                    for (y in 0 until grid.height) for (x in 0 until grid.width) {
                        val zone = skirmish && SquadContent.inZone(x, y)
                        drawTile(SquadSprites.terrain(grid, x, y, zone, pulse), x, y, side)
                    }
                    for (u in state.units.filter { !it.alive }) {
                        drawTile(SquadSprites.down(u.owner == myUid), u.x, u.y, side)
                    }
                    for (y in 0 until grid.height) for (x in 0 until grid.width) {
                        if ((x to y) !in seen) drawTile(SquadSprites.fog(), x, y, side)
                    }
                    for (s in lastSeen) {
                        drawTile(SquadSprites.ghost(roster[s.unit]?.kind ?: "TROOPER"), s.x, s.y, side)
                    }
                    if (path != null) {
                        for (i in 1 until path.size) {
                            drawLine(
                                PixelPalette.primary.copy(alpha = 0.8f),
                                centre(path[i - 1].first, path[i - 1].second),
                                centre(path[i].first, path[i].second),
                                strokeWidth = side * 0.12f
                            )
                        }
                        val (ex, ey) = path.last()
                        drawCircle(PixelPalette.primary, side * 0.3f, centre(ex, ey), style = Stroke(width = side * 0.1f))
                    }
                    for (u in state.units.filter { it.alive }) {
                        val mine = u.owner == myUid
                        drawTile(SquadSprites.unit(u.kind, mine, u.facing), u.x, u.y, side)
                        inTile(u.x, u.y, side) {
                            facingTick(u.facing, mine)
                            healthBar(u.health, u.stats.health)
                            if (u.id == selected) brackets(selectionColour)
                            if (u.id == target) brackets(PixelPalette.danger)
                        }
                        if (u.id in targets) crosshair(centre(u.x, u.y), side, affordable = targets[u.id] != null)
                    }
                    current?.let { drawEvent(it, side, ::centre) }
                }
                // Hit chances under each enemy the selected soldier can attack.
                for ((id, chance) in targets) {
                    val u = state.unit(id) ?: continue
                    if (chance == null) continue
                    Box(
                        Modifier.offset(cell * u.x, cell * u.y).size(cell),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            "$chance%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.background(PixelPalette.danger).padding(horizontal = 2.dp)
                        )
                    }
                }
            }
        }
    }

    /** A sight ring over an enemy the selected soldier can attack; faint when it lacks the AP. */
    private fun DrawScope.crosshair(at: Offset, side: Float, affordable: Boolean) {
        val colour = if (affordable) PixelPalette.danger else PixelPalette.danger.copy(alpha = 0.4f)
        val r = side * 0.42f
        val stroke = side * 0.06f
        drawCircle(colour, r, at, style = Stroke(width = stroke))
        for ((dx, dy) in listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)) {
            drawLine(colour, Offset(at.x + dx * r * 0.6f, at.y + dy * r * 0.6f), Offset(at.x + dx * r * 1.15f, at.y + dy * r * 1.15f), strokeWidth = stroke)
        }
    }

    private fun DrawScope.drawEvent(event: Event, side: Float, centre: (Int, Int) -> Offset) {
        val highlight = PixelPalette.secondary
        when (event.kind) {
            EventKind.SHOT, EventKind.MELEE, EventKind.THROW ->
                drawLine(
                    if (event.hit) highlight else Color.White.copy(alpha = 0.6f),
                    centre(event.x, event.y),
                    centre(event.tx, event.ty),
                    strokeWidth = 6f
                )
            EventKind.MOVE -> drawLine(highlight, centre(event.tx, event.ty), centre(event.x, event.y), strokeWidth = 6f)
            EventKind.BLAST -> drawCircle(highlight.copy(alpha = 0.5f), side * 1.5f, centre(event.x, event.y))
            EventKind.KILL, EventKind.HURT, EventKind.HALT, EventKind.TURN ->
                drawCircle(highlight, side * 0.5f, centre(event.x, event.y), style = Stroke(width = 6f))
            EventKind.SABOTAGE -> drawCircle(highlight, side * 0.5f, centre(event.tx, event.ty), style = Stroke(width = 6f))
            else -> Unit
        }
    }

    // ---- Attacks ----

    @Composable
    private fun AttackButtons(
        planned: SquadState,
        grid: Grid,
        sel: SquadUnit,
        tgt: SquadUnit,
        add: (List<Order>) -> Unit,
        onCancel: () -> Unit
    ) {
        val weapon = sel.stats.weapon
        val inView = Vision.canTarget(grid, sel, tgt)
        val adjacent = Dir.distance(sel.x, sel.y, tgt.x, tgt.y) == 1
        Text(
            "Target: ${tgt.name} (${tgt.stats.name})  HP ${tgt.health}/${tgt.stats.health}" + if (!inView) "  - not in view" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = PixelPalette.danger
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for ((type, label) in listOf(OrderType.SNAP to "SNAP", OrderType.AIM to "AIM", OrderType.AUTO to "AUTO")) {
                val cost = SquadRules.shotCost(sel, type) ?: continue
                val chance = SquadRules.hitChance(grid, sel, tgt, type)
                val shots = if (type == OrderType.AUTO) "${SquadContent.AUTO_BURST}x" else ""
                BarButton("$label\n$shots$chance% ${cost}AP", inView && sel.ap >= cost, false, Modifier.weight(1f)) {
                    add(listOf(Order(sel.id, type, target = tgt.id)))
                }
            }
            if (adjacent) {
                val dir = Dir.toward(tgt.x - sel.x, tgt.y - sel.y)
                val cost = SquadRules.turnCost(sel.facing, dir) + SquadRules.meleeCost(sel)
                val chance = SquadRules.meleeChance(sel.copy(facing = dir), tgt)
                BarButton("MELEE\n$chance% ${cost}AP", sel.ap >= cost, false, Modifier.weight(1f)) {
                    add(listOf(Order(sel.id, OrderType.MELEE, dir = dir)))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!inView && weapon.snap != null) {
                val dir = Dir.toward(tgt.x - sel.x, tgt.y - sel.y)
                BarButton("FACE IT ${SquadRules.turnCost(sel.facing, dir)}AP", true, false, Modifier.weight(1f)) {
                    add(listOf(Order(sel.id, OrderType.FACE, dir = dir)))
                }
            }
            BarButton("CANCEL", true, false, Modifier.weight(1f), onClick = onCancel)
        }
    }

    // ---- Turn report ----

    @Composable
    private fun ReportPanel(
        events: List<Event>,
        state: SquadState,
        replaying: Boolean,
        roster: Map<Int, SquadUnit>,
        myUid: String,
        rivalName: String,
        expanded: Boolean,
        onSkip: () -> Unit,
        onToggle: () -> Unit
    ) {
        // Lines under a heading for each turn; headings are marked so they can be styled.
        val lines = events.groupBy { it.turn }.flatMap { (turn, inTurn) ->
            val described = describeAll(inTurn, roster, myUid)
            if (described.isEmpty()) {
                emptyList()
            } else {
                val heading = if (state.players[turn % 2] == myUid) "Your turn" else "$rivalName's turn"
                listOf(true to heading) + described.map { false to it }
            }
        }
        if (lines.isEmpty()) return
        val shown = if (expanded) lines else lines.takeLast(COLLAPSED_LOG_LINES)
        Column(
            Modifier.fillMaxWidth().background(PixelPalette.surface)
                .clickable(onClick = if (replaying) onSkip else onToggle)
                .padding(8.dp)
        ) {
            for ((i, entry) in shown.withIndex()) {
                val (heading, line) = entry
                Text(
                    line,
                    style = if (heading) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                    color = when {
                        heading -> PixelPalette.text.copy(alpha = 0.7f)
                        i == shown.lastIndex -> PixelPalette.secondary
                        else -> PixelPalette.text
                    }
                )
            }
            Text(
                when {
                    replaying -> "tap to skip"
                    expanded -> "tap to show less"
                    lines.size > COLLAPSED_LOG_LINES -> "tap for the whole turn (${lines.size} lines)"
                    else -> ""
                },
                style = MaterialTheme.typography.labelMedium,
                color = PixelPalette.text.copy(alpha = 0.5f)
            )
        }
    }

    /** One line per event, with a unit's consecutive steps merged into one line. */
    private fun describeAll(events: List<Event>, roster: Map<Int, SquadUnit>, myUid: String): List<String> {
        val lines = mutableListOf<String>()
        var i = 0
        while (i < events.size) {
            val e = events[i]
            if (e.kind == EventKind.MOVE) {
                var steps = 1
                while (i + steps < events.size && events[i + steps].kind == EventKind.MOVE && events[i + steps].unit == e.unit) steps += 1
                lines += "${name(e.unit, roster, myUid)} moved $steps square${if (steps > 1) "s" else ""}."
                i += steps
                continue
            }
            describe(e, roster, myUid)?.let { lines += it }
            i += 1
        }
        return lines
    }

    private fun name(id: Int, roster: Map<Int, SquadUnit>, myUid: String): String {
        val u = roster[id] ?: return "Someone"
        return if (u.owner == myUid) u.name else "Enemy ${u.stats.name.lowercase()} ${u.name}"
    }

    private fun describe(e: Event, roster: Map<Int, SquadUnit>, myUid: String): String? {
        val who = name(e.unit, roster, myUid)
        val whom = name(e.target, roster, myUid)
        fun result() = if (e.hit) "hit for ${e.damage} (${e.chance}%)" else "missed (${e.chance}%)"
        return when (e.kind) {
            EventKind.TURN -> null
            EventKind.SHOT -> "$who ${if (e.reaction) "fired on" else "shot at"} $whom: ${result()}."
            EventKind.MELEE -> "$who struck $whom: ${result()}."
            EventKind.THROW -> "$who threw a grenade${if (e.hit) "" else ", it bounced"}."
            EventKind.BLAST -> "A grenade exploded."
            EventKind.HURT -> "$who caught the blast: ${e.damage} damage."
            EventKind.KILL -> "$who is down."
            EventKind.SABOTAGE -> "$who destroyed a core!"
            EventKind.ZONE -> "The centre was held: +${SquadContent.ZONE_POINTS}."
            EventKind.HALT -> "$who stopped: enemy spotted."
            EventKind.SKIP -> "$who: ${reasonText[e.reason] ?: "order skipped"}."
            else -> null
        }
    }

    // ---- Buttons ----

    @Composable
    private fun BarButton(label: String, enabled: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
        Box(
            modifier = modifier
                .background(if (selected) PixelPalette.primary.copy(alpha = 0.25f) else PixelPalette.background)
                .border(2.dp, buttonBorder(enabled, selected))
                .clickable(enabled = enabled || selected, onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                color = if (enabled || selected) PixelPalette.text else PixelPalette.text.copy(alpha = 0.4f)
            )
        }
    }

    private fun buttonBorder(enabled: Boolean, selected: Boolean): Color = when {
        selected -> PixelPalette.secondary
        enabled -> PixelPalette.primary
        else -> PixelPalette.surface
    }
}
