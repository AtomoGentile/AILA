package circolareplus.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import circolareplus.data.AppContainer
import circolareplus.data.remote.dto.ContentAttachmentDto
import circolareplus.design.*
import circolareplus.platform.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opening a document previews it in memory; it does not archive or upload it. */
@Composable
fun ContentPreviewScreen(
    content: IncomingContent?, attachment: ContentAttachmentDto?, onBack: () -> Unit,
    onContextChange: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var file by remember(content, attachment?.id) { mutableStateOf(content) }
    var text by remember(content, attachment?.id) { mutableStateOf("") }
    var loading by remember(content, attachment?.id) { mutableStateOf(true) }
    var error by remember(content, attachment?.id) { mutableStateOf<String?>(null) }
    val name = content?.fileName ?: attachment?.fileName.orEmpty()
    val currentContext by rememberUpdatedState(onContextChange)
    LaunchedEffect(content, attachment?.id) {
        currentContext("")
        try {
            val loadedFile = withContext(Dispatchers.Default) {
                val archive = AppContainer.localContents
                val saved = content?.localId?.let { archive.entry(it) } ?: attachment?.let { archive.findByRemote(it.id) }
                file ?: saved?.let { archive.read(it) } ?: attachment?.let {
                    check(!it.isExpired()) { "Il documento non è più disponibile sul server." }
                    IncomingContent(it.fileName, it.mime, AppContainer.acaRepository.downloadFromServer(it.id))
                }
            }
            file = loadedFile
            val original = loadedFile ?: error("Documento non disponibile.")
            val extracted = original.extractedText ?: attachment?.transcript ?: withContext(Dispatchers.Default) {
                when (original.mime) {
                    "text/plain" -> original.bytes.decodeToString()
                    "application/pdf" -> AppContainer.pdfTextExtractor.extractText(original.bytes)
                    else -> ""
                }
            }
            text = extracted
            currentContext("Documento: $name\n${extracted.take(100_000)}")
        } catch(e: CancellationException) { throw e }
        catch(e: Exception) { error = e.message ?: "Documento non disponibile." }
        finally { loading = false }
    }
    DisposableEffect(Unit) { onDispose { currentContext("") } }
    val useLazyText = text.length > 4_000
    val paragraphs = remember(text, useLazyText) {
        if (!useLazyText) emptyList()
        else text.split("\n\n").ifEmpty { listOf(text) }
    }
    Column(Modifier.fillMaxSize()) {
        AilaBackBar("Documento", onBackClick=onBack)
        if (useLazyText) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "header") {
                    Text(name, style=MaterialTheme.typography.titleLarge, color=AppTheme.TextDark)
                }
                if (loading) item(key = "loading") { circolareplus.design.AilaCircularProgress() }
                error?.let { err -> item(key = "error") { Text(err, color=AppTheme.TintRedInk) } }
                file?.let { original ->
                    item(key = "media") {
                        ContentPreviewMedia(original, scope) { error = it }
                    }
                }
                itemsIndexed(paragraphs, key = { i, _ -> "p-$i" }, contentType = { _, _ -> "paragraph" }) { _, para ->
                    SelectionContainer {
                        Text(para, style = MaterialTheme.typography.bodyLarge, color = AppTheme.TextDark)
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text(name, style=MaterialTheme.typography.titleLarge, color=AppTheme.TextDark)
                if(loading) circolareplus.design.AilaCircularProgress()
                error?.let { Text(it,color=AppTheme.TintRedInk) }
                file?.let { original ->
                    ContentPreviewMedia(original, scope) { error = it }
                }
                if(text.isNotBlank()) SelectionContainer {
                    Text(text,style=MaterialTheme.typography.bodyLarge,color=AppTheme.TextDark)
                }
            }
        }
    }
}

@Composable
private fun ContentPreviewMedia(
    original: IncomingContent,
    scope: kotlinx.coroutines.CoroutineScope,
    onError: (String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (original.mime.startsWith("image/", ignoreCase = true)) {
            val imageBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, original.bytes) {
                value = withContext(Dispatchers.Default) {
                    decodeImageBitmap(original.bytes)
                }
            }
            val loaded = imageBitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded,
                    contentDescription = original.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 460.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppTheme.CardSurface)
                )
            }
        } else if (original.mime.startsWith("audio/", ignoreCase = true)) {
            ContentPreviewAudioCard(original.bytes, original.mime)
        }
        circolareplus.design.AilaOutlinedButton(onClick={scope.launch {
            try { openContentFile(original.bytes,original.fileName,original.mime) }
            catch(e: CancellationException) { throw e }
            catch(e: Exception) { onError(e.message) }
        }}) { Text("Apri l’originale") }
    }
}

@Composable
private fun ContentPreviewAudioCard(bytes: ByteArray, mime: String) {
    val player = rememberAudioPlayer(bytes, mime)
    AilaCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AilaPrimaryButton(
                text = if (player.isPlaying) "Pausa" else "Riproduci",
                onClick = player.togglePlayPause
            )
            Text(
                text = if (player.durationMs > 0) "${player.positionMs / 1000}s / ${player.durationMs / 1000}s" else "Audio pronto",
                style = MaterialTheme.typography.bodyMedium,
                color = AppTheme.TextMuted
            )
        }
    }
}
