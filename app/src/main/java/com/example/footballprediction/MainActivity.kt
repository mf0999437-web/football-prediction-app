package com.example.footballprediction

import android.os.Bundle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
private val White = Color(0xFFFFFFFF)
private val Muted = Color(0xFF9EADBD)

data class FootballMatch(
    val id: Int,
    val homeId: Int,
    val awayId: Int,
    val home: String,
    val away: String,
    val league: String,
    val time: String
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
        JSONObject(connection.inputStream.bufferedReader().use {
            it.readText()
        })
    } finally {
        connection.disconnect()
    }
}

fun loadMatches(): List<FootballMatch> {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")

    val today = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    val from = format.format(today.time)

    today.add(Calendar.DAY_OF_MONTH, 2)
    val to = format.format(today.time)

    val data = getData(
        "$API/matches?dateFrom=$from&dateTo=$to"
    )

    val array = data.optJSONArray("matches")
        ?: return emptyList()

    val result = mutableListOf<FootballMatch>()

    for (i in 0 until array.length()) {
        val item = array.getJSONObject(i)

        val homeTeam = item.optJSONObject("homeTeam") ?: continue
        val awayTeam = item.optJSONObject("awayTeam") ?: continue

        val homeId = homeTeam.optInt("id")
        val awayId = awayTeam.optInt("id")

        if (homeId == 0 || awayId == 0) continue

        val competition = item.optJSONObject("competition")

        result.add(
            FootballMatch(
                id = item.optInt("id"),
                homeId = homeId,
                awayId = awayId,
                home = homeTeam.optString("name"),
                away = awayTeam.optString("name"),
                league = competition?.optString("name") ?: "Football",
                time = item.optString("utcDate").take(16).replace("T", " ")
            )
        )
    }

    return result
}

@Composable
fun FootballApp() {
    var matches by remember { mutableStateOf(emptyList<FootballMatch>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var predictions by remember { mutableStateOf(mapOf<Int, String>()) }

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

            // HEADER
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Green,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("⚽", fontSize = 29.sp)
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "FOOTBALL",
                        color = White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        "PREDICTIONS",
                        color = Green,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                }

                Surface(
                    color = Color(0xFF193D39),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        "● LIVE",
                        color = Green,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        )
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // MATCHES TITLE
            Text(
                "Kulamada Kubadda",
                color = White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(4.dp))

            Text(
                "Kulamada maanta iyo maalmaha soo socda",
                color = Muted,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(16.dp))

            // REFRESH BUTTON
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
                    else "↻  CUSBOONAYSII KULAMADA",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(14.dp))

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
                    color = Color(0xFFFF7777),
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }

            if (!loading && matches.isEmpty() && error.isEmpty()) {
                Surface(
                    color = CardBackground,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("⚽", fontSize = 35.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Kulamo lama helin",
                            color = White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Mar kale isku day inaad cusboonaysiiso.",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // MATCH LIST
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

                            // LEAGUE
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "🏆",
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    match.league,
                                    color = Green,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.height(15.dp))

                            // TEAMS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("🏠", fontSize = 23.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        match.home,
                                        color = White,
                                        fontSize = 14.sp,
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
                                    Text("✈️", fontSize = 23.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        match.away,
                                        color = White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                "🕒  ${match.time} UTC",
                                color = Muted,
                                fontSize = 12.sp,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )

                            Spacer(Modifier.height(14.dp))

                            // PREDICTION BUTTON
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
                                                    ${p.optString("correctScore")}  •  ${p.optInt("correctScoreProbability")}%
                                                    """.trimIndent()
                                                }

                                            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                                                predictions = predictions + (match.id to prediction)
                                            }
                                        } catch (e: Exception) {
                                            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                                                predictions = predictions + (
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
                                    "⚡  SOO SAAR SAADAASHA",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }

                            // PREDICTION RESULT
                            predictions[match.id]?.let { prediction ->

                                Spacer(Modifier.height(14.dp))

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF0B1928)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Text(
                                            "📊  SAADAASHA ENGINE-KA",
                                            color = Green,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )

                                        Spacer(Modifier.height(10.dp))

                                        Text(
                                            prediction,
                                            color = White,
                                            fontSize = 14.sp,
                                            lineHeight = 25.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // BOTTOM FOOTER
            Text(
                "FOOTBALL PREDICTIONS  •  STATISTICAL ANALYSIS",
                color = Muted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 10.dp)
            )
        }
    }
}
