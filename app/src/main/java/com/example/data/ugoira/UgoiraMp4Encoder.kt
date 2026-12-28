package com.example.data.ugoira

import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Native Android H.264 MP4 encoder using MediaCodec + MediaMuxer with exact variable
 * presentation timestamps matching Pixiv ugoira frame delays.
 * Zero external dependencies.
 */
object UgoiraMp4Encoder {

    private const val MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
    private const val TIMEOUT_US = 10_000L

    fun encode(
        frames: List<Pair<Bitmap, Int>>,
        outputFile: File,
        loopCount: Int = 1,
        bitrateBps: Int = 3_500_000,
        maxDimension: Int = 960,
        onProgress: (Float) -> Unit = {}
    ) {
        require(frames.isNotEmpty()) { "No frames to encode" }

        val first = frames.first().first
        val scale = if (max(first.width, first.height) > maxDimension) {
            maxDimension.toFloat() / max(first.width, first.height).toFloat()
        } else {
            1f
        }
        // H.264 requires even dimensions
        val width = max(16, ((first.width * scale).roundToInt() / 2) * 2)
        val height = max(16, ((first.height * scale).roundToInt() / 2) * 2)

        val avgDelayMs = frames.map { it.second.coerceAtLeast(16) }.average()
        val approxFps = (1000.0 / avgDelayMs).roundToInt().coerceIn(5, 60)

        val format = MediaFormat.createVideoFormat(MIME_TYPE, width, height).apply {
            setInteger(
                MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
            )
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateBps)
            setInteger(MediaFormat.KEY_FRAME_RATE, approxFps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val codec = MediaCodec.createEncoderByType(MIME_TYPE)
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var trackIndex = -1
        val argbBuffer = IntArray(width * height)
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val totalLoops = loopCount.coerceIn(1, 5)
            val totalSteps = frames.size * totalLoops
            var currentStep = 0
            var ptsUs = 0L

            for (loop in 0 until totalLoops) {
                for ((srcBitmap, delayMs) in frames) {
                    val bitmap = if (srcBitmap.width == width && srcBitmap.height == height) {
                        srcBitmap
                    } else {
                        Bitmap.createScaledBitmap(srcBitmap, width, height, true)
                    }
                    val shouldRecycle = bitmap !== srcBitmap
                    try {
                        bitmap.getPixels(argbBuffer, 0, width, 0, 0, width, height)
                    } finally {
                        if (shouldRecycle) bitmap.recycle()
                    }

                    val inputIndex = dequeueInputBufferWithDrain(
                        codec = codec,
                        bufferInfo = bufferInfo,
                        muxer = muxer,
                        onFormatChanged = { newFormat ->
                            trackIndex = muxer.addTrack(newFormat)
                            muxer.start()
                            muxerStarted = true
                        },
                        isMuxerStarted = { muxerStarted },
                        getTrackIndex = { trackIndex }
                    )

                    val inputImage = codec.getInputImage(inputIndex)
                    if (inputImage != null) {
                        fillYuv420Image(inputImage, argbBuffer, width, height)
                    } else {
                        val inputBuf = codec.getInputBuffer(inputIndex)
                        if (inputBuf != null) {
                            fillNv12Buffer(inputBuf, argbBuffer, width, height)
                        }
                    }

                    val frameDurationUs = delayMs.coerceAtLeast(16) * 1000L
                    codec.queueInputBuffer(
                        inputIndex,
                        0,
                        width * height * 3 / 2,
                        ptsUs,
                        0
                    )
                    ptsUs += frameDurationUs

                    drainOutput(
                        codec = codec,
                        bufferInfo = bufferInfo,
                        muxer = muxer,
                        endOfStream = false,
                        onFormatChanged = { newFormat ->
                            trackIndex = muxer.addTrack(newFormat)
                            muxer.start()
                            muxerStarted = true
                        },
                        isMuxerStarted = { muxerStarted },
                        getTrackIndex = { trackIndex }
                    )

                    currentStep++
                    onProgress(currentStep.toFloat() / totalSteps.toFloat())
                }
            }

            // Signal EOS
            val eosIndex = dequeueInputBufferWithDrain(
                codec = codec,
                bufferInfo = bufferInfo,
                muxer = muxer,
                onFormatChanged = { newFormat ->
                    trackIndex = muxer.addTrack(newFormat)
                    muxer.start()
                    muxerStarted = true
                },
                isMuxerStarted = { muxerStarted },
                getTrackIndex = { trackIndex }
            )
            codec.queueInputBuffer(eosIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)

            drainOutput(
                codec = codec,
                bufferInfo = bufferInfo,
                muxer = muxer,
                endOfStream = true,
                onFormatChanged = { newFormat ->
                    trackIndex = muxer.addTrack(newFormat)
                    muxer.start()
                    muxerStarted = true
                },
                isMuxerStarted = { muxerStarted },
                getTrackIndex = { trackIndex }
            )
        } finally {
            try {
                codec.stop()
            } catch (_: Throwable) {
            }
            try {
                codec.release()
            } catch (_: Throwable) {
            }
            if (muxer != null) {
                try {
                    if (muxerStarted) muxer.stop()
                } catch (_: Throwable) {
                }
                try {
                    muxer.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun dequeueInputBufferWithDrain(
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        onFormatChanged: (MediaFormat) -> Unit,
        isMuxerStarted: () -> Boolean,
        getTrackIndex: () -> Int
    ): Int {
        while (true) {
            val idx = codec.dequeueInputBuffer(TIMEOUT_US)
            if (idx >= 0) return idx
            drainOutput(
                codec = codec,
                bufferInfo = bufferInfo,
                muxer = muxer,
                endOfStream = false,
                onFormatChanged = onFormatChanged,
                isMuxerStarted = isMuxerStarted,
                getTrackIndex = getTrackIndex
            )
        }
    }

    private fun drainOutput(
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        endOfStream: Boolean,
        onFormatChanged: (MediaFormat) -> Unit,
        isMuxerStarted: () -> Boolean,
        getTrackIndex: () -> Int
    ) {
        var idleAttempts = 0
        while (true) {
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) TIMEOUT_US else 0L)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream || ++idleAttempts > 200) return
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!isMuxerStarted()) {
                        onFormatChanged(codec.outputFormat)
                    }
                }
                outIndex >= 0 -> {
                    val encoded = codec.getOutputBuffer(outIndex)
                    if (encoded != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        if (!isMuxerStarted()) {
                            onFormatChanged(codec.outputFormat)
                        }
                        encoded.position(bufferInfo.offset)
                        encoded.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(getTrackIndex(), encoded, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        return
                    }
                }
                else -> return
            }
        }
    }

    /**
     * Writes ARGB pixels directly into a MediaCodec input Image honoring arbitrary row/pixel strides
     * (handles planar I420 and semi-planar NV12/NV21 codecs uniformly).
     */
    private fun fillYuv420Image(image: Image, argb: IntArray, width: Int, height: Int) {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer

        val yRowStride = planes[0].rowStride
        val yPixStride = planes[0].pixelStride
        val uRowStride = planes[1].rowStride
        val uPixStride = planes[1].pixelStride
        val vRowStride = planes[2].rowStride
        val vPixStride = planes[2].pixelStride

        for (y in 0 until height) {
            val yBase = y * yRowStride
            val rowIdx = y * width
            val isEvenRow = (y and 1) == 0
            val uvBase = (y shr 1) * uRowStride
            val vvBase = (y shr 1) * vRowStride

            for (x in 0 until width) {
                val c = argb[rowIdx + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val yVal = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(yBase + x * yPixStride, yVal.toByte())

                if (isEvenRow && (x and 1) == 0) {
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val cx = x shr 1
                    uBuf.put(uvBase + cx * uPixStride, uVal.toByte())
                    vBuf.put(vvBase + cx * vPixStride, vVal.toByte())
                }
            }
        }
    }

    private fun fillNv12Buffer(buffer: ByteBuffer, argb: IntArray, width: Int, height: Int) {
        buffer.clear()
        val frameSize = width * height
        val uvBytes = ByteArray(frameSize / 2)
        var uvIndex = 0

        for (y in 0 until height) {
            val rowIdx = y * width
            val isEvenRow = (y and 1) == 0
            for (x in 0 until width) {
                val c = argb[rowIdx + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val yVal = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                buffer.put(yVal.toByte())

                if (isEvenRow && (x and 1) == 0 && uvIndex + 1 < uvBytes.size) {
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    uvBytes[uvIndex++] = uVal.toByte()
                    uvBytes[uvIndex++] = vVal.toByte()
                }
            }
        }
        buffer.put(uvBytes, 0, uvIndex)
        buffer.flip()
    }
}
