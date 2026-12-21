package com.example.footballprediction

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
                .background(Color(0xFF101B2D))
                .padding(16.dp)
        ) {
            Text(
                "FOOTBALL PREDICTION",
                color = Color(0xFF20C997),
                fontSize = 23.sp
            )

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { refresh() },
                enabled = !loading
            ) {
                Text(if (loading) "Xogta waa la soo qaadayaa..." else "Cusboonaysii kulamada")
            }

            if (error.isNotEmpty()) {
                Text(error, color = Color.Red)
            }

            if (!loading && matches.isEmpty() && error.isEmpty()) {
                Text("Kulamo lama helin.", color = Color.White)
            }

            LazyColumn {
                items(matches) { match ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF1B2A40)
                        )
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(match.league, color = Color(0xFF20C997))
                            Spacer(Modifier.height(6.dp))

                            Text(
                                "${match.home}  VS  ${match.away}",
                                color = Color.White,
                                fontSize = 17.sp
                            )

                            Text(match.time, color = Color.LightGray)

                            Spacer(Modifier.height(8.dp))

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
                                                    1: ${p.optInt("homeWin")}%
                                                    X: ${p.optInt("draw")}%
                                                    2: ${p.optInt("awayWin")}%

                                                    Over 1.5: ${p.optInt("over15")}%
                                                    Over 2.5: ${p.optInt("over25")}%
                                                    BTTS: ${p.optInt("btts")}%

                                                    Correct Score: ${p.optString("correctScore")}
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
                                }
                            ) {
                                Text("Soo saar saadaasha")
                            }

                            predictions[match.id]?.let {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    it,
                                    color = Color.White,
                                    lineHeight = 23.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
