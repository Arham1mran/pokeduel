package com.poke.duel

import kotlin.random.Random

enum class BattleAction { ATTACK, SPECIAL, BRACE }

data class RoundResult(
    val playerDmg: Int,
    val aiDmg: Int,
    val playerMult: Float,
    val aiMult: Float,
    val playerCrit: Boolean,
    val aiCrit: Boolean,
    val playerFirst: Boolean,
    val log: List<String>
)

object BattleEngine {

    private val chart = mapOf(
        "fire"     to mapOf("grass" to 2f, "ice" to 2f, "bug" to 2f, "steel" to 2f,
                            "water" to .5f, "fire" to .5f, "rock" to .5f, "dragon" to .5f),
        "water"    to mapOf("fire" to 2f, "ground" to 2f, "rock" to 2f,
                            "water" to .5f, "grass" to .5f, "dragon" to .5f),
        "grass"    to mapOf("water" to 2f, "ground" to 2f, "rock" to 2f,
                            "fire" to .5f, "grass" to .5f, "poison" to .5f,
                            "flying" to .5f, "bug" to .5f, "dragon" to .5f, "steel" to .5f),
        "electric" to mapOf("water" to 2f, "flying" to 2f,
                            "grass" to .5f, "electric" to .5f, "dragon" to .5f, "ground" to 0f),
        "ice"      to mapOf("grass" to 2f, "ground" to 2f, "flying" to 2f, "dragon" to 2f,
                            "fire" to .5f, "water" to .5f, "ice" to .5f, "steel" to .5f),
        "fighting" to mapOf("normal" to 2f, "ice" to 2f, "rock" to 2f, "dark" to 2f, "steel" to 2f,
                            "poison" to .5f, "flying" to .5f, "psychic" to .5f,
                            "bug" to .5f, "fairy" to .5f, "ghost" to 0f),
        "poison"   to mapOf("grass" to 2f, "fairy" to 2f,
                            "poison" to .5f, "ground" to .5f, "rock" to .5f, "ghost" to .5f, "steel" to 0f),
        "ground"   to mapOf("fire" to 2f, "electric" to 2f, "poison" to 2f, "rock" to 2f, "steel" to 2f,
                            "grass" to .5f, "bug" to .5f, "flying" to 0f),
        "flying"   to mapOf("grass" to 2f, "fighting" to 2f, "bug" to 2f,
                            "electric" to .5f, "rock" to .5f, "steel" to .5f),
        "psychic"  to mapOf("fighting" to 2f, "poison" to 2f,
                            "psychic" to .5f, "steel" to .5f, "dark" to 0f),
        "bug"      to mapOf("grass" to 2f, "psychic" to 2f, "dark" to 2f,
                            "fire" to .5f, "fighting" to .5f, "flying" to .5f,
                            "ghost" to .5f, "steel" to .5f, "fairy" to .5f),
        "rock"     to mapOf("fire" to 2f, "ice" to 2f, "flying" to 2f, "bug" to 2f,
                            "fighting" to .5f, "ground" to .5f, "steel" to .5f),
        "ghost"    to mapOf("ghost" to 2f, "psychic" to 2f, "dark" to .5f, "normal" to 0f),
        "dragon"   to mapOf("dragon" to 2f, "steel" to .5f, "fairy" to 0f),
        "dark"     to mapOf("ghost" to 2f, "psychic" to 2f,
                            "fighting" to .5f, "dark" to .5f, "fairy" to .5f),
        "steel"    to mapOf("ice" to 2f, "rock" to 2f, "fairy" to 2f,
                            "fire" to .5f, "water" to .5f, "electric" to .5f, "steel" to .5f),
        "fairy"    to mapOf("fighting" to 2f, "dragon" to 2f, "dark" to 2f,
                            "fire" to .5f, "poison" to .5f, "steel" to .5f),
        "normal"   to mapOf("ghost" to 0f)
    )

    fun effectiveness(atkType: String, defTypes: List<String>): Float =
        defTypes.fold(1f) { acc, dt -> acc * (chart[atkType]?.get(dt) ?: 1f) }

    private fun calcDamage(
        atk: Int, def: Int,
        atkTypes: List<String>, defTypes: List<String>,
        targetBraced: Boolean
    ): Triple<Int, Float, Boolean> {
        val atkType = atkTypes.firstOrNull() ?: "normal"
        val mult    = effectiveness(atkType, defTypes)
        val stab    = if (atkType in atkTypes) 1.5f else 1f
        val crit    = Random.nextFloat() < 0.0625f
        val rng     = Random.nextFloat() * 0.15f + 0.85f
        val base    = (atk * 0.5f - def * 0.22f).toInt().coerceAtLeast(2)
        var dmg     = (base * mult * stab * (if (crit) 2f else 1f) * rng).toInt()
            .coerceAtLeast(if (mult == 0f) 0 else 1)
        if (targetBraced) dmg = (dmg * 0.5f).toInt().coerceAtLeast(0)
        return Triple(dmg, mult, crit)
    }

    fun resolve(
        player: PokemonCard, playerAction: BattleAction,
        ai: PokemonCard,     aiAction: BattleAction
    ): RoundResult {
        val pBrace = playerAction == BattleAction.BRACE
        val aBrace = aiAction     == BattleAction.BRACE
        val pFirst = player.speed >= ai.speed

        val pAtk = if (playerAction == BattleAction.SPECIAL) player.spAttack else player.attack
        val pDef = if (playerAction == BattleAction.SPECIAL) ai.spDefense    else ai.defense
        val aAtk = if (aiAction     == BattleAction.SPECIAL) ai.spAttack     else ai.attack
        val aDef = if (aiAction     == BattleAction.SPECIAL) player.spDefense else player.defense

        val (pDmg, pMult, pCrit) = if (pBrace) Triple(0, 1f, false)
            else calcDamage(pAtk, pDef, player.types, ai.types, aBrace)
        val (aDmg, aMult, aCrit) = if (aBrace) Triple(0, 1f, false)
            else calcDamage(aAtk, aDef, ai.types, player.types, pBrace)

        val log = mutableListOf<String>()
        fun addAttackLog(attName: String, defName: String, action: BattleAction,
                         mult: Float, crit: Boolean, dmg: Int, braced: Boolean) {
            if (braced) { log.add("$attName braced for impact!"); return }
            val move = if (action == BattleAction.SPECIAL) "Special Attack" else "Attack"
            log.add("$attName used $move!")
            when {
                mult >= 2f           -> log.add("⚡ Super effective! (${mult}×)")
                mult == 0f           -> log.add("🚫 $defName is immune!")
                mult <= 0.5f         -> log.add("💨 Not very effective (${mult}×)")
            }
            if (crit)                  log.add("💥 Critical hit!")
            if (mult > 0f)             log.add("$defName took $dmg damage!")
        }

        if (pFirst) {
            addAttackLog(player.name, ai.name,     playerAction, pMult, pCrit, pDmg, pBrace)
            addAttackLog(ai.name,     player.name, aiAction,     aMult, aCrit, aDmg, aBrace)
        } else {
            addAttackLog(ai.name,     player.name, aiAction,     aMult, aCrit, aDmg, aBrace)
            addAttackLog(player.name, ai.name,     playerAction, pMult, pCrit, pDmg, pBrace)
        }

        return RoundResult(pDmg, aDmg, pMult, aMult, pCrit, aCrit, pFirst, log)
    }

    fun aiDecide(ai: PokemonCard, player: PokemonCard): BattleAction {
        val hpRatio = ai.currentHp.toFloat() / ai.maxHp
        val effAgainstPlayer = effectiveness(
            ai.types.firstOrNull() ?: "normal", player.types)
        return when {
            hpRatio < 0.2f && Random.nextFloat() < 0.5f -> BattleAction.BRACE
            effAgainstPlayer >= 2f                       -> BattleAction.ATTACK
            ai.spAttack > ai.attack + 10                 ->
                if (Random.nextFloat() < 0.7f) BattleAction.SPECIAL else BattleAction.ATTACK
            else ->
                if (Random.nextFloat() < 0.65f) BattleAction.ATTACK else BattleAction.SPECIAL
        }
    }
}
