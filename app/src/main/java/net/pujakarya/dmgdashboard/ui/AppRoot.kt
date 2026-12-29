package net.pujakarya.dmgdashboard.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.AppViewModel
import net.pujakarya.dmgdashboard.Tab
import net.pujakarya.dmgdashboard.UiState
import net.pujakarya.dmgdashboard.ui.components.FitText
import net.pujakarya.dmgdashboard.ui.screens.CompareScreen
import net.pujakarya.dmgdashboard.ui.screens.CreatorScreen
import net.pujakarya.dmgdashboard.ui.screens.HomeScreen
import net.pujakarya.dmgdashboard.ui.screens.IdeasScreen
import net.pujakarya.dmgdashboard.ui.screens.MatchesScreen
import net.pujakarya.dmgdashboard.ui.screens.PostsScreen
import net.pujakarya.dmgdashboard.ui.screens.SettingsScreen
import net.pujakarya.dmgdashboard.ui.screens.SetupScreen
import net.pujakarya.dmgdashboard.ui.theme.Neutral

private data class NavItem(val tab: Tab, val icon: ImageVector, val id: String, val en: String)

private val NAV = listOf(
    NavItem(Tab.HOME, Icons.Default.Home, "Beranda", "Home"),
    NavItem(Tab.POSTS, Icons.Default.Search, "Konten", "Posts"),
    NavItem(Tab.COMPARE, Icons.Default.DateRange, "Bandingkan", "Compare"),
    NavItem(Tab.IDEAS, Icons.Default.Star, "Ide Konten", "Ideas"),
    NavItem(Tab.SETTINGS, Icons.Default.Settings, "Pengaturan", "Settings"),
)

/** The Ideas tab shows how many matches still wait for an answer. */
@Composable
private fun NavIcon(item: NavItem, waiting: Int) {
    if (item.tab == Tab.IDEAS && waiting > 0) BadgedBox(badge = { Badge { Text("$waiting") } }) { Icon(item.icon, contentDescription = null) }
    else Icon(item.icon, contentDescription = null)
}

/**
 * Adaptive shell: bottom navigation on the folded cover screen (compact width),
 * navigation rail + two-pane content on the unfolded inner screen.
 */
@Composable
fun AppRoot(vm: AppViewModel, state: UiState, expanded: Boolean) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbar.showSnackbar(msg)
            vm.consumeMessage()
        }
    }
    Scaffold(
        containerColor = Neutral.Canvas,
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (state.configured && !expanded) {
                NavigationBar(containerColor = Neutral.Surface) {
                    NAV.forEach { item ->
                        NavigationBarItem(
                            selected = state.tab == item.tab,
                            onClick = { vm.selectTab(item.tab) },
                            icon = { NavIcon(item, state.matches.size) },
                            label = { FitText(tr(item.id, item.en), textAlign = TextAlign.Center) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        if (!state.configured) {
            Box(Modifier.fillMaxSize().padding(padding)) { SetupScreen(state, vm) }
            return@Scaffold
        }
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (expanded) {
                NavigationRail(containerColor = Neutral.Surface) {
                    Spacer(Modifier.height(12.dp))
                    NAV.forEach { item ->
                        NavigationRailItem(
                            selected = state.tab == item.tab,
                            onClick = { vm.selectTab(item.tab) },
                            icon = { NavIcon(item, state.matches.size) },
                            label = { FitText(tr(item.id, item.en), textAlign = TextAlign.Center) },
                        )
                    }
                }
            }
            Box(
                Modifier.weight(1f).fillMaxHeight().then(if (expanded) Modifier.navigationBarsPadding() else Modifier)
            ) {
                val detail = state.creatorDetail
                when {
                    state.tab == Tab.HOME && detail != null -> CreatorScreen(state, vm, detail, expanded)
                    state.tab == Tab.HOME -> HomeScreen(state, vm, expanded)
                    state.tab == Tab.POSTS -> PostsScreen(state, vm, expanded)
                    state.tab == Tab.COMPARE -> CompareScreen(state, vm, expanded)
                    state.tab == Tab.IDEAS && state.matchesOpen -> MatchesScreen(state, vm, expanded)
                    state.tab == Tab.IDEAS -> IdeasScreen(state, vm, expanded)
                    else -> SettingsScreen(state, vm, expanded)
                }
            }
        }
    }
}
