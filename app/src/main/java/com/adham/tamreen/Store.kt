package com.adham.tamreen

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf

enum class Tab { Home, Workout, Track, Food, History, Settings }

/** app-wide observable state; bump [rev] after any database write to refresh screens */
object Store {
    lateinit var db: Db
    var ready = false
    var profile by mutableStateOf(Profile())
        private set
    var tab by mutableStateOf(Tab.Home)
    var openWorkout by mutableLongStateOf(-1L)      // workout id with end=0
    var summaryWo by mutableLongStateOf(-1L)        // finished workout awaiting its summary card
    var pages by mutableStateOf(listOf<Screen>())   // full-screen sub pages, last one is showing
    val page: Screen? get() = pages.lastOrNull()
    var rev by mutableIntStateOf(0)

    fun init(ctx: Context) {
        db = Db.get(ctx)
        profile = db.loadProfile()
        openWorkout = db.openWorkout()?.id ?: -1L
        RestTimer.load(ctx)
        ready = true
    }

    /** reload profile + counters; call after writes */
    fun bump() {
        profile = db.loadProfile()
        rev++
    }

    fun dayName(code: String): String =
        arDay(code, db.days().firstOrNull { it.code == code }?.name ?: "")

    fun restFor(ex: Exercise): Int = if (ex.restSec >= 80) profile.restHeavy else profile.restIso

    fun push(s: Screen) { pages = pages + s }
    fun pop() { if (pages.isNotEmpty()) pages = pages.dropLast(1) }
}

sealed class Screen {
    data class DayDetail(val date: String) : Screen()
    data class ExChart(val exId: Long, val vrid: Long = -1L) : Screen()
    data class ProgramEdit(val dayCode: String) : Screen()
    object Photos : Screen()
    object FoodHistory : Screen()
    object Library : Screen()
}
