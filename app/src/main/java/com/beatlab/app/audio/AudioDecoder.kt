package com.beatlab.app.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.io.IOException
import java.nio.ByteOrder
import kotlin.math.abs

/** Decodes an audio file (WAV, MP3, M4A/AAC, OGG, FLAC…) to mono float PCM with the platform codecs. */
object AudioDecoder {
    const val MAX_SECONDS = 10

    class Result(val mono: FloatArray, val sampleRate: Int, val truncated: Boolean)

    fun decode(context: Context, uri: Uri): Result {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: throw IOException("no audio track")
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: throw IOException("no mime")
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            var floatPcm = false

            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            var out = FloatArray(sampleRate * 2)
            var count = 0
            var truncated = false
            try {
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                while (!outputDone) {
                    if (!inputDone) {
                        val i = codec.dequeueInputBuffer(10_000)
                        if (i >= 0) {
                            val buf = codec.getInputBuffer(i) ?: throw IOException("no input buffer")
                            val n = extractor.readSampleData(buf, 0)
                            if (n < 0) {
                                codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(i, 0, n, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val o = codec.dequeueOutputBuffer(info, 10_000)
                    if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = codec.outputFormat
                        sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        floatPcm = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                    } else if (o >= 0) {
                        val buf = codec.getOutputBuffer(o)
                        if (buf != null && info.size > 0) {
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            buf.order(ByteOrder.LITTLE_ENDIAN)
                            val maxFrames = sampleRate * MAX_SECONDS
                            if (floatPcm) {
                                val fb = buf.asFloatBuffer()
                                val frames = fb.remaining() / channels
                                for (f in 0 until frames) {
                                    if (count >= maxFrames) { truncated = true; break }
                                    var sum = 0f
                                    for (c in 0 until channels) sum += fb.get()
                                    if (count == out.size) out = out.copyOf(out.size * 2)
                                    out[count++] = sum / channels
                                }
                            } else {
                                val sb = buf.asShortBuffer()
                                val frames = sb.remaining() / channels
                                for (f in 0 until frames) {
                                    if (count >= maxFrames) { truncated = true; break }
                                    var sum = 0f
                                    for (c in 0 until channels) sum += sb.get() / 32768f
                                    if (count == out.size) out = out.copyOf(out.size * 2)
                                    out[count++] = sum / channels
                                }
                            }
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (truncated || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            } finally {
                runCatching { codec.stop() }
                codec.release()
            }
            if (count == 0) throw IOException("no samples")
            return Result(trimLeadingSilence(out.copyOf(count), sampleRate), sampleRate, truncated)
        } finally {
            extractor.release()
        }
    }

    /** Drops silence before the first hit so the pad sounds the moment it is touched. Keeps 1 ms before it. */
    fun trimLeadingSilence(data: FloatArray, sampleRate: Int, threshold: Float = 0.003f): FloatArray {
        val first = data.indexOfFirst { abs(it) > threshold }
        if (first <= 0) return data
        val start = (first - sampleRate / 1000).coerceAtLeast(0)
        return data.copyOfRange(start, data.size)
    }
}
