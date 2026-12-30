package circolareplus.platform

import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlin.wasm.unsafe.UnsafeWasmMemoryApi
import kotlin.wasm.unsafe.wasmMemory
import kotlin.wasm.unsafe.withScopedMemoryAllocator

@Composable
actual fun rememberAudioPlayer(bytes: ByteArray?, mime: String): AudioPlayerState {
    var isPlaying by remember(bytes) { mutableStateOf(false) }
    var positionMs by remember(bytes) { mutableStateOf(0) }
    var durationMs by remember(bytes) { mutableStateOf(0) }
    var error by remember(bytes) { mutableStateOf<String?>(null) }
    var handle by remember(bytes) { mutableStateOf<JsAny?>(null) }

    DisposableEffect(bytes) {
        onDispose {
            handle?.let { webAudioDispose(it) }
            handle = null
        }
    }

    LaunchedEffect(isPlaying, handle) {
        while (isPlaying) {
            val h = handle ?: break
            val playingNow = webAudioIsPlaying(h)
            positionMs = webAudioPositionMs(h)
            durationMs = webAudioDurationMs(h)
            if (!playingNow) {
                isPlaying = false
                break
            }
            delay(200)
        }
    }

    fun ensureHandle(): JsAny? {
        handle?.let { return it }
        val data = bytes ?: return null
        return runCatching {
            val arr = data.toAudioUint8Array()
            webAudioCreateFromBytes(arr, mime.ifBlank { "audio/mp4" }).also { handle = it }
        }.getOrElse {
            error = "Audio non riproducibile."
            null
        }
    }

    return AudioPlayerState(
        isPlaying = isPlaying,
        positionMs = positionMs,
        durationMs = durationMs,
        error = error,
        togglePlayPause = {
            error = null
            val h = ensureHandle()
            if (h != null) {
                if (isPlaying) {
                    webAudioPause(h)
                    isPlaying = false
                } else {
                    webAudioPlay(h)
                    isPlaying = true
                }
            }
        },
        stop = {
            handle?.let { webAudioStop(it) }
            isPlaying = false
            positionMs = 0
        }
    )
}

private const val AUDIO_COPY_CHUNK = 64 * 1024

@OptIn(UnsafeWasmMemoryApi::class)
private fun ByteArray.toAudioUint8Array(): JsAny {
    val source = this
    val target = newAudioUint8Array(source.size)
    var offset = 0
    while (offset < source.size) {
        val length = minOf(AUDIO_COPY_CHUNK, source.size - offset)
        val start = offset
        withScopedMemoryAllocator { allocator ->
            val pointer = allocator.allocate(length)
            for (i in 0 until length) (pointer + i).storeByte(source[start + i])
            copyAudioFromWasm(wasmMemory, target, start, pointer.address.toInt(), length)
        }
        offset += length
    }
    return target
}

private fun copyAudioFromWasm(memory: JsAny, target: JsAny, targetOffset: Int, address: Int, length: Int) {
    js("target.set(new Uint8Array(memory.buffer, address, length), targetOffset)")
}

private fun newAudioUint8Array(size: Int): JsAny = js("new Uint8Array(size)")

private fun webAudioCreateFromBytes(bytes: JsAny, mime: String): JsAny = js(
    "(function(){ var url = URL.createObjectURL(new Blob([bytes], { type: mime })); " +
        "var audio = new Audio(url); return { audio: audio, url: url }; })()"
)

private fun webAudioPlay(h: JsAny): Unit = js("h.audio.play().catch(function(){})")
private fun webAudioPause(h: JsAny): Unit = js("h.audio.pause()")
private fun webAudioStop(h: JsAny): Unit = js("(function(){ h.audio.pause(); h.audio.currentTime = 0; })()")
private fun webAudioIsPlaying(h: JsAny): Boolean = js("(!h.audio.paused && !h.audio.ended)")
private fun webAudioPositionMs(h: JsAny): Int = js("Math.floor((h.audio.currentTime || 0) * 1000)")
private fun webAudioDurationMs(h: JsAny): Int = js("isFinite(h.audio.duration) ? Math.floor(h.audio.duration * 1000) : 0")
private fun webAudioDispose(h: JsAny): Unit = js("(function(){ h.audio.pause(); URL.revokeObjectURL(h.url); })()")
