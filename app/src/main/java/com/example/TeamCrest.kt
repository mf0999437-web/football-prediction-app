package com.example.footballprediction

import android.graphics.BitmapFactory
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun TeamCrest(url: String, name: String, size: Dp = 52.dp) {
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
        Modifier
            .size(size)
            .background(if (loaded) Color(0xFFF4F7FF) else Palette.SurfaceHigh, CircleShape)
            .padding(size / 8),
        contentAlignment = Alignment.Center
    ) {
        if (!loaded) {
            // Initials are shown while loading, or when the image cannot be decoded.
            Text(
                initials(name),
                color = Palette.TextSoft,
                fontSize = (size.value / 3.4f).sp,
                fontWeight = FontWeight.Bold
            )
        }

        // The ImageView stays attached so that imageView.post() above actually runs.
        key(url) {
            AndroidView(
                factory = { imageView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun initials(name: String): String =
    name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.take(1).uppercase() }
