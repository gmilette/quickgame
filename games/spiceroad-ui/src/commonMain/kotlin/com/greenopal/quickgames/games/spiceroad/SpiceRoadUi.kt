package com.greenopal.quickgames.games.spiceroad

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.greenopal.quickgames.core.model.GameDoc
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.GameType
import com.greenopal.quickgames.core.ui.GameUi
import com.greenopal.quickgames.core.ui.PixelPalette

object SpiceRoadUi : GameUi {
    override val gameType = GameType.SPICE_ROAD

    private val abbreviations = mapOf(
        Spice.PEPPER to "PEP", Spice.CINNAMON to "CIN", Spice.GINGER to "GIN",
        Spice.CARDAMOM to "CAR", Spice.CLOVES to "CLO", Spice.NUTMEG to "NUT",
        Spice.VANILLA to "VAN", Spice.STAR_ANISE to "ANI",
        Spice.SAFFRON to "SAF", Spice.FRANKINCENSE to "FRA"
    )

    private fun name(spice: Spice): String =
        spice.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

    private fun tierColor(spice: Spice): Color = when (spice.price) {
        1 -> PixelPalette.text
        4 -> PixelPalette.accent
        8 -> PixelPalette.secondary
        else -> PixelPalette.danger
    }

    private fun describe(units: Map<Spice, Int>): String =
        if (units.isEmpty()) "nothing" else units.entries.joinToString(", ") { "${it.value} ${name(it.key)}" }

    private val errorText = mapOf(
        "paymentTooSmall" to "You can't afford this yet",
        "paymentNeedsMoreSpices" to "You need more different spices for this monument",
        "tileNotClaimable" to "You can't claim that tile",
        "upgradeMaxed" to "That upgrade is at its top level"
    )

    @Composable
    override fun GameScreen(game: GameDoc, myUid: String, onSubmit: (String) -> Unit) {
        val state = remember(game.stateJson) { SpiceJson.json.decodeFromString<SpiceState>(game.stateJson) }
        val oppUid = state.opponentOf(myUid)
        val oppName = game.opponentOf(myUid)?.displayName ?: "Opponent"
        val me = state.traders.getValue(myUid)
        val opp = state.traders.getValue(oppUid)
        val myTurn = game.isMyTurn(myUid)

        var action by remember(game.stateJson) { mutableStateOf<String?>(null) }
        var exploreTile by remember(game.stateJson) { mutableStateOf<Int?>(null) }
        // Hand moves planned this turn: caravan index to the squares it steps onto.
        var handMoves by remember(game.stateJson) { mutableStateOf(mapOf<Int, List<Int>>()) }
        var selectedCaravan by remember(game.stateJson) { mutableStateOf<Int?>(null) }
        var submitted by remember(game.stateJson) { mutableStateOf(false) }

        val canAct = myTurn && !submitted && !state.complete
        val moves = handMoves.map { (i, path) -> CaravanMove(i, path) }
        // Where the caravans end up this turn, with auto-runs, so the board and the cost show the plan.
        val planned = if (canAct) SpiceRules.move(state, myUid, moves).state ?: state else state
        val plannedMe = planned.traders.getValue(myUid)

        val claimable = remember(state) { SpiceRules.claimable(state, myUid).map { it.id }.toSet() }
        val selectedStart = selectedCaravan?.let { me.caravans.getOrNull(it) }?.let { state.positionOf(myUid, it) }
        val reachable = selectedStart?.let { SpiceRules.reachable(state, myUid, it) } ?: emptySet()
        val pendingTile = exploreTile.takeIf { action == SpiceContent.EXPLORE }
        val cost = action?.let { SpiceRules.cost(state, myUid, it, pendingTile) }
        val kinds = if (action == SpiceContent.MONUMENT) SpiceContent.monumentKinds(me.monuments) else 0
        val payment = cost?.let { SpiceRules.suggestPayment(plannedMe, it, kinds) }
        val turn = action?.let { SpiceTurn(it, pendingTile, payment ?: emptyMap(), moves) }
        val outcome = turn?.let { SpiceRules.play(state, myUid, it) }

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (state.complete) "Final hour reached" else "Hour ${state.hour} of ${state.totalHours}",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    statusText(game, state, myUid, myTurn, submitted),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (myTurn) PixelPalette.primary else PixelPalette.text
                )
                Text(
                    "Monuments: you ${me.monuments} - ${opp.monuments} $oppName",
                    style = MaterialTheme.typography.titleMedium,
                    color = PixelPalette.secondary
                )
            }

            val lit = if (selectedCaravan != null) reachable else claimable
            Board(planned, myUid, lit, pendingTile, canAct) { id ->
                val caravan = selectedCaravan
                if (caravan != null && selectedStart != null) {
                    if (id in reachable) {
                        SpiceRules.path(state, myUid, selectedStart, id)?.let { handMoves = handMoves + (caravan to it) }
                    }
                    selectedCaravan = null
                } else if (id in claimable) {
                    action = SpiceContent.EXPLORE
                    exploreTile = id
                }
            }

            Panel("YOUR SPICE (worth ${plannedMe.stockValue()})") {
                if (plannedMe.stock.isEmpty()) Text("None yet", style = MaterialTheme.typography.bodyMedium)
                for ((spice, units) in plannedMe.stock.entries.sortedBy { it.key.ordinal }) {
                    Text(
                        "$units ${name(spice)}  (${spice.price} each)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tierColor(spice)
                    )
                }
                if (planned.lastDeliveries.isNotEmpty()) {
                    val mine = planned.lastDeliveries.filter { it.uid == myUid }
                    val theirs = planned.lastDeliveries.filter { it.uid == oppUid }
                    Text(
                        (if (canAct) "This turn" else "Last turn") + ": you +" + describe(sum(mine)) +
                            ", $oppName +" + describe(sum(theirs)),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Panel("CARAVANS: ${level(SpiceContent.caravanNames, me.caravans.size - 1)}") {
                Text(
                    "${level(SpiceContent.loadNames, me.loadLevel)} carry ${me.capacity} | " +
                        "${level(SpiceContent.camelNames, me.camelLevel)} move ${me.moves} squares a turn",
                    style = MaterialTheme.typography.labelMedium
                )
                plannedMe.caravans.forEachIndexed { i, caravan ->
                    val how = when {
                        i in handMoves -> " (moved by you)"
                        caravan.route != null -> " (auto-run)"
                        else -> ""
                    }
                    Text(
                        "C${i + 1}: ${caravanText(planned, myUid, caravan)}$how",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth()
                            .border(1.dp, if (selectedCaravan == i) PixelPalette.secondary else Color.Transparent)
                            .clickable(enabled = canAct && i < me.caravans.size) {
                                selectedCaravan = if (selectedCaravan == i) null else i
                            }
                            .padding(4.dp)
                    )
                }
                val selected = selectedCaravan
                if (selected != null) {
                    Text("Tap a lit square to move C${selected + 1} there", style = MaterialTheme.typography.labelMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice("Stay put", selected = false, enabled = canAct, modifier = Modifier.weight(1f)) {
                            handMoves = handMoves + (selected to emptyList())
                            selectedCaravan = null
                        }
                        Choice("Auto-run", selected = false, enabled = canAct && selected in handMoves, modifier = Modifier.weight(1f)) {
                            handMoves = handMoves - selected
                            selectedCaravan = null
                        }
                    }
                } else {
                    Text(
                        "Caravans fill up on your tiles and unload at home. Once filled at a tile they keep " +
                            "running there on their own. Tap one to move it yourself.",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (game.status == GameStatus.ACTIVE && !state.complete) {
                Panel("ACTION (one per hour)") {
                    val monumentCost = SpiceContent.monumentCost(me.monuments)
                    val options = listOf(
                        SpiceContent.EXPLORE to "Explore\ntap a lit tile",
                        SpiceContent.MONUMENT to "${SpiceContent.monumentName(me.monuments)}\n$monumentCost, ${SpiceContent.monumentKinds(me.monuments)} spices",
                        SpiceContent.HIRE to upgradeLabel(me, SpiceContent.HIRE, SpiceContent.caravanNames, me.caravans.size),
                        SpiceContent.LOADS to upgradeLabel(me, SpiceContent.LOADS, SpiceContent.loadNames, me.loadLevel + 1),
                        SpiceContent.CAMELS to upgradeLabel(me, SpiceContent.CAMELS, SpiceContent.camelNames, me.camelLevel + 1),
                        SpiceContent.WAIT to "Wait\nno action"
                    )
                    for (row in options.chunked(2)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for ((id, label) in row) {
                                Choice(label, selected = action == id, enabled = canAct, modifier = Modifier.weight(1f)) {
                                    action = id
                                    selectedCaravan = null
                                }
                            }
                        }
                    }
                }

                Panel("CONFIRM") {
                    val summary = when {
                        turn == null -> "Choose an action above"
                        action == SpiceContent.EXPLORE && pendingTile == null -> "Tap a lit tile on the map"
                        outcome?.state == null -> errorText[outcome?.errors?.firstOrNull()] ?: "Not allowed: ${outcome?.errors?.firstOrNull()}"
                        cost == 0 -> "No cost"
                        else -> "Cost $cost. You pay ${describe(payment ?: emptyMap())}"
                    }
                    Text(summary, style = MaterialTheme.typography.bodyMedium)
                    Choice(
                        if (submitted) "Sent" else "END TURN",
                        selected = false,
                        enabled = canAct && outcome?.state != null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        submitted = true
                        onSubmit(SpiceJson.json.encodeToString(turn!!))
                    }
                }
            }

            Panel(oppName.uppercase()) {
                Text(
                    "${opp.monuments} monuments | spice worth ${opp.stockValue()}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "${level(SpiceContent.caravanNames, opp.caravans.size - 1)} (${opp.caravans.size}), " +
                        "${level(SpiceContent.loadNames, opp.loadLevel)}, ${level(SpiceContent.camelNames, opp.camelLevel)}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }

    private fun caravanText(state: SpiceState, uid: String, caravan: Caravan): String {
        val where = caravan.at?.let { at -> state.tiles[at].spice?.let { "on ${name(it)}" } ?: "on the road" } ?: "at home"
        val carrying = if (caravan.load > 0) {
            val spice = caravan.from?.let { state.tiles[it].spice }
            ", carrying ${caravan.load} ${spice?.let { name(it) } ?: ""}".trimEnd()
        } else {
            ", empty"
        }
        val route = caravan.route?.let { tile ->
            val spice = state.tiles[tile].spice?.let { name(it) } ?: "?"
            val turns = SpiceRules.runTurns(state, uid, tile)
            "; runs $spice" + (turns?.let { " every ${formatTurns(it)}" } ?: ", route blocked")
        } ?: ""
        return where + carrying + route
    }

    private fun formatTurns(turns: Double): String {
        val whole = turns.toInt()
        return if (turns == whole.toDouble()) {
            if (whole == 1) "turn" else "$whole turns"
        } else {
            "${(turns * 10).toInt() / 10.0} turns"
        }
    }

    private fun level(names: List<String>, index: Int): String = names[index.coerceIn(0, names.size - 1)]

    private fun upgradeLabel(trader: Trader, action: String, names: List<String>, nextIndex: Int): String {
        val cost = SpiceRules.upgradeCost(trader, action) ?: return "${names.last()}\ntop level"
        return "${names[nextIndex]}\n$cost"
    }

    private fun sum(deliveries: List<Delivery>): Map<Spice, Int> =
        deliveries.groupBy { it.spice }.mapValues { entry -> entry.value.sumOf { it.units } }

    private fun statusText(game: GameDoc, state: SpiceState, myUid: String, myTurn: Boolean, submitted: Boolean): String = when {
        game.status == GameStatus.FORFEITED && game.winnerUid == myUid -> "Opponent forfeited - you win!"
        game.status == GameStatus.FORFEITED -> "Forfeited - you lose"
        state.complete && state.winner == myUid -> "You win!"
        state.complete && state.winner == null -> "A draw"
        state.complete -> "You lose"
        submitted -> "Turn sent..."
        myTurn -> "Your turn"
        else -> "Waiting for opponent..."
    }

    /** The map, with each player's caravans where they stand in [state] (C for yours, T for theirs). */
    @Composable
    private fun Board(
        state: SpiceState,
        myUid: String,
        lit: Set<Int>,
        pendingTile: Int?,
        enabled: Boolean,
        onTap: (Int) -> Unit
    ) {
        val oppUid = state.opponentOf(myUid)
        fun markers(uid: String, prefix: String, tile: Int): String =
            state.traders.getValue(uid).caravans.mapIndexedNotNull { i, c ->
                if (state.positionOf(uid, c) != tile) null else "$prefix${i + 1}" + if (c.load > 0) "*" else ""
            }.joinToString(" ")

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (y in 0 until SpiceContent.SIZE) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (x in 0 until SpiceContent.SIZE) {
                        val tile = state.tiles[y * SpiceContent.SIZE + x]
                        val mine = tile.owner == myUid
                        val fill = when {
                            tile.owner == null -> PixelPalette.surface
                            mine -> PixelPalette.primary.copy(alpha = 0.25f)
                            else -> PixelPalette.danger.copy(alpha = 0.25f)
                        }
                        val edge = when {
                            tile.id == pendingTile -> PixelPalette.secondary
                            enabled && tile.id in lit -> PixelPalette.accent
                            else -> Color.Transparent
                        }
                        val top = when (tile.kind) {
                            SpiceContent.HOME -> if (mine) "YOU" else "FOE"
                            SpiceContent.OASIS_KIND -> "OASIS"
                            else -> if (tile.faceUp) abbreviations.getValue(tile.spice!!) else "?"
                        }
                        val ours = markers(myUid, "C", tile.id)
                        val theirs = markers(oppUid, "T", tile.id)
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f).background(fill).border(2.dp, edge)
                                .clickable(enabled = enabled) { onTap(tile.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    top,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tile.spice?.takeIf { tile.faceUp }?.let { tierColor(it) } ?: PixelPalette.text
                                )
                                if (tile.faceUp && tile.spice != null) {
                                    Text("${tile.spice!!.price}", style = MaterialTheme.typography.labelMedium)
                                }
                                if (ours.isNotEmpty()) {
                                    Text(ours, style = MaterialTheme.typography.labelMedium, color = PixelPalette.primary)
                                }
                                if (theirs.isNotEmpty()) {
                                    Text(theirs, style = MaterialTheme.typography.labelMedium, color = PixelPalette.danger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Panel(title: String, content: @Composable () -> Unit) {
        Column(
            modifier = Modifier.fillMaxWidth().background(PixelPalette.surface).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = PixelPalette.secondary)
            content()
        }
    }

    @Composable
    private fun Choice(label: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
        Box(
            modifier = modifier
                .background(PixelPalette.background)
                .border(
                    2.dp,
                    when {
                        selected -> PixelPalette.secondary
                        enabled -> PixelPalette.primary
                        else -> PixelPalette.surface
                    }
                )
                .clickable(enabled = enabled, onClick = onClick)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                color = if (enabled || selected) PixelPalette.text else PixelPalette.text.copy(alpha = 0.4f)
            )
        }
    }
}
