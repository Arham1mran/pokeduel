package com.poke.duel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class PokemonCard(
    val id: Int,
    val name: String,
    val types: List<String>,
    val maxHp: Int,
    val attack: Int,
    val defense: Int,
    val spAttack: Int,
    val spDefense: Int,
    val speed: Int,
    val spriteUrl: String,
    val currentHp: Int = maxHp
) {
    fun withHp(hp: Int) = copy(currentHp = hp.coerceAtLeast(0))
    val isFainted get() = currentHp <= 0
    val hpRatio get() = currentHp.toFloat() / maxHp.coerceAtLeast(1)
}

object PokeRepo {
    private val usedIds = mutableSetOf<Int>()

    fun reset() = usedIds.clear()

    fun randomId(): Int {
        var id: Int
        do { id = (1..151).random() } while (id in usedIds)
        usedIds.add(id)
        return id
    }

    suspend fun fetchPokemon(id: Int): PokemonCard? = withContext(Dispatchers.IO) {
        try {
            val conn = URL("https://pokeapi.co/api/v2/pokemon/$id")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 12000
            conn.readTimeout    = 12000
            val json = JSONObject(conn.inputStream.bufferedReader().readText())

            val name   = json.getString("name")
                .split("-").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
            val sprite = json.getJSONObject("sprites")
                .optString("front_default", "")

            val types = mutableListOf<String>()
            val ta    = json.getJSONArray("types")
            for (i in 0 until ta.length())
                types.add(ta.getJSONObject(i).getJSONObject("type").getString("name"))

            val stats = mutableMapOf<String, Int>()
            val sa    = json.getJSONArray("stats")
            for (i in 0 until sa.length()) {
                val o = sa.getJSONObject(i)
                stats[o.getJSONObject("stat").getString("name")] = o.getInt("base_stat")
            }

            PokemonCard(
                id        = id,
                name      = name,
                types     = types,
                maxHp     = stats["hp"]               ?: 45,
                attack    = stats["attack"]            ?: 45,
                defense   = stats["defense"]           ?: 45,
                spAttack  = stats["special-attack"]    ?: 45,
                spDefense = stats["special-defense"]   ?: 45,
                speed     = stats["speed"]             ?: 45,
                spriteUrl = sprite
            )
        } catch (e: Exception) { null }
    }
}
