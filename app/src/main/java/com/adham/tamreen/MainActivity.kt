package com.adham.tamreen

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** keeps the whole UI Arabic + RTL even when the phone language is English */
class RtlCtx(base: Context) : android.content.ContextWrapper(base) {
    private val rtlRes: android.content.res.Resources by lazy {
        val cfg = Configuration(base.resources.configuration)
        val ar = Locale("ar")
        cfg.setLocale(ar)
        cfg.setLayoutDirection(ar)
        base.createConfigurationContext(cfg).resources
    }

    override fun getResources(): android.content.res.Resources = rtlRes
}

class MainActivity : ComponentActivity() {

    companion object {
        @Volatile var self: MainActivity? = null
            private set

        @Volatile private var notifAsked = false

        /** POST_NOTIFICATIONS on 13+, silently skipped below; asked at most once per app run */
        fun askNotif(ctx: Context? = null) {
            val a: MainActivity = self ?: (ctx as? MainActivity) ?: return
            if (notifAsked || Build.VERSION.SDK_INT < 33) return
            if (androidx.core.content.ContextCompat.checkSelfPermission(a, android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                notifAsked = true
                a.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 77)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(RtlCtx(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        self = this
        if (!Store.ready) Store.init(this)
        Reminders.ensureChannels(this)
        Reminders.scheduleAll(this)
        applyTab(intent)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TamreenTheme { AppRoot() }
            }
        }
    }

    /** the notifications carry open_tab; a warm start only reaches here, so honour it too */
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyTab(intent)
    }

    private fun applyTab(i: android.content.Intent?) {
        val t = i?.getStringExtra("open_tab") ?: return
        Store.tab = when (t) {
            "workout" -> Tab.Workout
            "track" -> Tab.Track
            "food" -> Tab.Food
            else -> Tab.Home
        }
        Store.bump()
    }

    override fun onResume() {
        super.onResume()
        Store.bump()
    }

    private var storeReady = false
}

private val TABS = listOf(
    Tab.Home to "🏠",
    Tab.Workout to "🏋️",
    Tab.Track to "⚖️",
    Tab.Food to "🍗",
    Tab.History to "📅"
)

@Composable
fun AppRoot() {
    val scr = Store.page
    // sheets are dialogs and already eat Back; sub-pages need it wired by hand
    BackHandler(enabled = scr != null) { Store.pop() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Bg0)
    ) {
        if (scr != null) {
            PageHost(scr)
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (Store.tab) {
                        Tab.Home -> HomeScreen()
                        Tab.Workout -> WorkoutScreen()
                        Tab.Track -> TrackScreen()
                        Tab.Food -> FoodScreen()
                        Tab.History -> HistoryScreen()
                        Tab.Settings -> SettingsScreen()
                    }
                }
                BottomBar()
            }
        }
    }
}

@Composable
fun PageHost(scr: Screen) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .systemBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clickable { Store.pop() },
                Alignment.Center
            ) { Text("→", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.padding(4.dp))
            when (scr) {
                is Screen.DayDetail -> Text(dateNice(scr.date), style = H2)
                is Screen.ExChart -> {
                    val v = if (scr.vrid >= 0) Store.db.variant(scr.vrid)?.name else null
                    Text(v?.let { arEx(it) } ?: arEx(Store.db.exercise(scr.exId)?.name ?: ""), style = H2)
                }
                is Screen.ProgramEdit -> Text("يوم ${scr.dayCode}", style = H2)
                Screen.Photos -> Text("صور التقدّم", style = H2)
                Screen.FoodHistory -> Text("سجل الأكل", style = H2)
                Screen.Library -> Text("مكتبة التمارين", style = H2)
            }
        }
        Box(Modifier.weight(1f)) {
            when (scr) {
                is Screen.DayDetail -> DayDetailPage(scr.date)
                is Screen.ExChart -> ExChartPage(scr.exId, scr.vrid)
                is Screen.ProgramEdit -> ProgramEditPage(scr.dayCode)
                Screen.Photos -> PhotosPage()
                Screen.FoodHistory -> FoodHistoryPage()
                Screen.Library -> LibraryPage()
            }
        }
    }
}

@Composable
private fun BottomBar() {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Bg1)
            .systemBarsPadding()
            .height(66.dp)
    ) {
        TABS.forEach { (tab, icon) ->
            val on = Store.tab == tab
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        Store.tab = tab
                        if (tab == Tab.Workout && Store.openWorkout < 0) Store.rev++
                    },
                Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(icon, fontSize = 21.sp, color = if (on) Color.White else Dim)
                    Text(
                        when (tab) {
                            Tab.Home -> "الرئيسية"
                            Tab.Workout -> "التمرين"
                            Tab.Track -> "المتابعة"
                            Tab.Food -> "الأكل"
                            Tab.History -> "السجل"
                            Tab.Settings -> "الإعدادات"
                        },
                        fontSize = 10.sp,
                        color = if (on) Blue else Dim,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                    )
                }
                if (on) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .width(26.dp)
                            .height(3.dp)
                            .background(Blue)
                    )
                }
            }
        }
    }
}
