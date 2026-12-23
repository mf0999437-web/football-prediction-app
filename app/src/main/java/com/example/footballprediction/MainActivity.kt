package com.example.footballprediction

import android.os.Bundle
import android.graphics.BitmapFactory
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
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

private val executor = Executors.newSingleThreadExecutor()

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
        JSONObject(
            connection.inputStream.bufferedReader().use {
                it.readText()
            }
        )
    } finally {
        connection.disconnect()
    }
}

fun loadMatches(): List<FootballMatch> {
    // Taariikhda iyo saacadda Somaliland (UTC+3).
    val somalilandZone = TimeZone.getTimeZone("Africa/Mogadishu")
    val utcZone = TimeZone.getTimeZone("UTC")

    val localCalendar = Calendar.getInstance(somalilandZone)
    val localDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = somalilandZone
    }

    val localFrom = localDateFormat.format(localCalendar.time)
    val endCalendar = localCalendar.clone() as Calendar
    endCalendar.add(Calendar.DAY_OF_MONTH, 2)
    val localTo = localDateFormat.format(endCalendar.time)

    // Codso UTC range ballaaran, dabadeed ku shaandhee maalmaha Somaliland.
    val utcCalendar = Calendar.getInstance(utcZone).apply {
        time = localCalendar.time
        add(Calendar.DAY_OF_MONTH, -1)
    }
    val utcDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = utcZone
    }
    val requestFrom = utcDateFormat.format(utcCalendar.time)

    utcCalendar.time = endCalendar.time
    utcCalendar.add(Calendar.DAY_OF_MONTH, 1)
    val requestTo = utcDateFormat.format(utcCalendar.time)

    // Worker-ku wuxuu ku daraa 12-ka tartan ee qorshaha Free hal API request.
    val data = getData("$API/matches?dateFrom=$requestFrom&dateTo=$requestTo")
    val array = data.optJSONArray("matches") ?: return emptyList()

    val displayFormat = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.US).apply {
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

        val rawUtcDate = item.optString("utcDate")
        val matchInstant = try {
            // ISO-8601 UTC date, including optional milliseconds.
            val isoFormat = SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss'Z'",
                Locale.US
            ).apply { timeZone = utcZone }
            isoFormat.parse(rawUtcDate)
        } catch (_: Exception) {
            null
        } ?: continue

        val localMatchDate = localDateFormat.format(matchInstant)
        if (localMatchDate < localFrom || localMatchDate > localTo) continue

        val competition = item.optJSONObject("competition")
        val match = FootballMatch(
            id = item.optInt("id"),
            homeId = homeId,
            awayId = awayId,
            home = homeTeam.optString("name"),
            away = awayTeam.optString("name"),
            league = competition?.optString("name") ?: "Football",
            time = displayFormat.format(matchInstant),
            homeCrest = homeTeam.optString("crest"),
            awayCrest = awayTeam.optString("crest")
        )
        result.add(Pair(matchInstant.time, match))
    }

    return result.sortedBy { it.first }.map { it.second }
}

// Soo dejinta logo-ga kooxda
@Composable
fun TeamCrest(url: String) {
    val context = LocalContext.current
    var loaded by remember(url) { mutableStateOf(false) }

    val imageView = remember(url) {
        ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
    }

    LaunchedEffect(url) {
        loaded = false

        if (url.startsWith("https://")) {
            executor.execute {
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
                    // Logo lama helin; meel bannaan ayaa muuqanaysa.
                }
            }
        }
    }

    Box(
        modifier = Modifier.size(48.dp),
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

@Composable
fun FootballApp() {
    var matches by remember {
        mutableStateOf(emptyList<FootballMatch>())
    }

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    var predictions by remember {
        mutableStateOf(mapOf<Int, String>())
    }

    fun refresh() {
        loading = true
        error = ""

        executor.execute {
            try {
                val result = loadMatches()

                androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                    matches = result
                    loading = false
                }
            } catch (e: Exception) {
                androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                    error = "Xogta lama soo qaadi karin: ${e.message}"
                    loading = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        refresh()
    }

    MaterialTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(horizontal = 16.dp)
        ) {

            Spacer(Modifier.height(22.dp))

            // HEADER: Logo kubbadda lagama isticmaalin gudaha app-ka.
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

            Spacer(Modifier.height(24.dp))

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

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { refresh() },
                enabled = !loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Green,
                    contentColor = DarkBackground
                )
            ) {
                Text(
                    if (loading) "Xogta waa la soo qaadayaa..."
                    else "CUSBOONAYSII KULAMADA",
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))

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
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            if (!loading && matches.isEmpty() && error.isEmpty()) {
                Text(
                    "Kulamo lama helin.",
                    color = White,
                    modifier = Modifier.padding(16.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(matches) { match ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = CardBackground
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {

                            Text(
                                match.league,
                                color = Green,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(Modifier.height(15.dp))

                            // LABADA KOOXOOD IYO LOGO-YOODA
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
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
                                    horizontalAlignment = Alignment.CenterHorizontally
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

                            Spacer(Modifier.height(12.dp))

                            Text(
                                "Waqtiga Somaliland: ${match.time}",
                                color = Muted,
                                fontSize = 12.sp,
                                modifier = Modifier.align(
                                    Alignment.CenterHorizontally
                                )
                            )

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    executor.execute {
                                        try {
                                            val data = getData(
                                                "$API/predict?homeTeamId=${match.homeId}&awayTeamId=${match.awayId}"
                                            )

                                            val prediction =
                                                if (!data.optBoolean("available")) {
                                                    data.optString("message")
                                                } else {
                                                    val p = data.getJSONObject("predictions")

                                                    """
                                                    1  •  ${p.optInt("homeWin")}%
                                                    X  •  ${p.optInt("draw")}%
                                                    2  •  ${p.optInt("awayWin")}%

                                                    Over 1.5  •  ${p.optInt("over15")}%
                                                    Over 2.5  •  ${p.optInt("over25")}%
                                                    BTTS  •  ${p.optInt("btts")}%

                                                    Correct Score
                                                    ${p.optString("correctScore")} • ${p.optInt("correctScoreProbability")}%
                                                    """.trimIndent()
                                                }

                                            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                                                predictions =
                                                    predictions + (
                                                        match.id to prediction
                                                    )
                                            }

                                        } catch (e: Exception) {
                                            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                                                predictions =
                                                    predictions + (
                                                        match.id to "Saadaasha lama helin: ${e.message}"
                                                    )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Green,
                                    contentColor = DarkBackground
                                )
                            ) {
                                Text(
                                    "SOO SAAR SAADAASHA",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }

                            predictions[match.id]?.let { prediction ->

                                Spacer(Modifier.height(14.dp))

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = DarkBackground
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Text(
                                            "SAADAASHA ENGINE-KA",
                                            color = Green,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )

                                        Spacer(Modifier.height(10.dp))

                                        Text(
                                            prediction,
                                            color = White,
                                            fontSize = 14.sp,
                                            lineHeight = 25.sp
                                        )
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
