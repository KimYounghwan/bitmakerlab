package com.beatlab.app.audio

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.beatlab.app.model.Project
import com.beatlab.app.model.STEP_COUNT
import com.beatlab.app.model.TRACK_COUNT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportFormat { WAV, MIDI }

/** Writes WAV / MIDI / stem files from the offline renderer. Runs on Dispatchers.Default/IO. */
class Exporter(private val context: Context, private val engine: EngineController) {

    data class Result(val file: File, val mime: String, val savedTo: String?)

    suspend fun export(project: Project, format: ExportFormat, stems: Boolean, trackNames: List<String>): Result =
        withContext(Dispatchers.Default) {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val base = safeName(project.name)
            val song = project.songLength > 0
            val bars = project.exportBars
            val result = when {
                format == ExportFormat.MIDI -> {
                    val f = File(dir, "$base.mid")
                    f.writeBytes(midi(project))
                    Result(f, "audio/midi", null)
                }
                stems -> {
                    val f = File(dir, "${base}_stems.zip")
                    ZipOutputStream(FileOutputStream(f)).use { zip ->
                        zip.putNextEntry(ZipEntry("$base.wav"))
                        zip.write(wav(engine.renderOffline(bars, song, -1), engine.sampleRate()))
                        zip.closeEntry()
                        for (t in 0 until TRACK_COUNT) {
                            val hasNotes = project.patterns.any { p -> p.steps[t].any { it > 0 } }
                            if (!hasNotes) continue
                            zip.putNextEntry(ZipEntry("${base}_${t + 1}_${safeName(trackNames[t])}.wav"))
                            zip.write(wav(engine.renderOffline(bars, song, t), engine.sampleRate()))
                            zip.closeEntry()
                        }
                    }
                    Result(f, "application/zip", null)
                }
                else -> {
                    val f = File(dir, "$base.wav")
                    f.writeBytes(wav(engine.renderOffline(bars, song, -1), engine.sampleRate()))
                    Result(f, "audio/wav", null)
                }
            }
            result.copy(savedTo = withContext(Dispatchers.IO) { saveToMusic(result.file, result.mime) })
        }

    fun shareIntent(result: Result): Intent {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", result.file)
        return Intent(Intent.ACTION_SEND).apply {
            type = result.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Copies the file into Music/BEATLAB. Returns a human-readable location, or null on failure. */
    private fun saveToMusic(file: File, mime: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/BEATLAB")
            }
            val collection = if (mime.startsWith("audio/wav")) {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Downloads.EXTERNAL_CONTENT_URI
            }
            val uri = context.contentResolver.insert(collection, values) ?: return null
            context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (collection == MediaStore.Audio.Media.EXTERNAL_CONTENT_URI) "Music/BEATLAB/${file.name}" else "Download/${file.name}"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "BEATLAB").apply { mkdirs() }
            val dest = File(dir, file.name)
            file.copyTo(dest, overwrite = true)
            dest.absolutePath
        }
    }.getOrNull()

    companion object {
        fun safeName(name: String): String =
            name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().replace(' ', '_').ifEmpty { "beatlab" }

        /** 16-bit PCM stereo WAV. */
        fun wav(pcm: FloatArray, sampleRate: Int): ByteArray {
            val dataBytes = pcm.size * 2
            val bos = ByteArrayOutputStream(44 + dataBytes)
            fun i32(v: Int) { bos.write(v and 0xff); bos.write(v shr 8 and 0xff); bos.write(v shr 16 and 0xff); bos.write(v shr 24 and 0xff) }
            fun i16(v: Int) { bos.write(v and 0xff); bos.write(v shr 8 and 0xff) }
            bos.write("RIFF".toByteArray()); i32(36 + dataBytes); bos.write("WAVE".toByteArray())
            bos.write("fmt ".toByteArray()); i32(16); i16(1); i16(2); i32(sampleRate); i32(sampleRate * 4); i16(4); i16(16)
            bos.write("data".toByteArray()); i32(dataBytes)
            val buf = ByteArray(dataBytes)
            for (i in pcm.indices) {
                val s = (pcm[i].coerceIn(-1f, 1f) * 32767f).toInt()
                buf[2 * i] = (s and 0xff).toByte()
                buf[2 * i + 1] = (s shr 8 and 0xff).toByte()
            }
            bos.write(buf)
            return bos.toByteArray()
        }

        /** General MIDI drum note per sound id. */
        private val GM_NOTE = intArrayOf(36, 38, 42, 46, 39, 37, 35, 35, 45, 50, 70, 49, 60, 62, 55, 56)

        /** Standard MIDI file, type 0, one channel-10 drum track, 96 ticks per quarter. */
        fun midi(project: Project): ByteArray {
            val ppq = 96
            val tick16 = ppq / 4
            val bars = if (project.songLength > 0) (0 until project.songLength).map { project.song[it] } else List(4) { 0 }
            data class Ev(val tick: Int, val on: Boolean, val note: Int, val vel: Int)
            val events = mutableListOf<Ev>()
            bars.forEachIndexed { bar, p ->
                if (p < 0) return@forEachIndexed
                val pat = project.patterns[p]
                for (t in 0 until TRACK_COUNT) for (s in 0 until STEP_COUNT) {
                    val v = pat.velocity(t, s)
                    if (v == 0 || project.tracks[t].mute) continue
                    val note = GM_NOTE[project.tracks[t].sound]
                    val tick = (bar * STEP_COUNT + s) * tick16
                    events += Ev(tick, true, note, v)
                    events += Ev(tick + tick16 / 2, false, note, 0)
                }
            }
            events.sortWith(compareBy({ it.tick }, { if (it.on) 1 else 0 }))
            val track = ByteArrayOutputStream()
            fun vlq(value: Int) {
                var v = value
                val bytes = ArrayList<Int>()
                bytes.add(v and 0x7f)
                v = v shr 7
                while (v > 0) { bytes.add((v and 0x7f) or 0x80); v = v shr 7 }
                bytes.reversed().forEach { track.write(it) }
            }
            val usPerQuarter = (60_000_000 / project.bpm).toInt()
            vlq(0); track.write(byteArrayOf(0xFF.toByte(), 0x51, 0x03, (usPerQuarter shr 16).toByte(), (usPerQuarter shr 8).toByte(), usPerQuarter.toByte()))
            var last = 0
            for (e in events) {
                vlq(e.tick - last); last = e.tick
                track.write(if (e.on) 0x99 else 0x89); track.write(e.note); track.write(e.vel)
            }
            vlq(0); track.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
            val body = track.toByteArray()
            val out = ByteArrayOutputStream()
            DataOutputStream(out).use { d ->
                d.writeBytes("MThd"); d.writeInt(6); d.writeShort(0); d.writeShort(1); d.writeShort(ppq)
                d.writeBytes("MTrk"); d.writeInt(body.size); d.write(body)
            }
            return out.toByteArray()
        }
    }
}
