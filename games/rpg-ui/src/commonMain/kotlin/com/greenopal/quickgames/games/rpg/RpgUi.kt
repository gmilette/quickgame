package com.greenopal.quickgames.games.rpg

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.greenopal.quickgames.core.engine.SeededRng
import com.greenopal.quickgames.core.model.GameDoc
import com.greenopal.quickgames.core.model.GameStatus
import com.greenopal.quickgames.core.model.GameType
import com.greenopal.quickgames.core.ui.GameUi
import com.greenopal.quickgames.core.ui.LocalSettings
import com.greenopal.quickgames.core.ui.PixelImage
import com.greenopal.quickgames.core.ui.PixelPalette
import kotlinx.coroutines.delay

private const val REPLAY_STEP_MILLIS = 450L
private const val WIN_CHANCE_SAMPLES = 200

object RpgUi : GameUi {
    override val gameType = GameType.MINI_RPG

    override val help = listOf(
        "Fight your way to the castle in the middle of the map before your rival does.",
        "Each turn, follow a glowing road to the next place. Tap it to go there. Beat the monster to move in, " +
            "or lose and be driven back with half your HP. Safe places restore all your HP.",
        "Drag a big map to look around, or tap the small map in its corner to jump. Tap any monster to scout it.",
        "Herbs heal you by themselves when your HP runs low.",
        "The castle's guardian keeps its wounds when it wins, so your rival can finish what you started. " +
            "Beating it heals you, gives you +${RpgContent.CASTLE_DEFENSE} Defense and starts the final battle.",
        "The final battle also starts when the turns run out. Whoever wins it wins the game."
    )

    @Composable
    override fun GameScreen(game: GameDoc, myUid: String, onSubmit: (String) -> Unit) {
        val state = remember(game.stateJson) { RpgJson.json.decodeFromString<RpgState>(game.stateJson) }
        val opponentUid = state.heroes.keys.firstOrNull { it != myUid } ?: myUid
        val names = remember(game.players, myUid) {
            game.players.associate { it.uid to if (it.uid == myUid) "You" else it.displayName }
        }
        val me = state.heroes[myUid] ?: return
        val opponent = state.heroes.getValue(opponentUid)
        val myTurn = game.isMyTurn(myUid)
        val map = state.map
        if (map == null || state.places.size != map.sites.size) {
            Text(
                "This game was started on an older map, so it can't be continued. Resign and start a new one.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(12.dp)
            )
            return
        }

        var selected by remember(state.pickIndex) { mutableStateOf<Int?>(null) }
        var boonChoices by remember(state.pickIndex) { mutableStateOf(mapOf<Int, String>()) }
        var lootDecision by remember(state.pickIndex) { mutableStateOf<String?>(null) }
        var submitted by remember(state.pickIndex) { mutableStateOf(false) }
        // The final battle waits behind an "are you ready?" pop-up, and the result stays hidden until then.
        var readyForFinal by remember { mutableStateOf(false) }

        val choicesComplete = boonChoices.size == me.pendingOffers.size &&
            (me.pendingLoot == null || lootDecision != null)

        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (state.finalBattle != null && !readyForFinal && game.status != GameStatus.FORFEITED) {
                    "The journey is over"
                } else {
                    statusText(game, state, myUid, myTurn, names[opponentUid] ?: "Opponent")
                },
                style = MaterialTheme.typography.titleMedium,
                color = if (myTurn) PixelPalette.primary else PixelPalette.text
            )
            // Picked boons and loot count straight away: your panel shows the hero with them applied.
            val boonsPicked = me.pendingOffers.isNotEmpty() && boonChoices.size == me.pendingOffers.size
            val shownMe = remember(me, boonChoices, lootDecision) {
                var hero = me
                if (boonsPicked) {
                    hero = Progression.applyBoons(hero, me.pendingOffers.indices.map { boonChoices.getValue(it) })
                        .copy(pendingOffers = emptyList())
                }
                if (lootDecision != null) hero = Progression.resolveLoot(hero, lootDecision, SeededRng(1L))
                hero
            }
            val finalBattle = state.finalBattle
            // Until the final battle has played, show HP as it was before it, not the outcome.
            fun beforeFinal(uid: String, hero: Hero): Hero =
                if (finalBattle == null || readyForFinal) hero else hero.copy(hp = finalBattle.startHp[uid] ?: hero.hp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroPanel("You", beforeFinal(myUid, shownMe), mine = true, Modifier.weight(1f))
                HeroPanel(names[opponentUid] ?: "Opponent", beforeFinal(opponentUid, opponent), mine = false, Modifier.weight(1f))
            }
            if (finalBattle != null && readyForFinal) {
                key("final") { FinalBattleScene(finalBattle, me, opponent, myUid, names) }
            }

            // Your own new fights play over the map as they come in, one after another. The
            // opponent's don't play by themselves; tap a cleared place to watch its fight.
            val encounter = state.lastEncounter
            val pickAtOpen = remember { encounter?.pickIndex }
            var fightQueue by remember { mutableStateOf(listOf<Encounter>()) }
            LaunchedEffect(encounter?.pickIndex) {
                if (encounter != null && encounter.uid == myUid && encounter.pickIndex != pickAtOpen &&
                    fightQueue.none { it.pickIndex == encounter.pickIndex }
                ) {
                    fightQueue = fightQueue + encounter
                }
            }
            val playing = fightQueue.firstOrNull()
            // Heroes set off once no fight or choice covers the map, so you see them walk.
            var shownPositions by remember { mutableStateOf(state.positions) }
            val choosing = myTurn && !choicesComplete
            LaunchedEffect(state.positions, fightQueue.isEmpty(), choosing) {
                if (fightQueue.isEmpty() && !choosing) shownPositions = state.positions
            }

            // The map stays up after the hunt until the player is ready for the final battle.
            val hunting = state.phase == "hunt" && game.status == GameStatus.ACTIVE
            if (hunting || (finalBattle != null && !readyForFinal)) {
                // After your fight, pop-ups over the map ask for each level-up boon, then what to do
                // with any loot. Each closes as soon as you choose.
                val nextOffer = me.pendingOffers.indices.firstOrNull { it !in boonChoices }
                val lootToDecide = me.pendingLoot?.takeIf { lootDecision == null }
                val place = selected?.let { state.places[it] }
                val moves = if (hunting && myTurn && !submitted) state.movesFor(myUid) else emptyList()
                fun watchFight(placeId: Int) {
                    state.encounterAt(placeId)?.let { fightQueue = listOf(it) }
                }
                fun travel(placeId: Int) {
                    submitted = true
                    val turn = HuntTurn(
                        placeId = placeId,
                        boonChoices = me.pendingOffers.indices.map { boonChoices.getValue(it) },
                        lootDecision = if (me.pendingLoot != null) lootDecision else null
                    )
                    onSubmit(RpgJson.json.encodeToString(turn))
                }
                Box(Modifier.fillMaxWidth()) {
                    WorldMap(
                        map, state, myUid, shownPositions, moves, selected,
                        onTap = { id ->
                            // Taps on the blank parts of a pop-up reach the map under it: ignore them.
                            val covered = playing != null || choosing || place != null || finalBattle != null
                            when {
                                covered -> Unit
                                state.places[id].guard() != null || id in moves -> selected = id
                                // Nothing to decide at a cleared place out of reach: just show its fight.
                                else -> watchFight(id)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (playing != null) {
                        key(playing.pickIndex) {
                            EncounterScene(playing, state, myUid, names, Modifier.matchParentSize()) {
                                fightQueue = fightQueue.drop(1)
                            }
                        }
                    } else if (finalBattle != null) {
                        val holder = finalBattle.castleHolder
                        FinalBattleReadyPopup(
                            opponentName = names[opponentUid] ?: "Opponent",
                            castleHolder = holder?.let { names[it] ?: "Opponent" },
                            modifier = Modifier.matchParentSize()
                        ) { readyForFinal = true }
                    } else if (myTurn && nextOffer != null) {
                        BoonPopup(
                            offer = me.pendingOffers[nextOffer],
                            remaining = me.pendingOffers.size - boonChoices.size,
                            modifier = Modifier.matchParentSize()
                        ) { boonChoices = boonChoices + (nextOffer to it) }
                    } else if (myTurn && lootToDecide != null) {
                        LootPopup(me, lootToDecide, Modifier.matchParentSize()) { lootDecision = it }
                    } else if (place != null) {
                        val monster = place.guard()
                        if (monster != null) {
                            val preview = remember(me, boonChoices, lootDecision, choicesComplete) {
                                if (choicesComplete) previewHero(me, boonChoices, lootDecision) else me
                            }
                            val winChance = remember(preview, place) { winChance(preview, place) }
                            AttackPopup(
                                name = map.sites[place.id].name,
                                place = place,
                                monster = monster,
                                winChance = winChance,
                                blockedReason = when {
                                    submitted -> null
                                    !myTurn -> "Wait for your turn"
                                    place.id !in moves -> "No road leads here from where you stand"
                                    else -> null
                                },
                                submitted = submitted,
                                modifier = Modifier.matchParentSize(),
                                onBack = { selected = null }
                            ) { travel(place.id) }
                        } else {
                            RestPopup(
                                name = map.sites[place.id].name,
                                hasFight = state.encounterAt(place.id) != null,
                                submitted = submitted,
                                modifier = Modifier.matchParentSize(),
                                onBack = { selected = null },
                                onWatch = { watchFight(place.id) }
                            ) { travel(place.id) }
                        }
                    }
                }
            }
        }
    }

    private fun statusText(game: GameDoc, state: RpgState, myUid: String, myTurn: Boolean, opponentName: String): String {
        val left = state.turnsLeft(myUid)
        val turnsLeft = if (left == 1) "1 turn left" else "$left turns left"
        return when {
            game.status == GameStatus.FORFEITED && game.winnerUid == myUid -> "Opponent forfeited - you win!"
            game.status == GameStatus.FORFEITED -> "Forfeited - you lose"
            state.winner == myUid -> "You won the final battle!"
            state.winner != null -> "$opponentName won the final battle"
            myTurn -> "Your move - $turnsLeft"
            else -> "Waiting for $opponentName - you have $turnsLeft"
        }
    }

    private fun previewHero(hero: Hero, boonChoices: Map<Int, String>, lootDecision: String?): Hero {
        val withBoons = Progression.applyBoons(hero, hero.pendingOffers.indices.map { boonChoices.getValue(it) })
        return Progression.resolveLoot(withBoons, lootDecision, SeededRng(1L)).copy(pendingOffers = emptyList())
    }

    private fun winChance(hero: Hero, place: Place): Int {
        var wins = 0
        for (sample in 1..WIN_CHANCE_SAMPLES) {
            val outcome = Combat.fight(
                Combatant.ofHero("hero", hero),
                place.guardCombatant() ?: return 100,
                SeededRng(sample * 7919L),
                finalBattle = false
            )
            if (outcome.winner == "hero") wins += 1
        }
        return wins * 100 / WIN_CHANCE_SAMPLES
    }

    @Composable
    private fun HeroPanel(name: String, hero: Hero, mine: Boolean, modifier: Modifier) {
        val stats = Stats.effective(hero)
        val nextXp = RpgContent.xpThresholds.getOrNull(hero.level - 1)
        Column(modifier.background(PixelPalette.surface).padding(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!mine) HeroPortrait(hero, mine)
                Column(Modifier.weight(1f)) {
                    Text("$name  Lv ${hero.level}", style = MaterialTheme.typography.titleMedium, color = PixelPalette.secondary)
                    Text("HP ${hero.hp}/${hero.maxHp}", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (nextXp != null) "XP ${hero.xp}/$nextXp" else "XP ${hero.xp} (max level)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (mine) HeroPortrait(hero, mine)
            }
            Text("Atk ${stats.attack}  Def ${stats.defense}  Agi ${stats.agility}", style = MaterialTheme.typography.bodyMedium)
            for (slot in RpgContent.slots) {
                val item = hero.itemIn(slot)
                Text(
                    if (item != null) RpgContent.itemLabel(item) else "- no ${slot.lowercase()} -",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item != null) PixelPalette.text else PixelPalette.text.copy(alpha = 0.4f)
                )
            }
            Text("Herbs ${hero.herbs}", style = MaterialTheme.typography.labelMedium)
            if (hero.boons.isNotEmpty()) {
                val boons = hero.boons.groupingBy { it }.eachCount().entries.joinToString(", ") { (id, count) ->
                    val boonName = RpgContent.boonsById.getValue(id).name
                    if (count > 1) "$boonName x$count" else boonName
                }
                Text(boons, style = MaterialTheme.typography.labelMedium, color = PixelPalette.accent)
            }
        }
    }

    /** The hero in their current gear, on the inner edge of their panel so the two face each other. */
    @Composable
    private fun HeroPortrait(hero: Hero, mine: Boolean) {
        PixelImage(HeroImages.get(hero, mine), Modifier.size(56.dp).background(PixelPalette.background))
    }

    /** A safe place one road away: go there to rest, or watch the fight that cleared it. */
    @Composable
    private fun RestPopup(
        name: String,
        hasFight: Boolean,
        submitted: Boolean,
        modifier: Modifier,
        onBack: () -> Unit,
        onWatch: () -> Unit,
        onGo: () -> Unit
    ) {
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.95f))
                .border(2.dp, PixelPalette.primary)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = PixelPalette.primary, textAlign = TextAlign.Center)
            Text(
                "It is safe here. Going there takes your turn and restores all your HP.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            if (hasFight) {
                ActionButton("WATCH THE FIGHT", enabled = !submitted, selected = false, modifier = Modifier.fillMaxWidth(), onClick = onWatch)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("BACK", enabled = !submitted, selected = false, modifier = Modifier.weight(1f), onClick = onBack)
                ActionButton(
                    if (submitted) "WALKING..." else "GO AND REST",
                    enabled = !submitted,
                    selected = false,
                    modifier = Modifier.weight(2f),
                    onClick = onGo
                )
            }
        }
    }

    /**
     * The monster you tapped, over the map: portrait, stats, reward and your chance to win, with
     * ATTACK and BACK. [blockedReason] explains why you can't attack yet.
     */
    @Composable
    private fun AttackPopup(
        name: String,
        place: Place,
        monster: MonsterDef,
        winChance: Int,
        blockedReason: String?,
        submitted: Boolean,
        modifier: Modifier,
        onBack: () -> Unit,
        onAttack: () -> Unit
    ) {
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.95f))
                .border(2.dp, tierColor(monster.tier))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = PixelPalette.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(96.dp).background(PixelPalette.surface).border(2.dp, tierColor(monster.tier))) {
                    PixelImage(MonsterImages[monster.id], Modifier.fillMaxSize().padding(4.dp))
                    TierPips(monster.tier, Modifier.align(Alignment.TopStart).padding(3.dp))
                }
                MonsterStats(monster, place.wounds, winChance, Modifier.weight(1f))
            }
            Text(
                blockedReason ?: if (place.isCastle) {
                    "Win and you are healed, and the final battle starts with +${RpgContent.CASTLE_DEFENSE} Def for you. " +
                        "Lose and you are driven back with half your HP, but its wounds stay, for your rival too."
                } else {
                    "Lose and you are driven back with half your HP."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = PixelPalette.secondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton("BACK", enabled = !submitted, selected = false, modifier = Modifier.weight(1f), onClick = onBack)
                ActionButton(
                    if (submitted) "FIGHTING..." else "ATTACK",
                    enabled = blockedReason == null && !submitted,
                    selected = false,
                    modifier = Modifier.weight(2f),
                    onClick = onAttack
                )
            }
        }
    }

    @Composable
    private fun MonsterStats(monster: MonsterDef, wounds: Int, winChance: Int, modifier: Modifier) {
        Column(modifier) {
            Text(
                "${monster.name}  (tier ${monster.tier})",
                style = MaterialTheme.typography.titleMedium,
                color = tierColor(monster.tier)
            )
            val hp = if (wounds > 0) "${monster.maxHp - wounds}/${monster.maxHp}" else "${monster.maxHp}"
            Text(
                "HP $hp  Atk ${monster.attack}  Def ${monster.defense}  Agi ${monster.agility}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (wounds > 0) {
                Text("Wounded in an earlier attack", style = MaterialTheme.typography.bodyMedium, color = PixelPalette.primary)
            }
            RpgContent.quirkDescription(monster)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = PixelPalette.danger)
            }
            Text("Reward: ${monster.xp} XP and a tier ${monster.tier} item", style = MaterialTheme.typography.bodyMedium)
            Text(
                "Your chance to win: about $winChance%",
                style = MaterialTheme.typography.bodyLarge,
                color = if (winChance >= 60) PixelPalette.primary else PixelPalette.danger
            )
        }
    }

    /** A level-up offer over the map. Tapping a boon picks it and closes the pop-up. */
    @Composable
    private fun BoonPopup(offer: List<String>, remaining: Int, modifier: Modifier, onChoose: (String) -> Unit) {
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.95f))
                .border(2.dp, PixelPalette.secondary)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Text("LEVEL UP!", style = MaterialTheme.typography.titleLarge, color = PixelPalette.secondary)
            Text(
                "Choose a boon. Levelling up also heals you fully." +
                    if (remaining > 1) "\n$remaining boons to choose." else "",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            for (boonId in offer) {
                val boon = RpgContent.boonsById.getValue(boonId)
                ActionButton(
                    label = "${boon.name}: ${boon.description}",
                    enabled = true,
                    selected = false,
                    modifier = Modifier.fillMaxWidth()
                ) { onChoose(boonId) }
            }
        }
    }

    /** Loot found in the last fight, over the map. Tapping EQUIP or SELL decides and closes it. */
    @Composable
    private fun LootPopup(hero: Hero, loot: Item, modifier: Modifier, onDecide: (String) -> Unit) {
        val slot = RpgContent.itemsById.getValue(loot.archetype).slot
        val current = hero.itemIn(slot)
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.95f))
                .border(2.dp, PixelPalette.secondary)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
        ) {
            Text("LOOT!", style = MaterialTheme.typography.titleLarge, color = PixelPalette.secondary)
            Text(
                "Found ${RpgContent.itemLabel(loot)}\n${RpgContent.itemEffects(loot)}",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Text(
                if (current != null) {
                    "Wearing ${RpgContent.itemLabel(current)}\n${RpgContent.itemEffects(current)}"
                } else {
                    "Nothing in this slot yet"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = PixelPalette.text.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )
            val oldXp = current?.let { RpgContent.convertXpByTier[it.tier - 1] } ?: 0
            ActionButton(
                if (current != null) "EQUIP (old one sold for +$oldXp XP)" else "EQUIP",
                enabled = true,
                selected = false,
                modifier = Modifier.fillMaxWidth()
            ) { onDecide("EQUIP") }
            ActionButton(
                "SELL IT (+${RpgContent.convertXpByTier[loot.tier - 1]} XP)",
                enabled = true,
                selected = false,
                modifier = Modifier.fillMaxWidth()
            ) { onDecide("CONVERT") }
        }
    }

    /** One side of a battle scene. */
    private class Fighter(val name: String, val image: ImageBitmap, val maxHp: Int, val startHp: Int)

    /** The last hunt fight, played over the map: hero on the left, monster on the right. */
    @Composable
    private fun EncounterScene(
        encounter: Encounter,
        state: RpgState,
        myUid: String,
        names: Map<String, String>,
        modifier: Modifier,
        onClose: () -> Unit
    ) {
        val place = state.places[encounter.placeId]
        val monster = place.monster() ?: RpgContent.monstersById.getValue(encounter.monsterId)
        val heroName = names[encounter.uid] ?: "Opponent"
        val hero = state.heroes.getValue(encounter.uid)
        val lines = encounter.turns.map { turn ->
            val actor = if (turn.actor == MONSTER_ACTOR) monster.name else heroName
            val target = if (turn.actor == MONSTER_ACTOR) heroName else monster.name
            turnLine(turn, actor, target)
        }
        BattleScene(
            title = "$heroName vs ${monster.name}",
            left = Fighter(
                heroName, HeroImages.get(hero, mine = encounter.uid == myUid, faceRight = true),
                encounter.heroMaxHp, encounter.heroStartHp
            ),
            right = Fighter(monster.name, MonsterImages[monster.id], monster.maxHp, monster.maxHp - encounter.monsterWounds),
            leftActs = { it.actor != MONSTER_ACTOR },
            turns = encounter.turns,
            lines = lines,
            result = encounterSummary(encounter, heroName, place.isCastle),
            won = encounter.won,
            modifier = modifier,
            onClose = onClose
        )
    }

    /** Shown over the map once the hunt is over, before the final battle plays. FIGHT! starts it. */
    @Composable
    private fun FinalBattleReadyPopup(
        opponentName: String,
        castleHolder: String?,
        modifier: Modifier,
        onReady: () -> Unit
    ) {
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.9f))
                .border(2.dp, PixelPalette.danger)
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
        ) {
            Text("THE FINAL BATTLE", style = MaterialTheme.typography.titleLarge, color = PixelPalette.danger)
            val how = when (castleHolder) {
                null -> "Night falls and nobody has taken the castle. You meet $opponentName before its gates."
                "You" -> "You have taken the castle! $opponentName storms the walls to throw you out."
                else -> "$castleHolder has taken the castle! Storm the walls and throw them out."
            }
            Text(
                "$how\nAre you ready?",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            ActionButton("FIGHT!", enabled = true, selected = false, modifier = Modifier.fillMaxWidth(), onClick = onReady)
        }
    }

    /** The final battle, in place of the map once the hunt is over: you on the left. */
    @Composable
    private fun FinalBattleScene(battle: FinalBattle, me: Hero, opponent: Hero, myUid: String, names: Map<String, String>) {
        val opponentUid = battle.startHp.keys.firstOrNull { it != myUid } ?: myUid
        val lines = battle.turns.map { turn ->
            val other = if (turn.actor == myUid) opponentUid else myUid
            turnLine(turn, names[turn.actor] ?: "Opponent", names[other] ?: "Opponent")
        }
        val won = battle.winner == myUid
        BattleScene(
            title = "THE FINAL BATTLE",
            left = Fighter("You", HeroImages.get(me, mine = true), me.maxHp, battle.startHp[myUid] ?: me.maxHp),
            right = Fighter(
                names[opponentUid] ?: "Opponent", HeroImages.get(opponent, mine = false),
                opponent.maxHp, battle.startHp[opponentUid] ?: opponent.maxHp
            ),
            leftActs = { it.actor == myUid },
            turns = battle.turns,
            lines = lines,
            result = if (won) "You are victorious!" else "${names[battle.winner] ?: "Opponent"} is victorious.",
            won = won,
            modifier = Modifier.fillMaxWidth(),
            onClose = null
        )
    }

    /** The stored AUTO tick box: whether fights play themselves. Off, each tap plays one round. */
    private const val AUTO_BATTLE_KEY = "rpg.autoBattle"

    /**
     * Plays a fight: both portraits with HP bars that drop as hits land, the one hit flashing red,
     * and the latest two lines of the log. With AUTO off, each tap plays a round (both sides act
     * once); with AUTO on, it plays itself and a tap skips to the end. Once it has ended, tap to
     * close (when [onClose] is given).
     */
    @Composable
    private fun BattleScene(
        title: String,
        left: Fighter,
        right: Fighter,
        leftActs: (BattleTurn) -> Boolean,
        turns: List<BattleTurn>,
        lines: List<String>,
        result: String,
        won: Boolean,
        modifier: Modifier,
        onClose: (() -> Unit)?
    ) {
        val settings = LocalSettings.current
        var autoBattle by remember { mutableStateOf(settings.getBoolean(AUTO_BATTLE_KEY, false)) }
        var shown by remember { mutableIntStateOf(0) }
        // Where the last step started, so every hit in a round flashes.
        var stepStart by remember { mutableIntStateOf(0) }
        val finished = shown >= turns.size
        LaunchedEffect(autoBattle) {
            while (autoBattle && shown < turns.size) {
                delay(REPLAY_STEP_MILLIS)
                stepStart = shown
                shown += 1
            }
        }
        fun nextRound() {
            var end = shown
            var leftActed = false
            var rightActed = false
            while (end < turns.size && !(leftActed && rightActed)) {
                if (leftActs(turns[end])) leftActed = true else rightActed = true
                end++
            }
            stepStart = shown
            shown = end
        }
        var leftHp = left.startHp
        var rightHp = right.startHp
        for (turn in turns.take(shown)) {
            if (leftActs(turn)) {
                leftHp = turn.actorHp
                rightHp = turn.targetHp
            } else {
                rightHp = turn.actorHp
                leftHp = turn.targetHp
            }
        }
        val hits = if (finished) emptyList() else turns.subList(stepStart, shown).filter { it.kind != "herb" && it.damage > 0 }
        val leftHit = hits.any { !leftActs(it) }
        val rightHit = hits.any { leftActs(it) }
        Column(
            modifier
                .background(PixelPalette.background.copy(alpha = 0.95f))
                .border(2.dp, PixelPalette.secondary)
                .clickable {
                    when {
                        finished -> onClose?.invoke()
                        autoBattle -> {
                            stepStart = turns.size
                            shown = turns.size
                        }
                        else -> nextRound()
                    }
                }
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = PixelPalette.secondary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FighterCard(left, leftHp, hit = leftHit, Modifier.weight(1f))
                Text(
                    "VS",
                    style = MaterialTheme.typography.titleLarge,
                    color = PixelPalette.secondary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                FighterCard(right, rightHp, hit = rightHit, Modifier.weight(1f))
            }
            // Every slot below keeps the same height from the first hit to the end, so the scene
            // never changes size: the log is always 3 lines, the result space is held until the end.
            Text(
                lines.take(shown).takeLast(2).joinToString("\n"),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                minLines = 3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                if (finished) result else "",
                style = MaterialTheme.typography.bodyLarge,
                color = resultColor(won),
                textAlign = TextAlign.Center,
                minLines = 3,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        !finished && autoBattle -> "tap to skip"
                        !finished && shown == 0 -> "tap to fight a round"
                        !finished -> "tap for the next round"
                        onClose != null -> "tap to close"
                        else -> ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = PixelPalette.text.copy(alpha = 0.5f),
                    modifier = Modifier.weight(1f)
                )
                AutoCheckbox(autoBattle) {
                    autoBattle = !autoBattle
                    settings.putBoolean(AUTO_BATTLE_KEY, autoBattle)
                }
            }
        }
    }

    /** The AUTO tick box in the corner of a battle. */
    @Composable
    private fun AutoCheckbox(autoBattle: Boolean, onToggle: () -> Unit) {
        Row(
            Modifier.clickable(onClick = onToggle).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier.size(18.dp).border(2.dp, PixelPalette.secondary).padding(4.dp)
                    .background(if (autoBattle) PixelPalette.secondary else Color.Transparent)
            )
            Text("AUTO", style = MaterialTheme.typography.labelLarge)
        }
    }

    @Composable
    private fun FighterCard(fighter: Fighter, hp: Int, hit: Boolean, modifier: Modifier) {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.size(72.dp)) {
                PixelImage(fighter.image, Modifier.fillMaxSize())
                if (hit) Box(Modifier.fillMaxSize().background(PixelPalette.danger.copy(alpha = 0.35f)))
            }
            Text(fighter.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            val fraction = (hp.coerceAtLeast(0).toFloat() / fighter.maxHp).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(8.dp).background(PixelPalette.surface)) {
                Box(
                    Modifier.fillMaxWidth(fraction).height(8.dp).background(
                        when {
                            fraction > 0.6f -> PixelPalette.primary
                            fraction > 0.3f -> PixelPalette.secondary
                            else -> PixelPalette.danger
                        }
                    )
                )
            }
            Text("HP ${hp.coerceAtLeast(0)}/${fighter.maxHp}", style = MaterialTheme.typography.labelMedium)
        }
    }


    private fun resultColor(won: Boolean): Color = if (won) PixelPalette.primary else PixelPalette.danger

    private fun turnLine(turn: BattleTurn, actor: String, target: String): String {
        val hit = if (actor == "You") "hit" else "hits"
        return when (turn.kind) {
            "herb" -> "$actor ${if (actor == "You") "eat" else "eats"} an herb. HP ${turn.actorHp}."
            "breath" -> "$actor breathes fire for ${turn.damage}!"
            else -> buildString {
                if (turn.critical) append("Excellent move! ")
                append("$actor $hit $target for ${turn.damage}.")
                if (turn.thorns > 0) append(" Thorns sting for ${turn.thorns}.")
            }
        }
    }

    private fun encounterSummary(encounter: Encounter, heroName: String, atCastle: Boolean): String {
        if (!encounter.won) {
            return "$heroName ${if (heroName == "You") "were" else "was"} defeated and driven back with half HP." +
                if (atCastle) " The guardian's wounds remain." else ""
        }
        return buildString {
            append(if (atCastle) "The castle is taken!" else "Victory!")
            append(" +${encounter.xpGained} XP.")
            encounter.dropItem?.let { item ->
                append(" Found ${RpgContent.itemLabel(item)}")
                append(if (encounter.autoEquipped) " (equipped)." else ".")
            }
            if (encounter.dropHerb) append(" Found an herb.")
            if (encounter.herbUsedAfter) append(" Ate an herb.")
            if (encounter.levelUps > 0) append(" LEVEL UP!")
        }
    }

    @Composable
    private fun ActionButton(label: String, enabled: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
        Box(
            modifier = modifier
                .background(if (selected) PixelPalette.primary.copy(alpha = 0.25f) else PixelPalette.background)
                .border(
                    width = 2.dp,
                    color = when {
                        selected -> PixelPalette.secondary
                        enabled -> PixelPalette.primary
                        else -> PixelPalette.surface
                    }
                )
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                color = if (enabled) PixelPalette.text else PixelPalette.text.copy(alpha = 0.4f)
            )
        }
    }
}
