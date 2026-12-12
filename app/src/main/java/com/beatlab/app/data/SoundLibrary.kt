package com.beatlab.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.beatlab.app.audio.AudioDecoder
import com.beatlab.app.model.UserSound
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Sounds the user imported. Stored decoded as mono float32 (files/sounds/<id>.f32) with a JSON index. */
class SoundLibrary(private val context: Context) {
    private val dir = File(context.filesDir, "sounds").apply { mkdirs() }
    private val indexFile = File(dir, "index.json")
    private val cache = ConcurrentHashMap<String, FloatArray>()
    private val _sounds = MutableStateFlow(
        runCatching { AppJson.decodeFromString(ListSerializer(UserSound.serializer()), indexFile.readText()) }.getOrDefault(emptyList()),
    )
    val sounds: StateFlow<List<UserSound>> = _sounds.asStateFlow()

    class Imported(val sound: UserSound, val truncated: Boolean)

    fun get(id: String): UserSound? = _sounds.value.firstOrNull { it.id == id }

    suspend fun import(uri: Uri): Imported = withContext(Dispatchers.IO) {
        val decoded = AudioDecoder.decode(context, uri)
        val id = UUID.randomUUID().toString()
        val bytes = ByteBuffer.allocate(decoded.mono.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        bytes.asFloatBuffer().put(decoded.mono)
        File(dir, "$id.f32").writeBytes(bytes.array())
        cache[id] = decoded.mono
        val sound = UserSound(id, displayName(uri), decoded.sampleRate, decoded.mono.size)
        persist(_sounds.value + sound)
        Imported(sound, decoded.truncated)
    }

    suspend fun load(id: String): FloatArray? = withContext(Dispatchers.IO) {
        cache[id] ?: runCatching {
            val bytes = File(dir, "$id.f32").readBytes()
            val fb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            FloatArray(fb.remaining()).also { fb.get(it); cache[id] = it }
        }.getOrNull()
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(dir, "$id.f32").delete()
        cache.remove(id)
        persist(_sounds.value.filterNot { it.id == id })
    }

    private fun persist(list: List<UserSound>) {
        _sounds.value = list
        runCatching { indexFile.writeText(AppJson.encodeToString(ListSerializer(UserSound.serializer()), list)) }
    }

    private fun displayName(uri: Uri): String {
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return name ?: uri.lastPathSegment ?: "sound"
    }
}
