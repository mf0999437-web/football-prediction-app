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

private val Navy = Color(0xFF101B2D)
private val Green = Color(0xFF20C997)
private val CardColor = Color(0xFF1B2A40)

data class Match(val league: String, val home: String, val away: String, val time: String, val pick: String, val confidence: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FootballApp() }
    }
}

@Composable
fun FootballApp() {
    var selected by remember { mutableStateOf("Maanta") }
    val matches = listOf(
        Match("Premier League", "Arsenal", "Chelsea", "20:00", "1X", "72%"),
        Match("La Liga", "Real Madrid", "Sevilla", "21:00", "1", "78%"),
        Match("Serie A", "Inter", "Roma", "22:00", "Over 1.5", "69%"),
        Match("Bundesliga", "Dortmund", "Leipzig", "22:30", "BTTS", "65%")
    )
    MaterialTheme {
        Column(Modifier.fillMaxSize().background(Navy).padding(18.dp)) {
            Text("FOOTBALL AI", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Saadaasha Kubadda", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Nooca koowaad • Xog tusaale ah", color = Color.LightGray, fontSize = 12.sp)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Maanta", "Soo socda", "Natiijooyin").forEach { tab ->
                    FilterChip(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        label = { Text(tab) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Green,
                            selectedLabelColor = Navy,
                            labelColor = Color.White
                        )
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(if (selected == "Natiijooyin") "Natiijooyinkii ugu dambeeyey" else "Ciyaaraha la eegayo",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(matches) { match ->
                    MatchCard(match, selected == "Natiijooyin")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Ogow: Saadaashani waa tusaale tijaabo ah; weli kuma xidhna xog ciyaareed toos ah.",
                color = Color(0xFFFFD166), fontSize = 11.sp
            )
        }
    }
}

@Composable
fun MatchCard(match: Match, results: Boolean) {
    Column(
        Modifier.fillMaxWidth().background(CardColor, RoundedCornerShape(16.dp)).padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(match.league, color = Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(if (results) "Dhamaatay" else match.time, color = Color.LightGray, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(match.home, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("VS", color = Color.Gray, fontSize = 12.sp)
            Text(match.away, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Color(0xFF34445B))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Saadaal: ${match.pick}", color = Color.White, fontSize = 13.sp)
            Text("Kalsooni: ${match.confidence}", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
