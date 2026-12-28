package com.example.footballprediction

import android.os.Bundle
import android.graphics.BitmapFactory
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors

private const val API =
    "https://shy-flower-e55f.mf0999437.workers.dev"

private val networkExecutor = Executors.newSingleThreadExecutor()
private val imageExecutor = Executors.newFixedThreadPool(3)

private val DarkBackground = Color(0xFF081321)
private val CardBackground = Color(0xFF142438)
private val Green = Color(0xFF20D69B)
private val White = Color.White
private val Muted = Color(0xFF9EADBD)

data class FootballMatch(
    val id: Int,
    val homeId: Int,
    val awayId: Int,
    val home: String,
    val away: String,
    val league: String,
    val time: String,
    val homeCrest: String,
    val awayCrest: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FootballApp()
        }
    }
}

fun getData(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = 15000
    connection.readTimeout = 15000

    return try {
        val code = connection.responseCode

        val stream = if (code in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val body = stream?.bufferedReader()?.use {
            it.readText()
        }.orEmpty()

        if (code !in 200..299) {
            throw Exception("HTTP $code: ${body.take(250)}")
        }

        JSONObject(body)
    } finally {
        connection.disconnect()
    }
}

fun parseMatchDate(raw: String): java.util.Date? {
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX"
    )

    for (pattern in patterns) {
        try {
            return SimpleDateFormat(pattern, Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }.parse(raw)
        } catch (_: Exception) {
        }
    }

    return null
}

fun loadMatches(): List<FootballMatch> {
    val somalilandZone = TimeZone.getTimeZone("Africa/Mogadishu")
    val utcZone = TimeZone.getTimeZone("UTC")

    val localCalendar = Calendar.getInstance(somalilandZone)

    val localDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = somalilandZone
        }

    val localFrom = localDateFormat.format(localCalendar.time)

    val endCalendar = localCalendar.clone() as Calendar
    endCalendar.add(Calendar.DAY_OF_MONTH, 2)

    val localTo = localDateFormat.format(endCalendar.time)

    val utcCalendar = Calendar.getInstance(utcZone).apply {
        time = localCalendar.time
        add(Calendar.DAY_OF_MONTH, -1)
    }

    val utcDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = utcZone
        }

    val requestFrom = utcDateFormat.format(utcCalendar.time)

    utcCalendar.time = endCalendar.time
    utcCalendar.add(Calendar.DAY_OF_MONTH, 1)

    val requestTo = utcDateFormat.format(utcCalendar.time)

    val data = getData(
        "$API/matches?dateFrom=$requestFrom&dateTo=$requestTo"
    )

    val array = data.optJSONArray("matches") ?: return emptyList()

    val displayFormat =
        SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.US).apply {
            timeZone = somalilandZone
        }

    val result = mutableListOf<Pair<Long, FootballMatch>>()

    for (i in 0 until array.length()) {
        val item = array.getJSONObject(i)

        val homeTeam = item.optJSONObject("homeTeam") ?: continue
        val awayTeam = item.optJSONObject("awayTeam") ?: continue

        val homeId = homeTeam.optInt("id")
        val awayId = awayTeam.optInt("id")

        if (homeId == 0 || awayId == 0) continue

        val matchInstant =
            parseMatchDate(item.optString("utcDate")) ?: continue

        val localMatchDate =
            localDateFormat.format(matchInstant)

        if (localMatchDate < localFrom ||
            localMatchDate > localTo
        ) continue

        val competition = item.optJSONObject("competition")

        val match = FootballMatch(
            id = item.optInt("id"),
            homeId = homeId,
            awayId = awayId,
            home = homeTeam.optString("name", "Kooxda guriga"),
            away = awayTeam.optString("name", "Kooxda martida"),
            league = competition
                ?.optString("name")
                ?.takeIf { it.isNotBlank() }
                ?: "Horyaal kale",
            time = displayFormat.format(matchInstant),
            homeCrest = homeTeam.optString("crest"),
            awayCrest = awayTeam.optString("crest")
        )

        result.add(matchInstant.time to match)
    }

    return result.sortedBy { it.first }.map { it.second }
}

@Composable
fun TeamCrest(url: String) {
    val context = LocalContext.current

    var loaded by remember(url) {
        mutableStateOf(false)
    }

    val imageView = remember(url) {
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
    }

    LaunchedEffect(url) {
        loaded = false

        if (url.startsWith("https://")) {
            imageExecutor.execute {
                try {
                    val connection =
                        URL(url).openConnection() as HttpURLConnection

                    connection.connectTimeout = 10000
                    connection.readTimeout = 10000

                    val bitmap = connection.inputStream.use {
                        BitmapFactory.decodeStream(it)
                    }

                    connection.disconnect()

                    if (bitmap != null) {
                        imageView.post {
                            imageView.setImageBitmap(bitmap)
                            loaded = true
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    Box(
        Modifier.size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        if (loaded) {
            AndroidView(
                factory = { imageView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                "—",
                color = Muted,
                fontSize = 20.sp
            )
        }
    }
}

fun makePredictionText(data: JSONObject): String {
    if (!data.optBoolean("available")) {
        return data.optString(
            "message",
            "Xog ku filan weli lama hayo."
        )
    }

    val p = data.optJSONObject("predictions") ?: JSONObject()

    val confidence = data.optJSONObject("confidence")
    val expected = data.optJSONObject("expectedGoals")
    val form = data.optJSONObject("form")

    val homeForm = form?.optJSONObject("home")
    val awayForm = form?.optJSONObject("away")

    return buildString {
        appendLine("1  •  ${p.optInt("homeWin")}%")
        appendLine("X  •  ${p.optInt("draw")}%")
        appendLine("2  •  ${p.optInt("awayWin")}%")

        appendLine()

        appendLine("Over 1.5  •  ${p.optInt("over15")}%")
        appendLine("Over 2.5  •  ${p.optInt("over25")}%")
        appendLine("BTTS  •  ${p.optInt("btts")}%")

        appendLine()

        appendLine("Correct Score")
        appendLine(
            "${p.optString("correctScore", "—")} • " +
                "${p.optInt("correctScoreProbability")}%"
        )

        if (confidence != null) {
            appendLine()
            appendLine("Heerka kalsoonida (qiyaas)")
            appendLine(
                "${confidence.optInt("score")}/100 • " +
                    confidence.optString("level", "—")
            )
        }

        if (expected != null) {
            appendLine()
            appendLine("Expected Goals")

            appendLine(
                "${expected.optDouble("home", 0.0)}  -  " +
                    "${expected.optDouble("away", 0.0)}"
            )
        }

        if (homeForm != null || awayForm != null) {
            appendLine()
            appendLine("Form-ka kooxaha")

            if (homeForm != null) {
                appendLine(
                    "Guriga: ${homeForm.optInt("wins")} Guul • " +
                        "${homeForm.optInt("draws")} Barbaro • " +
                        "${homeForm.optInt("losses")} Guuldarro"
                )

                appendLine(
                    "Goolal: ${homeForm.optDouble("scoredAverage", 0.0)} " +
                        "la dhaliyey / " +
                        "${homeForm.optDouble("concededAverage", 0.0)} " +
                        "laga dhaliyey"
                )
            }

            if (awayForm != null) {
                appendLine(
                    "Martida: ${awayForm.optInt("wins")} Guul • " +
                        "${awayForm.optInt("draws")} Barbaro • " +
                        "${awayForm.optInt("losses")} Guuldarro"
                )

                appendLine(
                    "Goolal: ${awayForm.optDouble("scoredAverage", 0.0)} " +
                        "la dhaliyey / " +
                        "${awayForm.optDouble("concededAverage", 0.0)} " +
                        "laga dhaliyey"
                )
            }
        }
    }.trim()
}

@Composable
fun FootballApp() {
    var matches by remember {
        mutableStateOf(emptyList<FootballMatch>())
    }

    var loading by remember {
        mutableStateOf(false)
    }

    var error by remember {
        mutableStateOf("")
    }

    var searchText by remember {
        mutableStateOf("")
    }

    var predictions by remember {
        mutableStateOf(mapOf<Int, String>())
    }

    var predictionLoading by remember {
        mutableStateOf(setOf<Int>())
    }

    var expandedLeagues by remember {
        mutableStateOf(setOf<String>())
    }

    var hasSetInitialExpanded by remember {
        mutableStateOf(false)
    }

    fun refresh() {
        loading = true
        error = ""

        networkExecutor.execute {
            try {
                val result = loadMatches()

                androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                    matches = result
                    loading = false

                    if (!hasSetInitialExpanded) {
                        expandedLeagues =
                            result.map { it.league }.toSet()

                        hasSetInitialExpanded = true
                    } else {
                        expandedLeagues =
                            expandedLeagues + result.map { it.league }
                    }
                }
            } catch (e: Exception) {
                androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                    error =
                        "Xogta lama soo qaadi karin: ${e.message}"

                    loading = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    val filteredMatches = matches.filter {
        it.home.contains(searchText, ignoreCase = true) ||
            it.away.contains(searchText, ignoreCase = true) ||
            it.league.contains(searchText, ignoreCase = true)
    }

    val leagueGroups =
        filteredMatches.groupBy { it.league }.toSortedMap()

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(horizontal = 16.dp)
        ) {

            Spacer(Modifier.height(22.dp))

            Column {
                Text(
                    "FOOTBALL",
                    color = White,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    "PREDICTIONS",
                    color = Green,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )

                Text(
                    "Football statistics & predictions",
                    color = Muted,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                "Kulamada Kubadda",
                color = White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Kulamada maanta iyo maalmaha soo socda",
                color = Muted,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        "Raadi koox ama horyaal...",
                        color = Muted
                    )
                },
                shape = RoundedCornerShape(13.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = White,
                    unfocusedTextColor = White,
                    focusedBorderColor = Green,
                    unfocusedBorderColor = Muted,
                    cursorColor = Green
                )
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = { refresh() },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = DarkBackground
                )
            ) {
                Text(
                    if (loading) {
                        "Xogta waa la soo qaadayaa..."
                    } else {
                        "CUSBOONAYSII KULAMADA"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))

            if (loading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = Green,
                    trackColor = CardBackground
                )
            }

            if (error.isNotEmpty()) {
                Text(
                    error,
                    color = Color.Red,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }

            if (!loading &&
                filteredMatches.isEmpty() &&
                error.isEmpty()
            ) {
                Text(
                    if (searchText.isBlank()) {
                        "Kulamo lama helin."
                    } else {
                        "Wax natiijo ah lama helin."
                    },
                    color = White,
                    modifier = Modifier.padding(16.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = 18.dp
                )
            ) {

                items(
                    leagueGroups.toList(),
                    key = { it.first }
                ) { group ->

                    val league = group.first
                    val leagueMatches = group.second

                    val isExpanded =
                        league in expandedLeagues

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        shape = RoundedCornerShape(15.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = CardBackground
                        )
                    ) {
                        Column {

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedLeagues =
                                            if (isExpanded) {
                                                expandedLeagues - league
                                            } else {
                                                expandedLeagues + league
                                            }
                                    }
                                    .padding(
                                        horizontal = 15.dp,
                                        vertical = 15.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Column(
                                    Modifier.weight(1f)
                                ) {
                                    Text(
                                        league,
                                        color = Green,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )

                                    Text(
                                        "${leagueMatches.size} kulan",
                                        color = Muted,
                                        fontSize = 11.sp
                                    )
                                }

                                Text(
                                    if (isExpanded) "−" else "+",
                                    color = Green,
                                    fontSize = 25.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isExpanded) {
                                leagueMatches.forEach { match ->

                                    HorizontalDivider(
                                        color = DarkBackground.copy(
                                            alpha = 0.8f
                                        )
                                    )

                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp)
                                    ) {

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment =
                                                Alignment.CenterVertically
                                        ) {

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment =
                                                    Alignment.CenterHorizontally
                                            ) {
                                                TeamCrest(match.homeCrest)

                                                Text(
                                                    match.home,
                                                    color = White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            Text(
                                                "VS",
                                                color = Green,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                horizontalAlignment =
                                                    Alignment.CenterHorizontally
                                            ) {
                                                TeamCrest(match.awayCrest)

                                                Text(
                                                    match.away,
                                                    color = White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(10.dp))

                                        Text(
                                            "Waqtiga Somaliland: ${match.time}",
                                            color = Muted,
                                            fontSize = 12.sp,
                                            modifier = Modifier.align(
                                                Alignment.CenterHorizontally
                                            )
                                        )

                                        Spacer(Modifier.height(12.dp))

                                        Button(
                                            onClick = {
                                                if (match.id !in predictionLoading) {

                                                    predictionLoading =
                                                        predictionLoading + match.id

                                                    networkExecutor.execute {
                                                        val result = try {
                                                            makePredictionText(
                                                                getData(
                                                                    "$API/predict?" +
                                                                        "homeTeamId=${match.homeId}" +
                                                                        "&awayTeamId=${match.awayId}"
                                                                )
                                                            )
                                                        } catch (e: Exception) {
                                                            "Saadaasha lama helin: ${e.message}"
                                                        }

                                                        androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                                                            predictions =
                                                                predictions + (
                                                                    match.id to result
                                                                )

                                                            predictionLoading =
                                                                predictionLoading - match.id
                                                        }
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp),
                                            shape = RoundedCornerShape(11.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Green,
                                                contentColor = DarkBackground
                                            )
                                        ) {
                                            Text(
                                                if (match.id in predictionLoading) {
                                                    "SAADAASHA WAA LA XISAABINAYAA..."
                                                } else {
                                                    "SOO SAAR SAADAASHA"
                                                },
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                        }

                                        predictions[match.id]?.let { prediction ->

                                            Spacer(Modifier.height(12.dp))

                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(12.dp),
                                                color = DarkBackground
                                            ) {
                                                Column(
                                                    Modifier.padding(13.dp)
                                                ) {
                                                    Text(
                                                        "SAADAASHA ENGINE-KA",
                                                        color = Green,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )

                                                    Spacer(Modifier.height(8.dp))

                                                    Text(
                                                        prediction,
                                                        color = White,
                                                        fontSize = 13.sp,
                                                        lineHeight = 22.sp
                                                    )

                                                    Spacer(Modifier.height(6.dp))

                                                    Text(
                                                        "Ogow: Confidence-ku waa qiyaas uu model-ku sameeyo, mana aha dammaanad saxnaan.",
                                                        color = Muted,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Text(
                "FOOTBALL PREDICTIONS • STATISTICAL ANALYSIS",
                color = Muted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
            )
        }
    }
}
