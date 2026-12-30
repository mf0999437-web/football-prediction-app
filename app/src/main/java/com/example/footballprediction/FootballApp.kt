package com.example.footballprediction

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

private const val TAB_HOME = 0
private const val TAB_MATCHES = 1
private const val TAB_PREDICTIONS = 2
private const val TAB_ANALYSIS = 3
private const val TAB_SETTINGS = 4

enum class MatchFilter { ALL, TODAY, UPCOMING, LIVE, FINISHED }

sealed class PredictionState {
    object Loading : PredictionState()
    data class Ready(val prediction: Prediction) : PredictionState()
    data class Failed(val reason: String) : PredictionState()
}

@Composable
fun FootballApp(initialEnglish: Boolean, onLanguageChange: (Boolean) -> Unit) {
    var matches by remember { mutableStateOf(emptyList<FootballMatch>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var predictions by remember { mutableStateOf(mapOf<Int, PredictionState>()) }

    var english by remember { mutableStateOf(initialEnglish) }
    var tab by rememberSaveable { mutableStateOf(TAB_HOME) }
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var filter by rememberSaveable { mutableStateOf(MatchFilter.ALL) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var collapsedLeagues by remember { mutableStateOf(setOf<String>()) }

    val strings = if (english) EnglishStrings else SomaliStrings

    fun refresh() {
        loading = true
        error = null

        networkExecutor.execute {
            try {
                val result = loadMatches()

                Snapshot.withMutableSnapshot {
                    matches = result
                    loading = false
                }
            } catch (e: Exception) {
                Snapshot.withMutableSnapshot {
                    error = e.message.orEmpty()
                    loading = false
                }
            }
        }
    }

    fun requestPrediction(match: FootballMatch) {
        if (predictions[match.id] == PredictionState.Loading) return

        predictions = predictions + (match.id to PredictionState.Loading)

        networkExecutor.execute {
            val result: PredictionState = try {
                PredictionState.Ready(fetchPrediction(match))
            } catch (e: Exception) {
                PredictionState.Failed(e.message.orEmpty())
            }

            Snapshot.withMutableSnapshot {
                predictions = predictions + (match.id to result)
            }
        }
    }

    fun openPrediction(match: FootballMatch) {
        selectedId = match.id
        tab = TAB_PREDICTIONS
        if (predictions[match.id] !is PredictionState.Ready) requestPrediction(match)
    }

    fun showMatches(newFilter: MatchFilter) {
        filter = newFilter
        searchText = ""
        tab = TAB_MATCHES
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    val selected = matches.firstOrNull { it.id == selectedId }
    val showingDetail = selected != null && (tab == TAB_PREDICTIONS || tab == TAB_ANALYSIS)

    FootballTheme {
        BackHandler(enabled = tab != TAB_HOME) {
            if (showingDetail) selectedId = null else tab = TAB_HOME
        }

        Scaffold(
            containerColor = Palette.Navy,
            bottomBar = {
                NavigationBar(containerColor = Palette.Surface) {
                    listOf(
                        Triple(TAB_HOME, NavIcon.HOME, strings.home),
                        Triple(TAB_MATCHES, NavIcon.MATCHES, strings.matches),
                        Triple(TAB_PREDICTIONS, NavIcon.PREDICTIONS, strings.predictions),
                        Triple(TAB_ANALYSIS, NavIcon.ANALYSIS, strings.analysis),
                        Triple(TAB_SETTINGS, NavIcon.SETTINGS, strings.settings)
                    ).forEach { (index, icon, label) ->
                        NavigationBarItem(
                            selected = tab == index,
                            onClick = { tab = index },
                            icon = { NavGlyph(icon, if (tab == index) Color.White else Palette.TextSoft) },
                            label = { Text(label, maxLines = 1, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = Palette.Royal,
                                selectedTextColor = Palette.Text,
                                unselectedTextColor = Palette.TextSoft
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Palette.Background)
                    .padding(padding)
            ) {
                Crossfade(targetState = tab, label = "screen") { screen ->
                    when (screen) {
                        TAB_HOME -> HomeScreen(
                            strings, matches, loading, error, predictions,
                            onRefresh = { refresh() },
                            onSeeAll = { showMatches(it) },
                            onPredict = { openPrediction(it) }
                        )
                        TAB_MATCHES -> MatchesScreen(
                            strings, matches, loading, error, predictions,
                            filter = filter,
                            searchText = searchText,
                            collapsedLeagues = collapsedLeagues,
                            onFilter = { filter = it },
                            onSearch = { searchText = it },
                            onToggleLeague = { league ->
                                collapsedLeagues =
                                    if (league in collapsedLeagues) collapsedLeagues - league
                                    else collapsedLeagues + league
                            },
                            onRefresh = { refresh() },
                            onPredict = { openPrediction(it) }
                        )
                        TAB_PREDICTIONS -> PredictionsScreen(
                            strings, matches, loading, error, predictions, selected,
                            onRefresh = { refresh() },
                            onPredict = { openPrediction(it) },
                            onRequest = { requestPrediction(it) },
                            onBack = { selectedId = null },
                            onAnalysis = { tab = TAB_ANALYSIS }
                        )
                        TAB_ANALYSIS -> AnalysisScreen(
                            strings, matches, loading, error, predictions, selected,
                            onRefresh = { refresh() },
                            onSelect = {
                                selectedId = it.id
                                if (predictions[it.id] !is PredictionState.Ready) requestPrediction(it)
                            },
                            onRequest = { requestPrediction(it) },
                            onBack = { selectedId = null }
                        )
                        else -> SettingsScreen(strings, english) {
                            english = it
                            onLanguageChange(it)
                        }
                    }
                }
            }
        }
    }
}
