package com.vibes.retrofiltro

import android.content.Context

enum class Filtro(val nome: String) {
    CRT("📺 CRT clássico"),
    VHS("📼 Fita VHS"),
    FOSFORO("💚 Monitor de fósforo verde"),
    GAMEBOY("🎮 Game Boy"),
    FILME("🎞️ Filme antigo");

    companion object {
        fun porIndice(i: Int): Filtro = values()[i.coerceIn(0, values().size - 1)]
    }
}

/** Guarda as escolhas do usuário (qual filtro, intensidade, se estava ligado). */
object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("retro", Context.MODE_PRIVATE)

    fun filtro(c: Context): Int = sp(c).getInt("filtro", 0).coerceIn(0, Filtro.values().size - 1)
    fun setFiltro(c: Context, v: Int) = sp(c).edit().putInt("filtro", v).apply()

    fun intensidade(c: Context): Int = sp(c).getInt("intensidade", 70)
    fun setIntensidade(c: Context, v: Int) = sp(c).edit().putInt("intensidade", v).apply()

    fun ativo(c: Context): Boolean = sp(c).getBoolean("ativo", false)
    fun setAtivo(c: Context, v: Boolean) = sp(c).edit().putBoolean("ativo", v).apply()
}
