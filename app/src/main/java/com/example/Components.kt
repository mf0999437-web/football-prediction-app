package com.example.footballprediction

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Palette.Surface),
        border = BorderStroke(1.dp, Palette.Outline)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun SectionTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            color = Palette.Text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        if (action != null) {
            Text(
                action,
                color = Palette.RoyalBright,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(8.dp)
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 46.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Palette.Royal,
            contentColor = Color.White,
            disabledContainerColor = Palette.SurfaceHigh,
            disabledContentColor = Palette.TextSoft
        )
    ) {
        Text(text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        color = if (selected) Color.White else Palette.TextSoft,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Palette.Royal else Palette.Surface)
            .border(1.dp, if (selected) Palette.RoyalBright else Palette.Outline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

@Composable
fun StatusBadge(match: FootballMatch, strings: Strings) {
    val phase = matchPhase(match, System.currentTimeMillis())
    val label = when (phase) {
        MatchPhase.LIVE -> "● " + strings.live
        MatchPhase.FINISHED -> strings.finished
        MatchPhase.UPCOMING -> strings.upcoming
        MatchPhase.POSTPONED -> strings.postponed
        MatchPhase.SUSPENDED -> strings.suspended
        MatchPhase.CANCELLED -> strings.cancelled
        MatchPhase.UNKNOWN -> strings.unknown
    }
    val color = when (phase) {
        MatchPhase.LIVE -> Palette.Live
        MatchPhase.UPCOMING -> Palette.Sky
        MatchPhase.FINISHED, MatchPhase.UNKNOWN -> Palette.TextSoft
        else -> Palette.Amber
    }
    Text(
        label.uppercase(),
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .background(color.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun TeamColumn(name: String, crest: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamCrest(crest, name)
        Spacer(Modifier.height(8.dp))
        Text(
            name,
            color = Palette.Text,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Crests, names and the kickoff time (or the score once play has started). */
@Composable
fun Matchup(match: FootballMatch) {
    val phase = matchPhase(match, System.currentTimeMillis())
    val showScore = (phase == MatchPhase.LIVE || phase == MatchPhase.FINISHED) &&
        match.homeScore != null && match.awayScore != null

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TeamColumn(match.home, match.homeCrest, Modifier.weight(1f))
        Column(
            Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (showScore) "${match.homeScore} - ${match.awayScore}" else localClock(match.kickoff),
                color = Palette.Text,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                localShortDate(match.kickoff),
                color = Palette.TextSoft,
                style = MaterialTheme.typography.bodySmall
            )
        }
        TeamColumn(match.away, match.awayCrest, Modifier.weight(1f))
    }
}

/** A labelled percentage bar. [value] is shown exactly as received. */
@Composable
fun ProbabilityBar(label: String, value: Int, highlight: Boolean = false) {
    val progress by animateFloatAsState(
        targetValue = (value / 100f).coerceIn(0f, 1f),
        animationSpec = tween(700),
        label = "probability"
    )
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row {
            Text(
                label,
                color = if (highlight) Palette.Text else Palette.TextSoft,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Text("$value%", color = Palette.Text, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(6.dp))
        Track(progress)
    }
}

@Composable
fun Track(progress: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(Palette.SurfaceHigh, CircleShape)
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(Palette.Bar, CircleShape)
        )
    }
}

@Composable
fun ConfidenceRing(score: Int) {
    val progress by animateFloatAsState(
        targetValue = (score / 100f).coerceIn(0f, 1f),
        animationSpec = tween(900),
        label = "confidence"
    )
    Box(Modifier.size(92.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val width = 9.dp.toPx()
            val arcSize = Size(size.width - width, size.height - width)
            val topLeft = Offset(width / 2, width / 2)
            drawArc(Palette.SurfaceHigh, 0f, 360f, false, topLeft, arcSize, style = Stroke(width))
            drawArc(
                Palette.Sky, -90f, 360f * progress, false, topLeft, arcSize,
                style = Stroke(width, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", color = Palette.Text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text("/100", color = Palette.TextSoft, style = MaterialTheme.typography.bodySmall)
        }
    }
}

enum class NavIcon { HOME, MATCHES, PREDICTIONS, ANALYSIS, SETTINGS }

/** Small line icons drawn in code, so no icon library is needed. */
@Composable
fun NavGlyph(icon: NavIcon, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val line = Stroke(2f * u, cap = StrokeCap.Round)
        fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), 2f * u, StrokeCap.Round)
        fun ring(radius: Float) =
            drawCircle(color, radius * u, Offset(12 * u, 12 * u), style = line)

        when (icon) {
            NavIcon.HOME -> {
                stroke(3f, 11f, 12f, 3f); stroke(12f, 3f, 21f, 11f)
                stroke(5f, 10f, 5f, 21f); stroke(19f, 10f, 19f, 21f); stroke(5f, 21f, 19f, 21f)
            }
            NavIcon.MATCHES -> {
                stroke(4f, 6f, 20f, 6f); stroke(4f, 20f, 20f, 20f)
                stroke(4f, 6f, 4f, 20f); stroke(20f, 6f, 20f, 20f)
                stroke(4f, 11f, 20f, 11f); stroke(8f, 3f, 8f, 7f); stroke(16f, 3f, 16f, 7f)
            }
            NavIcon.PREDICTIONS -> {
                ring(9f); ring(4.5f)
                drawCircle(color, 1.5f * u, Offset(12 * u, 12 * u))
            }
            NavIcon.ANALYSIS -> {
                stroke(5f, 20f, 5f, 12f); stroke(12f, 20f, 12f, 4f); stroke(19f, 20f, 19f, 9f)
            }
            NavIcon.SETTINGS -> {
                stroke(4f, 7f, 20f, 7f); stroke(4f, 17f, 20f, 17f)
                drawCircle(color, 3f * u, Offset(9 * u, 7 * u))
                drawCircle(color, 3f * u, Offset(15 * u, 17 * u))
            }
        }
    }
}
