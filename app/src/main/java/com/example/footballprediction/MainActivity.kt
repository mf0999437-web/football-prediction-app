package com.example.footballprediction

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val preferences = getSharedPreferences("settings", Context.MODE_PRIVATE)

        setContent {
            FootballApp(
                initialEnglish = preferences.getBoolean("english", false),
                onLanguageChange = { english ->
                    preferences.edit().putBoolean("english", english).apply()
                }
            )
        }
    }
}
