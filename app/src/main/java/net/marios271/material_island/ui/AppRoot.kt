package net.marios271.material_island.ui

import net.marios271.material_island.ui.screens.TimeZoneScreen
import net.marios271.material_island.ui.screens.UnitsScreen
import net.marios271.material_island.ui.screens.LanguageScreen
import android.os.Build
import net.marios271.material_island.ui.screens.MenuScreen
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import net.marios271.material_island.ui.screens.BehaviorScreen
import net.marios271.material_island.ui.screens.CardsScreen
import net.marios271.material_island.ui.screens.EventsScreen
import net.marios271.material_island.ui.screens.HomeScreen
import net.marios271.material_island.ui.screens.LookScreen

enum class Detail {
    Menu, Events, Cards, Look, Behavior, Language, Units, TimeZone;

    /** The page that going back leads to, null for the main page. */
    val parent get() = if (this == TimeZone) Units else null
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppRoot() {
    var detail by rememberSaveable { mutableStateOf<Detail?>(null) }
    BackHandler(enabled = detail != null) { detail = detail?.parent }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = detail,
            transitionSpec = {
                val sign = if (targetState == null || targetState == initialState?.parent) -1 else 1
                (slideInHorizontally(spatial) { sign * it / 5 } + fadeIn(effects))
                    .togetherWith(slideOutHorizontally(spatial) { -sign * it / 5 } + fadeOut(effects))
            },
            label = "screen",
        ) { shown ->
            val back = { detail = shown?.parent }
            when (shown) {
                Detail.Menu -> MenuScreen(back)
                Detail.Events -> EventsScreen(back)
                Detail.Cards -> CardsScreen(back)
                Detail.Look -> LookScreen(back)
                Detail.Behavior -> BehaviorScreen(back)
                Detail.Language -> if (Build.VERSION.SDK_INT >= 33) LanguageScreen(back)
                Detail.Units -> UnitsScreen(back) { detail = Detail.TimeZone }
                Detail.TimeZone -> TimeZoneScreen(back)
                null -> HomeScreen { detail = it }
            }
        }
    }
}
