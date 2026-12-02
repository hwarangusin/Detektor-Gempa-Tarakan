package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.remote.NetworkModule
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

@Composable
fun CreatorMiniLogo(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                val w = this.size.width
                val h = this.size.height

                // Outer diamond shield accent
                val shield = Path().apply {
                    moveTo(w * 0.5f, 0f)
                    lineTo(w, h * 0.35f)
                    lineTo(w * 0.82f, h)
                    lineTo(w * 0.18f, h)
                    lineTo(0f, h * 0.35f)
                    close()
                }
                drawPath(
                    path = shield,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            SignalCyan.copy(alpha = 0.22f),
                            AmberAlert.copy(alpha = 0.18f)
                        )
                    )
                )
                drawPath(
                    path = shield,
                    color = SignalCyan.copy(alpha = 0.7f),
                    style = Stroke(width = 1.3.dp.toPx(), join = StrokeJoin.Round)
                )

                // Stylized seismic crest / W monogram pulse
                val pulse = Path().apply {
                    moveTo(w * 0.14f, h * 0.55f)
                    lineTo(w * 0.32f, h * 0.55f)
                    lineTo(w * 0.42f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.78f)
                    lineTo(w * 0.64f, h * 0.34f)
                    lineTo(w * 0.74f, h * 0.55f)
                    lineTo(w * 0.88f, h * 0.55f)
                }
                drawPath(
                    path = pulse,
                    color = AmberAlert,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(
                    color = SignalCyan,
                    radius = 2.dp.toPx(),
                    center = Offset(w * 0.5f, h * 0.15f)
                )
            }
        }
    }
}

@Composable
fun CompactCreatorFooterBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("creator_compact_badge"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CreatorMiniLogo(size = 34.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Creator by @Cikgu Wawan Budiyatno.SP,d.Gr",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Design 2027 • Sepenuhnya gratis untuk masyarakat Tarakan – Kalimantan Utara",
                    style = MaterialTheme.typography.labelSmall,
                    color = SafeEmerald
                )
            }
        }
    }
}

@Composable
fun AppInformationCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("app_information_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CreatorMiniLogo(size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Informasi Aplikasi",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Creator by @Cikgu Wawan Budiyatno.SP,d.Gr",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SignalCyan
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberAlert.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Design 2027",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AmberAlert,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SafeEmerald.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, SafeEmerald.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "Aplikasi ini sepenuhnya gratis untuk masyarakat Tarakan – Kalimantan Utara sebagai sarana kewaspadaan dini gempa bumi, tsunami, dan edukasi Sesar Tarakan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                enabled = !isCheckingUpdate,
                onClick = {
                    isCheckingUpdate = true
                    updateStatusText = "Memeriksa pembaruan aplikasi..."
                    coroutineScope.launch {
                        val checkResult = checkLatestReleaseUrl()
                        isCheckingUpdate = false
                        val targetUrl = checkResult.downloadOrPageUrl
                        updateStatusText = checkResult.statusMessage
                        if (targetUrl != null) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCyan,
                    contentColor = Color(0xFF06131D)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("app_update_button")
            ) {
                if (isCheckingUpdate) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF06131D)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Memeriksa Update...",
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = "Update Aplikasi",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Update",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            updateStatusText?.let { status ->
                Text(
                    text = "$status (Versi terpasang: v${BuildConfig.VERSION_NAME})",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalCyan
                )
            }

            Text(
                text = "Sumber Data Resmi: BMKG (Badan Meteorologi, Klimatologi, dan Geofisika) & USGS.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class AppUpdateCheckResult(
    val downloadOrPageUrl: String?,
    val statusMessage: String
)

private suspend fun checkLatestReleaseUrl(): AppUpdateCheckResult = withContext(Dispatchers.IO) {
    val apiEndpoint = "https://api.github.com/repos/hwarangusin/Detektor-Gempa-Tarakan/releases/latest"
    val fallbackReleasesPage = "https://github.com/hwarangusin/Detektor-Gempa-Tarakan/releases"
    runCatching {
        val request = Request.Builder()
            .url(apiEndpoint)
            .header("Accept", "application/vnd.github+json")
            .build()
        NetworkModule.httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return@use AppUpdateCheckResult(
                    downloadOrPageUrl = fallbackReleasesPage,
                    statusMessage = "Membuka halaman update versi terbaru."
                )
            }
            val bodyStr = response.body?.string().orEmpty()
            val json = JSONObject(bodyStr)
            val tagName = json.optString("tag_name", "").ifBlank { "terbaru" }
            val htmlUrl = json.optString("html_url", fallbackReleasesPage)
            val assets = json.optJSONArray("assets")
            var apkDownloadUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val downloadUrl = asset.optString("browser_download_url", "")
                    if (downloadUrl.endsWith(".apk", ignoreCase = true)) {
                        apkDownloadUrl = downloadUrl
                        break
                    }
                }
            }
            AppUpdateCheckResult(
                downloadOrPageUrl = apkDownloadUrl ?: htmlUrl,
                statusMessage = "Update $tagName siap dibuka."
            )
        }
    }.getOrElse {
        AppUpdateCheckResult(
            downloadOrPageUrl = null,
            statusMessage = "Gagal memeriksa update. Periksa koneksi internet Anda."
        )
    }
}
