package com.aextube.tv.ui.onboarding

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.aextube.tv.data.lan.LanActionResult
import com.aextube.tv.data.lan.LanUploadServer
import com.aextube.tv.data.lan.NetworkUtils
import com.aextube.tv.data.lan.QrCodeGenerator
import com.aextube.tv.ui.components.TvFocusCard
import com.aextube.tv.ui.theme.AexColors
import com.aextube.tv.ui.theme.UbuntuMonoFontFamily
import com.aextube.tv.ui.theme.aexGlassSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.random.Random

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun LanUploadOverlay(
    onImportUrl: suspend (type: String, name: String, url: String) -> LanActionResult,
    onUploadM3u: suspend (name: String, stream: InputStream) -> LanActionResult,
    onUploadEpg: suspend (stream: InputStream) -> LanActionResult,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var restartSeed by remember { mutableIntStateOf(0) }
    var serverUrl by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var statusText by remember { mutableStateOf("Starting local upload server...") }
    var timedOut by remember { mutableStateOf(false) }
    var activeServer by remember { mutableStateOf<LanUploadServer?>(null) }
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }

    // Stop ephemeral HTTP server immediately if user backgrounds the app
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val srv = activeServer
                activeServer = null
                if (srv != null) {
                    timedOut = true
                    statusText = "Server stopped in background. Press Restart Server."
                    Thread { runCatching { srv.stop() } }.apply { isDaemon = true }.start()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(restartSeed) {
        timedOut = false
        statusText = "Starting local upload server..."
        var started: LanUploadServer? = null
        val tempDir = context.cacheDir.resolve("lan_tmp")

        try {
            val result = withContext(Dispatchers.IO) {
                val ip = NetworkUtils.findLanIpv4Address() ?: return@withContext null
                val token = NetworkUtils.generateSessionToken(8)
                var boundPort = -1
                for (attempt in 0 until 8) {
                    val candidatePort = Random.nextInt(8200, 8999)
                    val srv = LanUploadServer(
                        hostname = ip,
                        port = candidatePort,
                        sessionToken = token,
                        onImportUrl = { type, name, url ->
                            withContext(Dispatchers.Main) {
                                statusText = "Receiving ${type.uppercase()} URL from phone..."
                            }
                            val res = onImportUrl(type, name, url)
                            withContext(Dispatchers.Main) { statusText = res.message }
                            res
                        },
                        onUploadM3u = { name, stream ->
                            withContext(Dispatchers.Main) {
                                statusText = "Importing uploaded M3U file..."
                            }
                            val res = onUploadM3u(name, stream)
                            withContext(Dispatchers.Main) { statusText = res.message }
                            res
                        },
                        onUploadEpg = { stream ->
                            withContext(Dispatchers.Main) {
                                statusText = "Importing uploaded XMLTV EPG..."
                            }
                            val res = onUploadEpg(stream)
                            withContext(Dispatchers.Main) { statusText = res.message }
                            res
                        },
                        tempDir = tempDir,
                    )
                    try {
                        srv.start(5_000, true)
                        started = srv
                        boundPort = candidatePort
                        break
                    } catch (_: Exception) {
                        runCatching { srv.stop() }
                    }
                }
                val s = started ?: return@withContext Triple<LanUploadServer?, String?, Bitmap?>(null, null, null)
                val url = "http://$ip:$boundPort/?token=$token"
                val bmp = runCatching { QrCodeGenerator.generate(url, 320) }.getOrNull()
                Triple(s, url, bmp)
            }

            if (result == null) {
                serverUrl = null
                qrBitmap = null
                statusText = "No active Wi-Fi or Ethernet connection detected."
            } else if (result.first != null) {
                activeServer = result.first
                serverUrl = result.second
                qrBitmap = result.third
                statusText = "Waiting for your phone on the same Wi-Fi / LAN..."

                // 10-minute inactivity auto-shutdown guard
                val srv = result.first!!
                while (activeServer === srv) {
                    delay(15_000L)
                    if (System.currentTimeMillis() - srv.lastActivityEpochMs > 10L * 60L * 1000L) {
                        withContext(Dispatchers.IO) { runCatching { srv.stop() } }
                        activeServer = null
                        timedOut = true
                        statusText = "Server stopped after 10 minutes of inactivity."
                        break
                    }
                }
            } else {
                serverUrl = null
                qrBitmap = null
                statusText = "Unable to start local HTTP server. Press Restart Server."
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) {
                runCatching { started?.stop() }
            }
            if (activeServer === started) activeServer = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AexColors.SlateBg.copy(alpha = 0.88f))
            .padding(horizontal = 44.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .aexGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    accentTint = AexColors.AccentBlue,
                    surfaceAlpha = 0.92f,
                )
                .padding(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            // Left: QR Code
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = qrBitmap
                if (bmp != null && !timedOut) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "LAN Upload QR Code",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = if (timedOut) "Server\nStopped" else "No LAN",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                    )
                }
            }

            // Right: Instructions & Actions
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Upload from Phone (LAN QR)",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "1. Make sure your phone and TV are on the same Wi-Fi / LAN.\n2. Scan the QR code (or open the link below in your phone browser).\n3. Paste an M3U/EPG URL or upload a local .m3u8 / .xml.gz file.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                serverUrl?.let { url ->
                    Text(
                        text = url,
                        fontSize = 13.sp,
                        fontFamily = UbuntuMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = AexColors.AccentSky,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AexColors.SlateBg)
                            .border(1.dp, AexColors.SlateBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }

                Text(
                    text = statusText,
                    fontSize = 14.sp,
                    color = AexColors.AccentSky,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvFocusCard(
                        onClick = { restartSeed++ },
                        shape = RoundedCornerShape(12.dp),
                        containerColor = AexColors.SlateSurfaceHigh,
                        focusedContainerColor = AexColors.AccentBlue,
                    ) {
                        Text(
                            text = "Restart Server",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = AexColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                    TvFocusCard(
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(closeFocus),
                        shape = RoundedCornerShape(12.dp),
                        containerColor = AexColors.AccentBlue,
                        focusedContainerColor = AexColors.AccentSky,
                    ) {
                        Text(
                            text = "Close",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}
