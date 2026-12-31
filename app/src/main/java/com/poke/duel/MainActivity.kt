package com.poke.duel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

// ── Colors ────────────────────────────────────────────────────────────────────
private val BgDark    = Color(0xFF0D0D1A)
private val BgMid     = Color(0xFF151526)
private val CardBg    = Color(0xFF1E1E35)
private val AccentRed = Color(0xFFE53935)
private val Gold      = Color(0xFFFFD700)
private val TextMain  = Color(0xFFF0F0FF)
private val TextDim   = Color(0xFF7070A0)

private val AppTheme = darkColorScheme(
    primary          = AccentRed,
    secondary        = Gold,
    background       = BgDark,
    surface          = BgMid,
    surfaceVariant   = CardBg,
    onBackground     = TextMain,
    onSurface        = TextMain,
    onSurfaceVariant = TextDim,
)

fun typeColor(type: String): Color = when (type) {
    "fire"     -> Color(0xFFFF6B35)
    "water"    -> Color(0xFF5090D6)
    "grass"    -> Color(0xFF63BB5B)
    "electric" -> Color(0xFFF4D23C)
    "psychic"  -> Color(0xFFFA7179)
    "ice"      -> Color(0xFF74CEC0)
    "dragon"   -> Color(0xFF4A6DC4)
    "dark"     -> Color(0xFF7A6A8A)
    "fairy"    -> Color(0xFFEC8FE6)
    "fighting" -> Color(0xFFCE406A)
    "flying"   -> Color(0xFF89AAE3)
    "poison"   -> Color(0xFFB567CE)
    "ground"   -> Color(0xFFD97845)
    "rock"     -> Color(0xFFC5B78C)
    "bug"      -> Color(0xFF91C12F)
    "ghost"    -> Color(0xFF5269AD)
    "steel"    -> Color(0xFF5A8EA2)
    else       -> Color(0xFF919AA2)
}

// ── Game state ────────────────────────────────────────────────────────────────
enum class GamePhase { LOADING, BATTLE, ANIMATING, WIN, LOSE }

// ── Entry ─────────────────────────────────────────────────────────────────────
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = AppTheme) {
                Box(Modifier.fillMaxSize().background(BgDark)) { PokeDuelApp() }
            }
        }
    }
}

@Composable
fun PokeDuelApp() {
    var phase         by remember { mutableStateOf(GamePhase.LOADING) }
    var playerTeam    by remember { mutableStateOf<List<PokemonCard>>(emptyList()) }
    var aiTeam        by remember { mutableStateOf<List<PokemonCard>>(emptyList()) }
    var playerIdx     by remember { mutableIntStateOf(0) }
    var aiIdx         by remember { mutableIntStateOf(0) }
    var log           by remember { mutableStateOf<List<String>>(emptyList()) }
    var loadProgress  by remember { mutableIntStateOf(0) }
    var pendingAction by remember { mutableStateOf<BattleAction?>(null) }
    var round         by remember { mutableIntStateOf(1) }
    var needsReload   by remember { mutableStateOf(true) }

    // Load teams
    LaunchedEffect(needsReload) {
        if (!needsReload) return@LaunchedEffect
        phase = GamePhase.LOADING
        loadProgress = 0
        PokeRepo.reset()
        val all = mutableListOf<PokemonCard>()
        repeat(6) {
            val p = PokeRepo.fetchPokemon(PokeRepo.randomId())
            if (p != null) { all.add(p); loadProgress = all.size }
        }
        playerTeam = all.take(3)
        aiTeam     = all.drop(3)
        playerIdx  = 0
        aiIdx      = 0
        round      = 1
        log        = listOf(
            "Battle start!",
            "Go, ${playerTeam[0].name}!",
            "Foe sent out ${aiTeam[0].name}!"
        )
        needsReload = false
        phase = GamePhase.BATTLE
    }

    // Resolve round when player picks action
    LaunchedEffect(pendingAction) {
        val action = pendingAction ?: return@LaunchedEffect
        val player = playerTeam.getOrNull(playerIdx) ?: return@LaunchedEffect
        val ai     = aiTeam.getOrNull(aiIdx)         ?: return@LaunchedEffect

        val aiAct  = BattleEngine.aiDecide(ai, player)
        val result = BattleEngine.resolve(player, action, ai, aiAct)

        val newAiHp     = (ai.currentHp     - result.playerDmg).coerceAtLeast(0)
        val newPlayerHp = (player.currentHp - result.aiDmg    ).coerceAtLeast(0)
        aiTeam     = aiTeam.toMutableList().also     { it[aiIdx]     = ai.withHp(newAiHp)         }
        playerTeam = playerTeam.toMutableList().also { it[playerIdx] = player.withHp(newPlayerHp) }
        log        = result.log + log

        delay(900)

        var done = false

        if (aiTeam[aiIdx].isFainted) {
            log = listOf("${aiTeam[aiIdx].name} fainted!") + log
            delay(500)
            val next = aiIdx + 1
            if (next < aiTeam.size) {
                aiIdx = next
                log   = listOf("Foe sent out ${aiTeam[next].name}!") + log
            } else {
                phase = GamePhase.WIN; done = true
            }
        }

        if (!done && playerTeam[playerIdx].isFainted) {
            log = listOf("${playerTeam[playerIdx].name} fainted!") + log
            delay(500)
            val next = playerIdx + 1
            if (next < playerTeam.size) {
                playerIdx = next
                log       = listOf("Go, ${playerTeam[next].name}!") + log
            } else {
                phase = GamePhase.LOSE; done = true
            }
        }

        if (!done) {
            round++
            phase = GamePhase.BATTLE
        }
        pendingAction = null
    }

    when (phase) {
        GamePhase.LOADING -> LoadingScreen(loadProgress)
        GamePhase.BATTLE, GamePhase.ANIMATING -> {
            val player = playerTeam.getOrNull(playerIdx)
            val ai     = aiTeam.getOrNull(aiIdx)
            if (player != null && ai != null) {
                BattleScreen(
                    player     = player,
                    ai         = ai,
                    playerTeam = playerTeam,
                    aiTeam     = aiTeam,
                    log        = log,
                    round      = round,
                    animating  = phase == GamePhase.ANIMATING,
                    onAction   = { act ->
                        phase         = GamePhase.ANIMATING
                        pendingAction = act
                    }
                )
            }
        }
        GamePhase.WIN  -> GameOverScreen(true,  playerTeam, aiTeam) { needsReload = true }
        GamePhase.LOSE -> GameOverScreen(false, playerTeam, aiTeam) { needsReload = true }
    }
}

// ── Loading screen ────────────────────────────────────────────────────────────
@Composable
fun LoadingScreen(progress: Int) {
    val pulse by rememberInfiniteTransition(label = "p").animateFloat(
        0.85f, 1.05f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "a"
    )

    Box(Modifier.fillMaxSize().background(BgDark), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(96.dp).scale(pulse)) {
                Box(
                    Modifier.fillMaxSize().clip(CircleShape).background(
                        Brush.verticalGradient(listOf(AccentRed, AccentRed, Color(0xFF2A2A3A), Color(0xFF1A1A2A)))
                    ).border(3.dp, Color(0xFF555577), CircleShape)
                )
                Box(Modifier.width(96.dp).height(4.dp).align(Alignment.Center).background(Color(0xFF555577)))
                Box(
                    Modifier.size(26.dp).clip(CircleShape)
                        .background(Color(0xFF888899))
                        .border(3.dp, Color(0xFF555577), CircleShape)
                        .align(Alignment.Center)
                )
            }

            Spacer(Modifier.height(28.dp))
            Text("POKÉDUEL", fontSize = 34.sp, fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic, color = TextMain, letterSpacing = 3.sp)
            Spacer(Modifier.height(8.dp))
            Text("Summoning Pokémon… $progress / 6", fontSize = 13.sp,
                color = TextDim, fontStyle = FontStyle.Italic)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(6) { i ->
                    Box(
                        Modifier.size(12.dp).clip(CircleShape)
                            .background(if (i < progress) Gold else Color(0xFF2A2A3A))
                    )
                }
            }
        }
    }
}

// ── Battle screen ─────────────────────────────────────────────────────────────
@Composable
fun BattleScreen(
    player: PokemonCard, ai: PokemonCard,
    playerTeam: List<PokemonCard>, aiTeam: List<PokemonCard>,
    log: List<String>, round: Int, animating: Boolean,
    onAction: (BattleAction) -> Unit
) {
    Column(Modifier.fillMaxSize().background(BgDark)) {

        Box(
            Modifier.fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(BgMid, CardBg)))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("POKÉDUEL", fontSize = 16.sp, fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic, color = Gold, letterSpacing = 2.sp)
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(AccentRed.copy(.2f))
                        .padding(horizontal = 12.dp, vertical = 3.dp)
                ) {
                    Text("ROUND $round", fontSize = 11.sp, fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic, color = AccentRed, letterSpacing = 1.sp)
                }
            }
        }

        PokemonPanel(pokemon = ai,     team = aiTeam,     isPlayer = false, modifier = Modifier.weight(1f))

        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(
                Brush.horizontalGradient(listOf(Color.Transparent, AccentRed.copy(.5f)))))
            Text("  VS  ", fontSize = 12.sp, fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic, color = AccentRed, letterSpacing = 2.sp)
            Box(Modifier.weight(1f).height(1.dp).background(
                Brush.horizontalGradient(listOf(AccentRed.copy(.5f), Color.Transparent))))
        }

        PokemonPanel(pokemon = player, team = playerTeam, isPlayer = true,  modifier = Modifier.weight(1f))

        BattleLog(log, Modifier.height(100.dp))

        if (!animating) {
            ActionRow(onAction)
        } else {
            Box(
                Modifier.fillMaxWidth().height(72.dp).background(BgMid),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = AccentRed, strokeWidth = 2.dp)
                    Text("Resolving…", color = TextDim, fontStyle = FontStyle.Italic, fontSize = 13.sp)
                }
            }
        }
    }
}

// ── Pokémon panel ─────────────────────────────────────────────────────────────
@Composable
fun PokemonPanel(pokemon: PokemonCard, team: List<PokemonCard>, isPlayer: Boolean, modifier: Modifier) {
    val mainType = pokemon.types.firstOrNull() ?: "normal"
    val typeCol  = typeColor(mainType)
    val hpAnim   by animateFloatAsState(pokemon.hpRatio, tween(600), label = "hp")
    val hpColor  by animateColorAsState(
        when {
            hpAnim > 0.5f  -> Color(0xFF4CAF50)
            hpAnim > 0.25f -> Color(0xFFFF9800)
            else           -> Color(0xFFF44336)
        }, tween(300), label = "hpc"
    )
    val shakeX   = remember { Animatable(0f) }
    val prevHp   = remember { mutableIntStateOf(pokemon.currentHp) }

    LaunchedEffect(pokemon.currentHp) {
        if (pokemon.currentHp < prevHp.intValue) {
            repeat(3) {
                shakeX.animateTo(9f,  spring(Spring.DampingRatioHighBouncy))
                shakeX.animateTo(-9f, spring(Spring.DampingRatioHighBouncy))
            }
            shakeX.animateTo(0f, spring())
        }
        prevHp.intValue = pokemon.currentHp
    }

    Box(modifier.background(if (isPlayer) BgMid else BgDark)) {
        Box(Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(typeCol.copy(.07f), Color.Transparent))
        ))
        Row(Modifier.fillMaxSize().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isPlayer) {
                AsyncImage(
                    model = pokemon.spriteUrl,
                    contentDescription = pokemon.name,
                    modifier = Modifier.size(110.dp).scale(1f + shakeX.value * 0.001f)
                )
                Spacer(Modifier.width(12.dp))
                PokemonStats(pokemon, team, typeCol, hpAnim, hpColor, rightAligned = false, modifier = Modifier.weight(1f))
            } else {
                PokemonStats(pokemon, team, typeCol, hpAnim, hpColor, rightAligned = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(12.dp))
                AsyncImage(
                    model = pokemon.spriteUrl,
                    contentDescription = pokemon.name,
                    modifier = Modifier.size(110.dp).scale(1f + shakeX.value * 0.001f)
                )
            }
        }
    }
}

@Composable
private fun PokemonStats(
    pokemon: PokemonCard, team: List<PokemonCard>,
    typeCol: Color, hpAnim: Float, hpColor: Color,
    rightAligned: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (rightAligned) Arrangement.SpaceBetween else Arrangement.Start
        ) {
            if (rightAligned) {
                TeamDots(team)
                Spacer(Modifier.weight(1f))
                Text(
                    pokemon.name.uppercase(),
                    fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                    fontSize = 16.sp, color = TextMain, textAlign = TextAlign.End,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    pokemon.name.uppercase(),
                    fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                    fontSize = 16.sp, color = TextMain,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TeamDots(team)
            }
        }
        Spacer(Modifier.height(4.dp))
        TypeBadges(pokemon.types)
        Spacer(Modifier.height(8.dp))
        HpBar(pokemon.currentHp, pokemon.maxHp, hpAnim, hpColor)
        Spacer(Modifier.height(6.dp))
        StatRow("ATK", pokemon.attack,   "DEF", pokemon.defense, typeCol)
        Spacer(Modifier.height(3.dp))
        StatRow("SPA", pokemon.spAttack, "SPD", pokemon.speed,   typeCol)
    }
}

@Composable
fun TeamDots(team: List<PokemonCard>) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        team.forEach { p ->
            Box(
                Modifier.size(10.dp).clip(CircleShape)
                    .background(if (!p.isFainted) Gold else Color(0xFF2A2A3A))
            )
        }
    }
}

@Composable
fun TypeBadges(types: List<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        types.forEach { t ->
            Box(
                Modifier.clip(RoundedCornerShape(4.dp))
                    .background(typeColor(t).copy(.25f))
                    .border(1.dp, typeColor(t).copy(.6f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(t.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp, color = typeColor(t))
            }
        }
    }
}

@Composable
fun HpBar(current: Int, max: Int, ratio: Float, color: Color) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("HP", fontSize = 10.sp, fontWeight = FontWeight.Black,
                color = TextDim, letterSpacing = 1.sp)
            Text("$current / $max", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        }
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF2A2A3A))
        ) {
            Box(
                Modifier.fillMaxWidth(ratio).fillMaxSize().background(
                    Brush.horizontalGradient(listOf(color.copy(.8f), color))
                )
            )
        }
    }
}

@Composable
fun StatRow(l1: String, v1: Int, l2: String, v2: Int, accent: Color) {
    Row(Modifier.fillMaxWidth()) {
        Text("$l1 ", fontSize = 10.sp, fontWeight = FontWeight.Black,
            color = TextDim, letterSpacing = 1.sp)
        Text("$v1", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
        Spacer(Modifier.weight(1f))
        Text("$l2 ", fontSize = 10.sp, fontWeight = FontWeight.Black,
            color = TextDim, letterSpacing = 1.sp)
        Text("$v2", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent)
    }
}

// ── Battle log ────────────────────────────────────────────────────────────────
@Composable
fun BattleLog(log: List<String>, modifier: Modifier) {
    val listState = rememberLazyListState()
    LaunchedEffect(log.size) {
        if (log.isNotEmpty()) listState.animateScrollToItem(0)
    }
    Box(modifier.fillMaxWidth().background(BgMid)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(
            Brush.horizontalGradient(listOf(Color.Transparent, AccentRed.copy(.4f), Color.Transparent))))
        LazyColumn(
            state               = listState,
            modifier            = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(log.take(14)) { line ->
                Text(
                    "▸ $line",
                    fontSize   = 11.sp,
                    fontWeight = if (line.contains("⚡") || line.contains("💥")) FontWeight.Bold else FontWeight.Normal,
                    fontStyle  = FontStyle.Italic,
                    color      = when {
                        line.contains("⚡")                               -> Color(0xFFFFC107)
                        line.contains("💥")                               -> Color(0xFFFF5722)
                        line.contains("fainted")                          -> Color(0xFFF44336)
                        line.contains("Go,") || line.contains("sent out") -> Gold
                        else                                               -> TextDim
                    }
                )
            }
        }
    }
}

// ── Action buttons ────────────────────────────────────────────────────────────
@Composable
fun ActionRow(onAction: (BattleAction) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(CardBg).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionBtn("⚔", "ATTACK",  Color(0xFFE53935), Modifier.weight(1f)) { onAction(BattleAction.ATTACK)  }
        ActionBtn("✦", "SPECIAL", Color(0xFF8B5CF6), Modifier.weight(1f)) { onAction(BattleAction.SPECIAL) }
        ActionBtn("◈", "BRACE",   Color(0xFF0288D1), Modifier.weight(1f)) { onAction(BattleAction.BRACE)   }
    }
}

@Composable
fun ActionBtn(icon: String, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(.15f))
            .border(1.dp, color.copy(.5f), RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 18.sp, color = color)
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Black,
                letterSpacing = 1.sp, color = color.copy(.8f))
        }
    }
}

// ── Game over ─────────────────────────────────────────────────────────────────
@Composable
fun GameOverScreen(
    won: Boolean,
    playerTeam: List<PokemonCard>,
    aiTeam: List<PokemonCard>,
    onPlayAgain: () -> Unit
) {
    val titleScale = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        titleScale.animateTo(1.2f, tween(300))
        titleScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
    }
    val accent = if (won) Gold else AccentRed

    Box(Modifier.fillMaxSize().background(BgDark), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(accent.copy(.08f), Color.Transparent))
        ))
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (won) "VICTORY!" else "DEFEATED",
                fontSize     = 48.sp,
                fontWeight   = FontWeight.Black,
                fontStyle    = FontStyle.Italic,
                color        = accent,
                letterSpacing = 4.sp,
                modifier     = Modifier.scale(titleScale.value)
            )
            Text(
                if (won) "You defeated the AI trainer!" else "Your team was wiped out…",
                fontSize = 13.sp, color = TextDim, fontStyle = FontStyle.Italic,
                modifier = Modifier.padding(top = 6.dp, bottom = 28.dp)
            )

            Text("YOUR TEAM", fontSize = 10.sp, fontWeight = FontWeight.Black,
                letterSpacing = 2.sp, color = TextDim,
                modifier = Modifier.padding(bottom = 10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                playerTeam.forEach { p ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        AsyncImage(
                            model = p.spriteUrl,
                            contentDescription = p.name,
                            modifier = Modifier.size(72.dp).alpha(if (p.isFainted) 0.25f else 1f)
                        )
                        Spacer(Modifier.height(4.dp))
                        TypeBadges(listOf(p.types.firstOrNull() ?: "normal"))
                        Text(
                            p.name, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                            color = if (p.isFainted) TextDim else TextMain,
                            textAlign = TextAlign.Center,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text("${p.currentHp}/${p.maxHp} HP", fontSize = 8.sp, color = TextDim)
                    }
                }
            }

            Spacer(Modifier.height(32.dp))

            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(.15f))
                    .border(1.dp, accent, RoundedCornerShape(12.dp))
                    .clickable { onPlayAgain() }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "▶  PLAY AGAIN",
                    fontSize     = 16.sp,
                    fontWeight   = FontWeight.Black,
                    fontStyle    = FontStyle.Italic,
                    letterSpacing = 3.sp,
                    color        = accent
                )
            }
        }
    }
}
