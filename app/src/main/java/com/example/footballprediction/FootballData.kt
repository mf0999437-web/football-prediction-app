package com.example.footballprediction

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors

internal const val API =
    "https://shy-flower-e55f.mf0999437.workers.dev"

internal val networkExecutor = Executors.newSingleThreadExecutor()
internal val imageExecutor = Executors.newFixedThreadPool(3)

data class FootballMatch(
    val id: Int,
    val homeId: Int,
    val awayId: Int,
    val home: String,
    val away: String,
    val league: String,
    val time: String,
    val homeCrest: String,
    val awayCrest: String,
    val kickoff: Long = 0L,
    val status: String = "",
    val homeScore: Int? = null,
    val awayScore: Int? = null
)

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
            awayCrest = awayTeam.optString("crest"),
            kickoff = matchInstant.time,
            status = item.optString("status"),
            homeScore = fullTimeGoals(item, "home"),
            awayScore = fullTimeGoals(item, "away")
        )

        result.add(matchInstant.time to match)
    }

    return result.sortedBy { it.first }.map { it.second }
}

private fun fullTimeGoals(item: JSONObject, side: String): Int? {
    val fullTime = item.optJSONObject("score")?.optJSONObject("fullTime") ?: return null
    return if (fullTime.isNull(side)) null else fullTime.optInt(side)
}

enum class MatchPhase { LIVE, FINISHED, UPCOMING, POSTPONED, SUSPENDED, CANCELLED, UNKNOWN }

fun matchPhase(match: FootballMatch, now: Long): MatchPhase =
    when (match.status) {
        "IN_PLAY", "PAUSED", "LIVE", "EXTRA_TIME", "PENALTY_SHOOTOUT" -> MatchPhase.LIVE
        "FINISHED", "AWARDED" -> MatchPhase.FINISHED
        "SCHEDULED", "TIMED" -> MatchPhase.UPCOMING
        "POSTPONED" -> MatchPhase.POSTPONED
        "SUSPENDED" -> MatchPhase.SUSPENDED
        "CANCELLED" -> MatchPhase.CANCELLED
        else -> if (match.kickoff > now) MatchPhase.UPCOMING else MatchPhase.UNKNOWN
    }

private fun somalilandFormat(pattern: String) =
    SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Africa/Mogadishu")
    }

fun localDay(millis: Long): String = somalilandFormat("yyyy-MM-dd").format(java.util.Date(millis))

fun localClock(millis: Long): String = somalilandFormat("HH:mm").format(java.util.Date(millis))

fun localShortDate(millis: Long): String = somalilandFormat("dd MMM").format(java.util.Date(millis))

data class TeamForm(
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val scoredAverage: Double,
    val concededAverage: Double
)

data class Prediction(
    val available: Boolean,
    val message: String = "",
    val homeWin: Int = 0,
    val draw: Int = 0,
    val awayWin: Int = 0,
    val over15: Int = 0,
    val over25: Int = 0,
    val btts: Int = 0,
    val correctScore: String = "—",
    val correctScoreProbability: Int = 0,
    val hasConfidence: Boolean = false,
    val confidenceScore: Int = 0,
    val confidenceLevel: String = "—",
    val hasExpectedGoals: Boolean = false,
    val expectedHome: Double = 0.0,
    val expectedAway: Double = 0.0,
    val homeForm: TeamForm? = null,
    val awayForm: TeamForm? = null
)

private fun parseForm(form: JSONObject?): TeamForm? =
    form?.let {
        TeamForm(
            wins = it.optInt("wins"),
            draws = it.optInt("draws"),
            losses = it.optInt("losses"),
            scoredAverage = it.optDouble("scoredAverage", 0.0),
            concededAverage = it.optDouble("concededAverage", 0.0)
        )
    }

fun parsePrediction(data: JSONObject): Prediction {
    if (!data.optBoolean("available")) {
        return Prediction(available = false, message = data.optString("message", ""))
    }

    val p = data.optJSONObject("predictions") ?: JSONObject()

    val confidence = data.optJSONObject("confidence")
    val expected = data.optJSONObject("expectedGoals")
    val form = data.optJSONObject("form")

    return Prediction(
        available = true,
        homeWin = p.optInt("homeWin"),
        draw = p.optInt("draw"),
        awayWin = p.optInt("awayWin"),
        over15 = p.optInt("over15"),
        over25 = p.optInt("over25"),
        btts = p.optInt("btts"),
        correctScore = p.optString("correctScore", "—"),
        correctScoreProbability = p.optInt("correctScoreProbability"),
        hasConfidence = confidence != null,
        confidenceScore = confidence?.optInt("score") ?: 0,
        confidenceLevel = confidence?.optString("level", "—") ?: "—",
        hasExpectedGoals = expected != null,
        expectedHome = expected?.optDouble("home", 0.0) ?: 0.0,
        expectedAway = expected?.optDouble("away", 0.0) ?: 0.0,
        homeForm = parseForm(form?.optJSONObject("home")),
        awayForm = parseForm(form?.optJSONObject("away"))
    )
}

fun fetchPrediction(match: FootballMatch): Prediction =
    parsePrediction(
        getData(
            "$API/predict?" +
                "homeTeamId=${match.homeId}" +
                "&awayTeamId=${match.awayId}"
        )
    )
