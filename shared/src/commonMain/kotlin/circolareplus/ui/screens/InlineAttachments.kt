package circolareplus.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import circolareplus.data.AppContainer
import circolareplus.data.remote.dto.ContentAttachmentDto
import circolareplus.design.*
import circolareplus.platform.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Cache LRU in memoria (budget ~24 MB) per evitare riscaricamenti durante lo scorrimento.
 * Accesso consentito esclusivamente dal thread Main (KMP commonMain non ha `synchronized`).
 */
private object AttachmentMediaCache {
    private const val MAX_BYTES_BUDGET = 24L * 1024L * 1024L

    private class CacheEntry(
        var bytes: ByteArray? = null,
        var bitmap: ImageBitmap? = null,
        var estimatedBytes: Long = 0L
    )

    private val entries = LinkedHashMap<String, CacheEntry>()
    private var totalEstimatedBytes = 0L

    private fun estimateBitmapBytes(bitmap: ImageBitmap): Long =
        bitmap.width.toLong() * bitmap.height.toLong() * 4L

    private fun touch(id: String): CacheEntry? {
        val entry = entries.remove(id) ?: return null
        entries[id] = entry
        return entry
    }

    private fun evictIfNeeded() {
        while (totalEstimatedBytes > MAX_BYTES_BUDGET && entries.isNotEmpty()) {
            val oldestKey = entries.keys.firstOrNull() ?: break
            val removed = entries.remove(oldestKey) ?: break
            totalEstimatedBytes = (totalEstimatedBytes - removed.estimatedBytes).coerceAtLeast(0L)
        }
    }

    fun getBytes(id: String): ByteArray? = touch(id)?.bytes

    fun putBytes(id: String, bytes: ByteArray) {
        val existing = entries.remove(id)
        if (existing != null) {
            totalEstimatedBytes = (totalEstimatedBytes - existing.estimatedBytes).coerceAtLeast(0L)
        }
        val bitmap = existing?.bitmap
        val newSize = bytes.size.toLong() + (bitmap?.let(::estimateBitmapBytes) ?: 0L)
        if (newSize > MAX_BYTES_BUDGET) return
        entries[id] = CacheEntry(bytes = bytes, bitmap = bitmap, estimatedBytes = newSize)
        totalEstimatedBytes += newSize
        evictIfNeeded()
    }

    fun removeBytes(id: String) {
        val entry = entries[id] ?: return
        val raw = entry.bytes ?: return
        entry.bytes = null
        val rawSize = raw.size.toLong()
        entry.estimatedBytes = (entry.estimatedBytes - rawSize).coerceAtLeast(0L)
        totalEstimatedBytes = (totalEstimatedBytes - rawSize).coerceAtLeast(0L)
        if (entry.bitmap == null) {
            entries.remove(id)
        }
    }

    fun getBitmap(id: String): ImageBitmap? = touch(id)?.bitmap

    fun putBitmap(id: String, bitmap: ImageBitmap) {
        val existing = entries.remove(id)
        if (existing != null) {
            totalEstimatedBytes = (totalEstimatedBytes - existing.estimatedBytes).coerceAtLeast(0L)
        }
        // Scarta i ByteArray grezzi una volta decodificata la bitmap per non duplicare la memoria.
        val newSize = estimateBitmapBytes(bitmap)
        if (newSize > MAX_BYTES_BUDGET) return
        entries[id] = CacheEntry(bytes = null, bitmap = bitmap, estimatedBytes = newSize)
        totalEstimatedBytes += newSize
        evictIfNeeded()
    }
}

private suspend fun fetchAttachmentBytes(item: ContentAttachmentDto): ByteArray {
    val local = AppContainer.localContents.findByRemote(item.id)
    return if (local != null) {
        AppContainer.localContents.read(local).bytes
    } else {
        check(!item.isExpired()) { "Allegato scaduto sul server." }
        AppContainer.acaRepository.downloadFromServer(item.id)
    }
}

private suspend fun loadAttachmentBytes(item: ContentAttachmentDto, cacheBytes: Boolean = true): ByteArray {
    AttachmentMediaCache.getBytes(item.id)?.let { return it }
    val bytes = withContext(Dispatchers.Default) { fetchAttachmentBytes(item) }
    if (cacheBytes) AttachmentMediaCache.putBytes(item.id, bytes)
    return bytes
}

private fun formatDurationMs(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "$min:${sec.toString().padStart(2, '0')}"
}

private fun formatByteSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> "${((bytes * 10L) / (1024L * 1024L)) / 10.0} MB"
}

@Composable
internal fun InlineAttachmentView(
    item: ContentAttachmentDto,
    enabled: Boolean,
    onOpen: () -> Unit
) {
    val isImage = item.mime.startsWith("image/", ignoreCase = true)
    val isAudio = item.mime.startsWith("audio/", ignoreCase = true)
    when {
        isImage -> InlineImageAttachment(item = item, enabled = enabled, onOpenExternal = onOpen)
        isAudio -> InlineAudioAttachment(item = item, enabled = enabled)
        else -> {
            val revision = AppContainer.localContents.revision
            var local by remember(item.id) { mutableStateOf<circolareplus.data.repository.LocalContentEntry?>(null) }
            LaunchedEffect(item.id, revision) {
                try { local = AppContainer.localContents.findByRemote(item.id) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) {}
            }
            val canOpen = enabled && (!item.isExpired() || local != null)
            val sizeLabel = remember(item.bytes) { formatByteSize(item.bytes) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppTheme.BackgroundLight)
                    .border(1.dp, AppTheme.Hairline, RoundedCornerShape(16.dp))
                    .clickable(enabled = canOpen) { onOpen() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AilaIconTile(tint = AppTheme.TintViolet, size = 34.dp) {
                    AppIcons.Document(Modifier.size(18.dp), AppTheme.TintVioletInk)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = local?.fileName ?: item.fileName,
                        style = MaterialTheme.typography.labelLarge,
                        color = AppTheme.TextDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            local != null -> "Sul dispositivo${if (sizeLabel.isNotEmpty()) " · $sizeLabel" else ""}"
                            item.isExpired() -> "Copia sul server scaduta"
                            sizeLabel.isNotEmpty() -> "Allegato · $sizeLabel"
                            else -> "Tocca per aprire"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextMuted
                    )
                }
                if (canOpen) {
                    AppIcons.ChevronRight(Modifier.size(16.dp), AppTheme.TextFaint)
                }
            }
        }
    }
}

@Composable
private fun InlineImageAttachment(
    item: ContentAttachmentDto,
    enabled: Boolean,
    onOpenExternal: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var minimized by rememberSaveable(item.id) { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var bitmap by remember(item.id) { mutableStateOf(AttachmentMediaCache.getBitmap(item.id)) }
    var fullscreenBitmap by remember(item.id) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(item.id) { mutableStateOf(false) }
    var error by remember(item.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(item.id, minimized) {
        if (minimized || bitmap != null || item.isExpired()) return@LaunchedEffect
        loading = true
        error = null
        try {
            val cachedBytes = AttachmentMediaCache.getBytes(item.id)
            val decoded = withContext(Dispatchers.Default) {
                val bytes = cachedBytes ?: fetchAttachmentBytes(item)
                decodeImageBitmap(bytes, 960)
            }
            if (decoded != null) {
                AttachmentMediaCache.putBitmap(item.id, decoded)
                AttachmentMediaCache.removeBytes(item.id)
                bitmap = decoded
            } else {
                AttachmentMediaCache.removeBytes(item.id)
                error = "Anteprima immagine non supportata."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "Impossibile caricare l'immagine."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(fullscreen, item.id) {
        if (!fullscreen) {
            fullscreenBitmap = null
            return@LaunchedEffect
        }
        if (item.isExpired()) return@LaunchedEffect
        try {
            val decoded = withContext(Dispatchers.Default) {
                val bytes = fetchAttachmentBytes(item)
                decodeImageBitmap(bytes)
            }
            if (decoded != null && fullscreen) {
                fullscreenBitmap = decoded
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {}
    }

    val sizeLabel = remember(item.bytes) { formatByteSize(item.bytes) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AppTheme.BackgroundLight.copy(alpha = 0.72f))
            .border(1.dp, AppTheme.Hairline, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AilaIconTile(tint = AppTheme.TintBlue, size = 30.dp) {
                AppIcons.Photo(Modifier.size(16.dp), AppTheme.TintBlueInk)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = AppTheme.TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sizeLabel.isNotEmpty() || minimized) {
                    Text(
                        text = buildString {
                            append(if (minimized) "Immagine nascosta" else "Foto")
                            if (sizeLabel.isNotEmpty()) append(" · $sizeLabel")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AppTheme.TextMuted
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(AppTheme.TintBlue)
                    .clickable(enabled = enabled, role = Role.Button) { minimized = !minimized }
                    .semantics {
                        contentDescription = if (minimized) "Mostra immagine" else "Riduci immagine"
                    },
                contentAlignment = Alignment.Center
            ) {
                AppIcons.ChevronRight(
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = if (minimized) 90f else -90f },
                    color = AppTheme.TintBlueInk
                )
            }
        }

        AnimatedVisibility(visible = !minimized) {
            when {
                item.isExpired() && bitmap == null -> {
                    Text(
                        "Immagine scaduta sul server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.TextMuted
                    )
                }
                loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AilaCircularProgress(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Caricamento immagine…", style = MaterialTheme.typography.bodySmall, color = AppTheme.TextMuted)
                    }
                }
                error != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(error!!, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintRedInk, modifier = Modifier.weight(1f))
                        AilaTextButton(onClick = onOpenExternal, enabled = enabled) { Text("Apri") }
                    }
                }
                bitmap != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 230.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.08f))
                            .clickable(enabled = enabled, role = Role.Image) { fullscreen = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bitmap!!,
                            contentDescription = item.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 230.dp)
                        )
                    }
                }
            }
        }
    }

    val shownFullscreen = fullscreenBitmap ?: bitmap
    if (fullscreen && shownFullscreen != null) {
        Dialog(
            onDismissRequest = { fullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Image(
                    bitmap = shownFullscreen,
                    contentDescription = item.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(16.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        item.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        scope.launch {
                            runCatching {
                                val bytes = loadAttachmentBytes(item, cacheBytes = false)
                                openContentFile(bytes, item.fileName, item.mime)
                            }
                        }
                    }) {
                        Text("Condividi", color = Color.White)
                    }
                    TextButton(onClick = { fullscreen = false }) {
                        Text("Chiudi", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun InlineAudioAttachment(
    item: ContentAttachmentDto,
    enabled: Boolean
) {
    val scope = rememberCoroutineScope()
    var audioBytes by remember(item.id) { mutableStateOf(AttachmentMediaCache.getBytes(item.id)) }
    var loading by remember(item.id) { mutableStateOf(false) }
    var loadError by remember(item.id) { mutableStateOf<String?>(null) }
    var pendingAutoPlay by remember(item.id) { mutableStateOf(false) }
    var showTranscript by remember(item.id) { mutableStateOf(false) }

    val waveform = remember(item.id) {
        val seed = item.id.hashCode()
        List(30) { idx ->
            val mixed = ((seed * 31 + idx * 17) xor (idx * 13 + 7)) and 0x7fffffff
            0.20f + (mixed % 80) / 100f
        }
    }
    val activeColor = AppTheme.PrimaryBlue
    val inactiveColor = AppTheme.TextFaint.copy(alpha = 0.38f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Isola rememberAudioPlayer qui sotto così i tick a 5Hz di positionMs non ricompongono
        // il contenitore esterno, la waveform o la trascrizione.
        InlineAudioPlayerContent(
            item = item,
            audioBytes = audioBytes,
            enabled = enabled,
            loading = loading,
            pendingAutoPlay = pendingAutoPlay,
            onConsumeAutoPlay = { pendingAutoPlay = false },
            onRequestLoad = {
                loading = true
                loadError = null
                scope.launch {
                    try {
                        audioBytes = loadAttachmentBytes(item, cacheBytes = true)
                        pendingAutoPlay = true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        loadError = e.message ?: "Impossibile caricare il vocale."
                    } finally {
                        loading = false
                    }
                }
            },
            waveform = waveform,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            showTranscript = showTranscript,
            onToggleTranscript = { showTranscript = !showTranscript }
        )

        loadError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintRedInk)
        }

        AnimatedVisibility(visible = showTranscript && !item.transcript.isNullOrBlank()) {
            Text(
                text = item.transcript.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = AppTheme.TextMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun InlineAudioPlayerContent(
    item: ContentAttachmentDto,
    audioBytes: ByteArray?,
    enabled: Boolean,
    loading: Boolean,
    pendingAutoPlay: Boolean,
    onConsumeAutoPlay: () -> Unit,
    onRequestLoad: () -> Unit,
    waveform: List<Float>,
    activeColor: Color,
    inactiveColor: Color,
    showTranscript: Boolean,
    onToggleTranscript: () -> Unit
) {
    val player = rememberAudioPlayer(audioBytes, item.mime)

    LaunchedEffect(audioBytes, pendingAutoPlay) {
        if (pendingAutoPlay && audioBytes != null) {
            onConsumeAutoPlay()
            player.togglePlayPause()
        }
    }

    val totalMs = when {
        player.durationMs > 0 -> player.durationMs
        item.durationSeconds != null && item.durationSeconds > 0 -> (item.durationSeconds * 1000.0).toInt()
        else -> 0
    }
    val currentPositionMs by rememberUpdatedState(player.positionMs)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (enabled && (!item.isExpired() || audioBytes != null)) activeColor else AppTheme.Hairline)
                    .clickable(enabled = enabled && !loading && (!item.isExpired() || audioBytes != null), role = Role.Button) {
                        if (audioBytes != null) {
                            player.togglePlayPause()
                        } else {
                            onRequestLoad()
                        }
                    }
                    .semantics {
                        contentDescription = if (player.isPlaying) "Metti in pausa vocale" else "Riproduci vocale"
                    },
                contentAlignment = Alignment.Center
            ) {
                when {
                    loading -> AilaCircularProgress(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    player.isPlaying -> PauseGlyph(Modifier.size(16.dp), Color.White)
                    else -> PlayGlyph(Modifier.size(16.dp), Color.White)
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                ) {
                    val progress = if (totalMs > 0) (currentPositionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
                    val count = waveform.size
                    val step = size.width / count.toFloat()
                    val barWidth = (step * 0.52f).coerceIn(2.dp.toPx(), 3.5.dp.toPx())
                    val centerY = size.height / 2f
                    waveform.forEachIndexed { index, amp ->
                        val barProgress = (index + 0.5f) / count.toFloat()
                        val x = index * step + step / 2f
                        val halfH = (size.height * amp * 0.44f).coerceAtLeast(2.dp.toPx())
                        drawLine(
                            color = if (barProgress <= progress) activeColor else inactiveColor,
                            start = Offset(x, centerY - halfH),
                            end = Offset(x, centerY + halfH),
                            strokeWidth = barWidth,
                            cap = StrokeCap.Round
                        )
                    }
                    val dotX = (size.width * progress).coerceIn(4.dp.toPx(), size.width - 4.dp.toPx())
                    drawCircle(
                        color = activeColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(dotX, centerY)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AudioDurationLabel(
                        expiredWithoutAudio = item.isExpired() && audioBytes == null,
                        isPlaying = player.isPlaying,
                        totalMs = totalMs,
                        positionMsProvider = { currentPositionMs }
                    )
                    if (!item.transcript.isNullOrBlank()) {
                        Text(
                            text = if (showTranscript) "Nascondi testo" else "Trascrizione",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AppTheme.PrimaryBlue,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onToggleTranscript)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        player.error?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = AppTheme.TintRedInk)
        }
    }
}

@Composable
private fun AudioDurationLabel(
    expiredWithoutAudio: Boolean,
    isPlaying: Boolean,
    totalMs: Int,
    positionMsProvider: () -> Int
) {
    val positionMs = positionMsProvider()
    val durationLabel = when {
        expiredWithoutAudio -> "Vocale scaduto"
        isPlaying || positionMs > 0 ->
            if (totalMs > 0) "${formatDurationMs(positionMs)} / ${formatDurationMs(totalMs)}"
            else formatDurationMs(positionMs)
        totalMs > 0 -> formatDurationMs(totalMs)
        else -> "0:00"
    }
    Text(
        text = durationLabel,
        style = MaterialTheme.typography.labelSmall,
        color = AppTheme.TextMuted
    )
}

@Composable
private fun PlayGlyph(modifier: Modifier, color: Color) {
    Spacer(
        modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.28f, h * 0.18f)
                lineTo(w * 0.84f, h * 0.50f)
                lineTo(w * 0.28f, h * 0.82f)
                close()
            }
            onDrawBehind {
                drawPath(path, color = color)
            }
        }
    )
}

@Composable
private fun PauseGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.22f
        drawLine(color, Offset(w * 0.32f, h * 0.22f), Offset(w * 0.32f, h * 0.78f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.22f), Offset(w * 0.68f, h * 0.78f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}
