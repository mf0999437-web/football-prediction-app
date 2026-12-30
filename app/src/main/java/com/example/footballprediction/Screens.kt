package com.example.footballprediction

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ---------- Shared building blocks ---------- */

@Composable
private fun ScreenList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content
    )
}

@Composable
private fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 6.dp)) {
        Text(title, color = Palette.Text, style = MaterialTheme.typography.headlineMedium)
        if (subtitle != null) {
            Text(subtitle, color = Palette.TextSoft, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun MessageCard(message: String) {
    PremiumCard {
        Text(
            message,
            color = Palette.TextSoft,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
    }
}

@Composable
private fun LoadingCard(message: String) {
    PremiumCard {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Palette.Sky, trackColor = Palette.SurfaceHigh)
            Spacer(Modifier.height(12.dp))
            Text(message, color = Palette.TextSoft, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ErrorCard(title: String, detail: String, retry: String, onRetry: () -> Unit) {
    PremiumCard {
        Text(title, color = Palette.Live, style = MaterialTheme.typography.titleMedium)
        if (detail.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(detail, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(retry, onClick = onRetry)
    }
}

private fun LazyListScope.loadState(
    strings: Strings,
    loading: Boolean,
    error: String?,
    isEmpty: Boolean,
    onRefresh: () -> Unit
) {
    if (loading) item { LoadingCard(strings.loading) }
    if (error != null) item { ErrorCard(strings.loadError, error, strings.retry, onRefresh) }
    if (!loading && error == null && isEmpty) item { MessageCard(strings.noMatches) }
}

@Composable
private fun MatchCard(
    match: FootballMatch,
    strings: Strings,
    state: PredictionState?,
    onPredict: (FootballMatch) -> Unit
) {
    PremiumCard(Modifier.clickable { onPredict(match) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                match.league,
                color = Palette.TextSoft,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            StatusBadge(match, strings)
        }
        Spacer(Modifier.height(14.dp))
        Matchup(match)
        Spacer(Modifier.height(14.dp))
        PrimaryButton(
            when (state) {
                is PredictionState.Loading -> strings.calculating
                is PredictionState.Ready -> strings.viewPrediction
                else -> strings.getPrediction
            },
            onClick = { onPredict(match) }
        )
    }
}

@Composable
private fun LeagueHeader(name: String, count: Int, strings: Strings, expanded: Boolean?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = expanded != null, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(4.dp).height(22.dp).background(Palette.Bar, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(10.dp))
        Text(name, color = Palette.Text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Text("$count ${strings.matchCount}", color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
        if (expanded != null) {
            Text(
                if (expanded) "  −" else "  +",
                color = Palette.RoyalBright,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Matches grouped by league. With [collapsed] set, each league can be opened and closed. */
private fun LazyListScope.leagueGroups(
    section: String,
    matches: List<FootballMatch>,
    strings: Strings,
    predictions: Map<Int, PredictionState>,
    onPredict: (FootballMatch) -> Unit,
    collapsed: Set<String>? = null,
    onToggle: (String) -> Unit = {}
) {
    matches.groupBy { it.league }.toSortedMap().forEach { (league, group) ->
        val expanded = collapsed?.let { league !in it }
        item(key = "$section-league-$league") {
            LeagueHeader(league, group.size, strings, expanded) { onToggle(league) }
        }
        if (expanded != false) {
            items(group, key = { "$section-${it.id}" }) { match ->
                MatchCard(match, strings, predictions[match.id], onPredict)
            }
        }
    }
}

private fun filterMatches(matches: List<FootballMatch>, filter: MatchFilter): List<FootballMatch> {
    val now = System.currentTimeMillis()
    val today = localDay(now)
    return matches.filter { match ->
        val phase = matchPhase(match, now)
        val isToday = localDay(match.kickoff) == today
        when (filter) {
            MatchFilter.ALL -> true
            MatchFilter.TODAY -> isToday && phase != MatchPhase.LIVE && phase != MatchPhase.FINISHED
            MatchFilter.UPCOMING -> !isToday && phase == MatchPhase.UPCOMING
            MatchFilter.LIVE -> phase == MatchPhase.LIVE
            MatchFilter.FINISHED -> phase == MatchPhase.FINISHED
        }
    }
}

/* ---------- Home ---------- */

@Composable
private fun CountTile(label: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.13f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("$count", color = Color.White, style = MaterialTheme.typography.headlineMedium)
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

@Composable
fun HomeScreen(
    strings: Strings,
    matches: List<FootballMatch>,
    loading: Boolean,
    error: String?,
    predictions: Map<Int, PredictionState>,
    onRefresh: () -> Unit,
    onSeeAll: (MatchFilter) -> Unit,
    onPredict: (FootballMatch) -> Unit
) {
    val live = filterMatches(matches, MatchFilter.LIVE)
    val today = filterMatches(matches, MatchFilter.TODAY)
    val upcoming = filterMatches(matches, MatchFilter.UPCOMING)
    val finished = filterMatches(matches, MatchFilter.FINISHED)

    ScreenList {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.Hero, RoundedCornerShape(26.dp))
                    .padding(20.dp)
            ) {
                Text("Football Predictions", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                Text(strings.tagline, color = Color.White.copy(alpha = 0.85f))
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CountTile(strings.today, today.size, Modifier.weight(1f)) { onSeeAll(MatchFilter.TODAY) }
                    CountTile(strings.upcoming, upcoming.size, Modifier.weight(1f)) { onSeeAll(MatchFilter.UPCOMING) }
                    CountTile(strings.finished, finished.size, Modifier.weight(1f)) { onSeeAll(MatchFilter.FINISHED) }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onRefresh,
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Palette.Navy,
                        disabledContainerColor = Color.White.copy(alpha = 0.5f),
                        disabledContentColor = Palette.Navy
                    )
                ) {
                    Text(if (loading) strings.loading else "↻  " + strings.refresh, fontWeight = FontWeight.Bold)
                }
            }
        }

        loadState(strings, loading, error, matches.isEmpty(), onRefresh)

        if (live.isNotEmpty()) {
            item { SectionTitle(strings.live) }
            leagueGroups("live", live, strings, predictions, onPredict)
        }
        if (today.isNotEmpty()) {
            item { SectionTitle(strings.today) }
            leagueGroups("today", today, strings, predictions, onPredict)
        }
        if (upcoming.isNotEmpty()) {
            item { SectionTitle(strings.upcoming, strings.seeAll) { onSeeAll(MatchFilter.UPCOMING) } }
            leagueGroups("upcoming", upcoming.take(5), strings, predictions, onPredict)
        }
        if (finished.isNotEmpty()) {
            item { SectionTitle(strings.finished, strings.seeAll) { onSeeAll(MatchFilter.FINISHED) } }
            leagueGroups("finished", finished.take(5), strings, predictions, onPredict)
        }
    }
}

/* ---------- Matches ---------- */

@Composable
fun MatchesScreen(
    strings: Strings,
    matches: List<FootballMatch>,
    loading: Boolean,
    error: String?,
    predictions: Map<Int, PredictionState>,
    filter: MatchFilter,
    searchText: String,
    collapsedLeagues: Set<String>,
    onFilter: (MatchFilter) -> Unit,
    onSearch: (String) -> Unit,
    onToggleLeague: (String) -> Unit,
    onRefresh: () -> Unit,
    onPredict: (FootballMatch) -> Unit
) {
    val shown = filterMatches(matches, filter).filter {
        it.home.contains(searchText, ignoreCase = true) ||
            it.away.contains(searchText, ignoreCase = true) ||
            it.league.contains(searchText, ignoreCase = true)
    }

    ScreenList {
        item { ScreenTitle(strings.matches) }
        item {
            OutlinedTextField(
                value = searchText,
                onValueChange = onSearch,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(strings.search, color = Palette.TextSoft) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Palette.Text,
                    unfocusedTextColor = Palette.Text,
                    focusedBorderColor = Palette.RoyalBright,
                    unfocusedBorderColor = Palette.Outline,
                    focusedContainerColor = Palette.Surface,
                    unfocusedContainerColor = Palette.Surface,
                    cursorColor = Palette.RoyalBright
                )
            )
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatchFilter.values().forEach { option ->
                    val label = when (option) {
                        MatchFilter.ALL -> strings.all
                        MatchFilter.TODAY -> strings.today
                        MatchFilter.UPCOMING -> strings.upcoming
                        MatchFilter.LIVE -> strings.live
                        MatchFilter.FINISHED -> strings.finished
                    }
                    Chip(label, option == filter) { onFilter(option) }
                }
            }
        }
        item { PrimaryButton("↻  " + strings.refresh, enabled = !loading, onClick = onRefresh) }

        loadState(strings, loading, error, matches.isEmpty(), onRefresh)

        if (matches.isNotEmpty() && shown.isEmpty()) {
            item { MessageCard(if (searchText.isBlank()) strings.noMatches else strings.noResults) }
        }
        leagueGroups("all", shown, strings, predictions, onPredict, collapsedLeagues, onToggleLeague)
    }
}

/* ---------- Predictions ---------- */

@Composable
private fun PickerRow(match: FootballMatch, ready: Boolean, onClick: () -> Unit) {
    PremiumCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(match.home, color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Text(match.away, color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${match.league} • ${match.time}",
                    color = Palette.TextSoft,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(if (ready) "✓  ›" else "›", color = Palette.RoyalBright, fontSize = 22.sp)
        }
    }
}

/** Matches with a loaded prediction first, then those still to be played. */
private fun LazyListScope.matchPicker(
    matches: List<FootballMatch>,
    predictions: Map<Int, PredictionState>,
    onClick: (FootballMatch) -> Unit
) {
    val now = System.currentTimeMillis()
    val choices = matches
        .filter {
            predictions[it.id] is PredictionState.Ready ||
                matchPhase(it, now) == MatchPhase.UPCOMING ||
                matchPhase(it, now) == MatchPhase.LIVE
        }
        .sortedByDescending { predictions[it.id] is PredictionState.Ready }

    items(choices, key = { "pick-${it.id}" }) { match ->
        PickerRow(match, predictions[match.id] is PredictionState.Ready) { onClick(match) }
    }
}

@Composable
private fun MatchHero(match: FootballMatch, strings: Strings, onBack: () -> Unit) {
    Column {
        Text(
            "‹  " + strings.back,
            color = Palette.RoyalBright,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).padding(vertical = 8.dp)
        )
        PremiumCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    match.league,
                    color = Palette.TextSoft,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                StatusBadge(match, strings)
            }
            Spacer(Modifier.height(14.dp))
            Matchup(match)
            Spacer(Modifier.height(10.dp))
            Text(
                "${strings.kickoffTime}: ${match.time}",
                color = Palette.TextSoft,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
fun PredictionsScreen(
    strings: Strings,
    matches: List<FootballMatch>,
    loading: Boolean,
    error: String?,
    predictions: Map<Int, PredictionState>,
    selected: FootballMatch?,
    onRefresh: () -> Unit,
    onPredict: (FootballMatch) -> Unit,
    onRequest: (FootballMatch) -> Unit,
    onBack: () -> Unit,
    onAnalysis: () -> Unit
) {
    if (selected == null) {
        ScreenList {
            item { ScreenTitle(strings.predictions, strings.chooseMatch) }
            loadState(strings, loading, error, matches.isEmpty(), onRefresh)
            matchPicker(matches, predictions, onPredict)
        }
        return
    }

    ScreenList {
        item(key = "hero-${selected.id}") { MatchHero(selected, strings, onBack) }

        when (val state = predictions[selected.id]) {
            null -> item { PrimaryButton(strings.getPrediction) { onRequest(selected) } }
            is PredictionState.Loading -> item { LoadingCard(strings.calculating) }
            is PredictionState.Failed -> item {
                ErrorCard(strings.predictionError, state.reason, strings.retry) { onRequest(selected) }
            }
            is PredictionState.Ready -> {
                val p = state.prediction
                if (!p.available) {
                    item { MessageCard(p.message.ifBlank { strings.notEnoughData }) }
                } else {
                    predictionCards(p, selected, strings)
                    item { PrimaryButton(strings.openAnalysis, onClick = onAnalysis) }
                }
                item {
                    TextButton(onClick = { onRequest(selected) }, modifier = Modifier.fillMaxWidth()) {
                        Text("↻  " + strings.recalculate, color = Palette.RoyalBright)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.predictionCards(p: Prediction, match: FootballMatch, strings: Strings) {
    val best = maxOf(p.homeWin, p.draw, p.awayWin)

    item {
        PremiumCard(Modifier.animateContentSize()) {
            Text(strings.result, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            ProbabilityBar("1  •  ${strings.homeWin} — ${match.home}", p.homeWin, p.homeWin == best)
            ProbabilityBar("X  •  ${strings.draw}", p.draw, p.draw == best)
            ProbabilityBar("2  •  ${strings.awayWin} — ${match.away}", p.awayWin, p.awayWin == best)
        }
    }
    item {
        PremiumCard {
            Text(strings.goalMarkets, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            ProbabilityBar(strings.over15, p.over15)
            ProbabilityBar(strings.over25, p.over25)
            ProbabilityBar(strings.btts + " (BTTS)", p.btts)
        }
    }
    item {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Palette.Hero, RoundedCornerShape(20.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(strings.correctScore.uppercase(), color = Color.White, style = MaterialTheme.typography.labelSmall)
            Text(p.correctScore, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
            Text("${p.correctScoreProbability}%", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
    }
    if (p.hasConfidence) {
        item {
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ConfidenceRing(p.confidenceScore)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(strings.confidence, color = Palette.TextSoft, style = MaterialTheme.typography.bodyMedium)
                        Text(p.confidenceLevel, color = Palette.Text, style = MaterialTheme.typography.headlineMedium)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(strings.disclaimer, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/* ---------- Analysis ---------- */

@Composable
private fun Comparison(label: String, home: Double, away: Double) {
    // Bar lengths only compare the two teams; the numbers are shown as received.
    val top = maxOf(home, away, 0.01)
    Column(Modifier.padding(vertical = 8.dp)) {
        Text(label, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
        listOf(home, away).forEachIndexed { index, value ->
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (index == 0) "1" else "2",
                    color = Palette.TextSoft,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.width(22.dp)
                )
                Box(Modifier.weight(1f)) { Track((value / top).toFloat()) }
                Text(
                    "$value",
                    color = Palette.Text,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(52.dp)
                )
            }
        }
    }
}

@Composable
private fun FormRow(number: String, team: String, form: TeamForm, strings: Strings) {
    Column(Modifier.padding(top = 12.dp)) {
        Text("$number  •  $team", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(strings.wins, form.wins, Palette.Sky),
                Triple(strings.draws, form.draws, Palette.Amber),
                Triple(strings.losses, form.losses, Palette.Live)
            ).forEach { (label, value, color) ->
                Column(
                    Modifier
                        .weight(1f)
                        .background(Palette.SurfaceHigh, RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("$value", color = color, style = MaterialTheme.typography.headlineMedium)
                    Text(label, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
        }
    }
}

private fun LazyListScope.analysisCards(p: Prediction, match: FootballMatch, strings: Strings) {
    val home = p.homeForm
    val away = p.awayForm

    if (p.hasExpectedGoals) {
        item {
            PremiumCard {
                Text(strings.expectedGoals, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
                Comparison("1 = ${match.home}   •   2 = ${match.away}", p.expectedHome, p.expectedAway)
            }
        }
    }
    if (home != null || away != null) {
        item {
            PremiumCard {
                Text(strings.recentForm, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
                if (home != null) FormRow("1", match.home, home, strings)
                if (away != null) FormRow("2", match.away, away, strings)
            }
        }
    }
    if (home != null && away != null) {
        item {
            PremiumCard {
                Text(strings.attack, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
                Comparison(strings.scored, home.scoredAverage, away.scoredAverage)
                Spacer(Modifier.height(10.dp))
                Text(strings.defence, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
                Comparison(strings.conceded, home.concededAverage, away.concededAverage)
            }
        }
    } else {
        // Only one side has data, so show its averages without a comparison.
        val only = home ?: away
        if (only != null) {
            item {
                PremiumCard {
                    Text("${strings.scored}: ${only.scoredAverage}", color = Palette.Text)
                    Text("${strings.conceded}: ${only.concededAverage}", color = Palette.Text)
                }
            }
        }
    }
    if (!p.hasExpectedGoals && home == null && away == null) {
        item { MessageCard(strings.noStats) }
    }
}

@Composable
fun AnalysisScreen(
    strings: Strings,
    matches: List<FootballMatch>,
    loading: Boolean,
    error: String?,
    predictions: Map<Int, PredictionState>,
    selected: FootballMatch?,
    onRefresh: () -> Unit,
    onSelect: (FootballMatch) -> Unit,
    onRequest: (FootballMatch) -> Unit,
    onBack: () -> Unit
) {
    if (selected == null) {
        ScreenList {
            item { ScreenTitle(strings.analysis, strings.chooseMatch) }
            loadState(strings, loading, error, matches.isEmpty(), onRefresh)
            matchPicker(matches, predictions, onSelect)
        }
        return
    }

    ScreenList {
        item(key = "hero-${selected.id}") { MatchHero(selected, strings, onBack) }

        when (val state = predictions[selected.id]) {
            null -> item { PrimaryButton(strings.getPrediction) { onRequest(selected) } }
            is PredictionState.Loading -> item { LoadingCard(strings.calculating) }
            is PredictionState.Failed -> item {
                ErrorCard(strings.predictionError, state.reason, strings.retry) { onRequest(selected) }
            }
            is PredictionState.Ready -> {
                val p = state.prediction
                if (p.available) analysisCards(p, selected, strings)
                else item { MessageCard(p.message.ifBlank { strings.notEnoughData }) }
            }
        }
    }
}

/* ---------- Settings ---------- */

@Composable
fun SettingsScreen(strings: Strings, english: Boolean, onLanguage: (Boolean) -> Unit) {
    ScreenList {
        item { ScreenTitle(strings.settings) }
        item {
            PremiumCard {
                Text(strings.language, color = Palette.Text, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Soomaali", !english) { onLanguage(false) }
                    Chip("English", english) { onLanguage(true) }
                }
            }
        }
        item {
            PremiumCard {
                Text(strings.timeZone, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
                Text(strings.timeZoneValue, color = Palette.Text, style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            PremiumCard {
                Text(strings.about, color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
                Text("Football Predictions 1.0", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(strings.aboutText, color = Palette.TextSoft, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
