package com.example.data.ugoira

import android.graphics.Bitmap
import java.io.BufferedOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin GIF89a encoder with per-frame median-cut 256-color quantization,
 * Netscape 2.0 loop extension, exact centisecond frame delays, and variable-bit LZW.
 * Zero external dependencies.
 */
object UgoiraGifEncoder {

    private const val LZW_EOF = -1
    private const val MAX_BITS = 12
    private const val HSIZE = 5003

    fun encode(
        frames: List<Pair<Bitmap, Int>>,
        outputStream: OutputStream,
        loopCount: Int = 0, // 0 = infinite loop
        onProgress: (Float) -> Unit = {}
    ) {
        require(frames.isNotEmpty()) { "No frames to encode" }

        val firstBitmap = frames.first().first
        val width = firstBitmap.width
        val height = firstBitmap.height
        val out = BufferedOutputStream(outputStream, 64 * 1024)

        // Build a lightweight shared palette hint fallback; each frame uses its own median-cut
        // palette so anime color shifts across scenes look crisp.
        val pixelsBuffer = IntArray(width * height)
        val indexedBuffer = ByteArray(width * height)

        // GIF89a Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor (no global color table; each frame carries a local table)
        writeShort(out, width)
        writeShort(out, height)
        out.write(0x70) // GCT flag = 0, color resolution = 7 (8-bit), sort = 0, size = 0
        out.write(0x00) // Background color index
        out.write(0x00) // Pixel aspect ratio

        // Netscape 2.0 Looping Extension
        writeNetscapeLoopExtension(out, loopCount.coerceAtLeast(0))

        val total = frames.size.toFloat()
        frames.forEachIndexed { index, (srcBitmap, delayMs) ->
            val bitmap = if (srcBitmap.width == width && srcBitmap.height == height) {
                srcBitmap
            } else {
                Bitmap.createScaledBitmap(srcBitmap, width, height, true)
            }
            val shouldRecycle = bitmap !== srcBitmap
            try {
                bitmap.getPixels(pixelsBuffer, 0, width, 0, 0, width, height)
                val palette = buildMedianCutPalette(pixelsBuffer, maxColors = 256)
                mapPixelsToPalette(pixelsBuffer, palette, indexedBuffer)

                val delayCentiseconds = max(2, (delayMs + 5) / 10)
                writeGraphicControlExtension(out, delayCentiseconds)
                writeImageDescriptor(out, width, height, paletteSize = 256)
                writeColorTable(out, palette, 256)
                LzwEncoder(width, height, indexedBuffer, colorDepth = 8).encode(out)
            } finally {
                if (shouldRecycle) bitmap.recycle()
            }
            onProgress((index + 1) / total)
        }

        // GIF Trailer
        out.write(0x3B)
        out.flush()
    }

    private fun writeNetscapeLoopExtension(out: OutputStream, loopCount: Int) {
        out.write(0x21) // Extension introducer
        out.write(0xFF) // Application extension label
        out.write(0x0B) // Block size
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(0x03) // Sub-block size
        out.write(0x01) // Sub-block ID
        writeShort(out, loopCount)
        out.write(0x00) // Block terminator
    }

    private fun writeGraphicControlExtension(out: OutputStream, delayCs: Int) {
        out.write(0x21) // Extension introducer
        out.write(0xF9) // Graphic Control Label
        out.write(0x04) // Block size
        out.write(0x04) // Disposal = do not dispose (overwrite full frame), no transparency
        writeShort(out, delayCs.coerceIn(2, 65535))
        out.write(0x00) // Transparent color index
        out.write(0x00) // Block terminator
    }

    private fun writeImageDescriptor(out: OutputStream, width: Int, height: Int, paletteSize: Int) {
        out.write(0x2C) // Image separator
        writeShort(out, 0) // Left
        writeShort(out, 0) // Top
        writeShort(out, width)
        writeShort(out, height)
        // Local color table flag = 1, interlace = 0, sort = 0, size = 7 (2^(7+1)=256)
        val tableBits = when {
            paletteSize <= 2 -> 0
            paletteSize <= 4 -> 1
            paletteSize <= 8 -> 2
            paletteSize <= 16 -> 3
            paletteSize <= 32 -> 4
            paletteSize <= 64 -> 5
            paletteSize <= 128 -> 6
            else -> 7
        }
        out.write(0x80 or tableBits)
    }

    private fun writeColorTable(out: OutputStream, palette: IntArray, targetSize: Int) {
        val bytes = ByteArray(targetSize * 3)
        for (i in 0 until targetSize) {
            val color = if (i < palette.size) palette[i] else 0
            bytes[i * 3] = ((color shr 16) and 0xFF).toByte()
            bytes[i * 3 + 1] = ((color shr 8) and 0xFF).toByte()
            bytes[i * 3 + 2] = (color and 0xFF).toByte()
        }
        out.write(bytes)
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    /**
     * Builds up to 256 RGB colors via fast bucketed median-cut over a 5-bit-per-channel
     * sampled histogram (32,768 bins), balancing anime color fidelity and encoding speed.
     */
    private fun buildMedianCutPalette(pixels: IntArray, maxColors: Int): IntArray {
        val step = max(1, pixels.size / 24_000)
        val histogram = IntArray(32 * 32 * 32)
        var i = 0
        while (i < pixels.size) {
            val p = pixels[i]
            val r5 = (p shr 19) and 0x1F
            val g5 = (p shr 11) and 0x1F
            val b5 = (p shr 3) and 0x1F
            histogram[(r5 shl 10) or (g5 shl 5) or b5]++
            i += step
        }

        val initial = ArrayList<Int>(4096)
        for (key in histogram.indices) {
            if (histogram[key] > 0) initial.add(key)
        }
        if (initial.isEmpty()) return IntArray(1) { 0x000000 }
        if (initial.size <= maxColors) {
            return IntArray(initial.size) { idx -> keyToRgb(initial[idx]) }
        }

        class Box(val keys: IntArray, val totalWeight: Long) {
            var rMin = 31; var rMax = 0
            var gMin = 31; var gMax = 0
            var bMin = 31; var bMax = 0
            val range: Int
            val splitChannel: Int

            init {
                for (k in keys) {
                    val r = (k shr 10) and 0x1F
                    val g = (k shr 5) and 0x1F
                    val b = k and 0x1F
                    if (r < rMin) rMin = r; if (r > rMax) rMax = r
                    if (g < gMin) gMin = g; if (g > gMax) gMax = g
                    if (b < bMin) bMin = b; if (b > bMax) bMax = b
                }
                val dr = rMax - rMin
                val dg = gMax - gMin
                val db = bMax - bMin
                if (dr >= dg && dr >= db) {
                    range = dr; splitChannel = 0
                } else if (dg >= db) {
                    range = dg; splitChannel = 1
                } else {
                    range = db; splitChannel = 2
                }
            }

            fun averageColor(): Int {
                var rSum = 0L; var gSum = 0L; var bSum = 0L; var wSum = 0L
                for (k in keys) {
                    val w = histogram[k].toLong()
                    rSum += (((k shr 10) and 0x1F) shl 3 or 4) * w
                    gSum += (((k shr 5) and 0x1F) shl 3 or 4) * w
                    bSum += ((k and 0x1F) shl 3 or 4) * w
                    wSum += w
                }
                if (wSum == 0L) return 0
                val r = (rSum / wSum).toInt().coerceIn(0, 255)
                val g = (gSum / wSum).toInt().coerceIn(0, 255)
                val b = (bSum / wSum).toInt().coerceIn(0, 255)
                return (r shl 16) or (g shl 8) or b
            }
        }

        val initialArr = initial.toIntArray()
        var totalW = 0L
        for (k in initialArr) totalW += histogram[k]
        val boxes = ArrayList<Box>(maxColors)
        boxes.add(Box(initialArr, totalW))

        while (boxes.size < maxColors) {
            var bestIdx = -1
            var bestScore = -1.0
            for (bi in boxes.indices) {
                val b = boxes[bi]
                if (b.keys.size > 1 && b.range > 0) {
                    val score = b.range * kotlin.math.sqrt(b.totalWeight.toDouble())
                    if (score > bestScore) {
                        bestScore = score
                        bestIdx = bi
                    }
                }
            }
            if (bestIdx == -1) break

            val box = boxes.removeAt(bestIdx)
            val channel = box.splitChannel
            val sorted = box.keys.sortedBy { k ->
                when (channel) {
                    0 -> (k shr 10) and 0x1F
                    1 -> (k shr 5) and 0x1F
                    else -> k and 0x1F
                }
            }.toIntArray()
            val half = box.totalWeight / 2
            var acc = 0L
            var splitAt = 1
            for (si in 0 until sorted.size - 1) {
                acc += histogram[sorted[si]]
                if (acc >= half) {
                    splitAt = si + 1
                    break
                }
            }
            val leftKeys = sorted.copyOfRange(0, splitAt)
            val rightKeys = sorted.copyOfRange(splitAt, sorted.size)
            boxes.add(Box(leftKeys, acc))
            boxes.add(Box(rightKeys, (box.totalWeight - acc).coerceAtLeast(1L)))
        }

        return IntArray(boxes.size) { idx -> boxes[idx].averageColor() }
    }

    private fun keyToRgb(key: Int): Int {
        val r = (((key shr 10) and 0x1F) shl 3) or 4
        val g = (((key shr 5) and 0x1F) shl 3) or 4
        val b = ((key and 0x1F) shl 3) or 4
        return (r shl 16) or (g shl 8) or b
    }

    private fun mapPixelsToPalette(pixels: IntArray, palette: IntArray, outIndices: ByteArray) {
        val pLen = palette.size
        val pr = IntArray(pLen)
        val pg = IntArray(pLen)
        val pb = IntArray(pLen)
        for (i in 0 until pLen) {
            pr[i] = (palette[i] shr 16) and 0xFF
            pg[i] = (palette[i] shr 8) and 0xFF
            pb[i] = palette[i] and 0xFF
        }

        // 15-bit RGB memo table for fast O(1) lookup across repeated flat anime colors
        val cache = IntArray(32768) { -1 }
        for (i in pixels.indices) {
            val c = pixels[i]
            val key = (((c shr 19) and 0x1F) shl 10) or (((c shr 11) and 0x1F) shl 5) or ((c shr 3) and 0x1F)
            var idx = cache[key]
            if (idx == -1) {
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                var bestIdx = 0
                var bestDist = Int.MAX_VALUE
                for (pi in 0 until pLen) {
                    val dr = r - pr[pi]
                    val dg = g - pg[pi]
                    val db = b - pb[pi]
                    // Perceptual-ish RGB distance weighting
                    val dist = dr * dr * 2 + dg * dg * 4 + db * db * 3
                    if (dist < bestDist) {
                        bestDist = dist
                        bestIdx = pi
                        if (dist == 0) break
                    }
                }
                idx = bestIdx
                cache[key] = idx
            }
            outIndices[i] = idx.toByte()
        }
    }

    /**
     * Standard GIF LZW compressor (derived from NeuQuant/GifEncoder algorithm).
     */
    private class LzwEncoder(
        private val width: Int,
        private val height: Int,
        private val pixels: ByteArray,
        colorDepth: Int
    ) {
        private val initCodeSize = max(2, colorDepth)
        private var remaining = 0
        private var curPixel = 0

        private var nBits = 0
        private var maxBits = MAX_BITS
        private var maxCode = 0
        private var maxMaxCode = 1 shl MAX_BITS

        private val htab = IntArray(HSIZE)
        private val codetab = IntArray(HSIZE)
        private var freeEnt = 0
        private var clearFlg = false

        private var gInitBits = 0
        private var clearCode = 0
        private var eofCode = 0

        private var curAccum = 0
        private var curBits = 0
        private val masks = intArrayOf(
            0x0000, 0x0001, 0x0003, 0x0007, 0x000F, 0x001F, 0x003F, 0x007F, 0x00FF,
            0x01FF, 0x03FF, 0x07FF, 0x0FFF, 0x1FFF, 0x3FFF, 0x7FFF, 0xFFFF
        )

        private var aCount = 0
        private val accum = ByteArray(256)

        fun encode(os: OutputStream) {
            os.write(initCodeSize)
            remaining = width * height
            curPixel = 0
            compress(initCodeSize + 1, os)
            os.write(0) // End of image data sub-blocks
        }

        private fun nextPixel(): Int {
            if (remaining == 0) return LZW_EOF
            remaining--
            return pixels[curPixel++].toInt() and 0xFF
        }

        private fun compress(initBits: Int, outs: OutputStream) {
            gInitBits = initBits
            clearFlg = false
            nBits = gInitBits
            maxCode = (1 shl nBits) - 1

            clearCode = 1 shl (initBits - 1)
            eofCode = clearCode + 1
            freeEnt = clearCode + 2
            aCount = 0

            var ent = nextPixel()
            var hshift = 0
            var fcode = HSIZE
            while (fcode < 65536) {
                hshift++
                fcode *= 2
            }
            hshift = 8 - hshift
            clHash(HSIZE)

            output(clearCode, outs)

            var c = nextPixel()
            outerLoop@ while (c != LZW_EOF) {
                fcode = (c shl maxBits) + ent
                var i = (c shl hshift) xor ent
                if (htab[i] == fcode) {
                    ent = codetab[i]
                    c = nextPixel()
                    continue
                } else if (htab[i] >= 0) {
                    var disp = HSIZE - i
                    if (i == 0) disp = 1
                    do {
                        i -= disp
                        if (i < 0) i += HSIZE
                        if (htab[i] == fcode) {
                            ent = codetab[i]
                            c = nextPixel()
                            continue@outerLoop
                        }
                    } while (htab[i] >= 0)
                }
                output(ent, outs)
                ent = c
                if (freeEnt < maxMaxCode) {
                    codetab[i] = freeEnt++
                    htab[i] = fcode
                } else {
                    clBlock(outs)
                }
                c = nextPixel()
            }
            output(ent, outs)
            output(eofCode, outs)
        }

        private fun clBlock(outs: OutputStream) {
            clHash(HSIZE)
            freeEnt = clearCode + 2
            clearFlg = true
            output(clearCode, outs)
        }

        private fun clHash(hsize: Int) {
            for (i in 0 until hsize) htab[i] = -1
        }

        private fun output(code: Int, outs: OutputStream) {
            curAccum = curAccum and masks[curBits]
            curAccum = if (curBits > 0) {
                curAccum or (code shl curBits)
            } else {
                code
            }
            curBits += nBits
            while (curBits >= 8) {
                charOut((curAccum and 0xFF).toByte(), outs)
                curAccum = curAccum shr 8
                curBits -= 8
            }
            if (freeEnt > maxCode || clearFlg) {
                if (clearFlg) {
                    nBits = gInitBits
                    maxCode = (1 shl nBits) - 1
                    clearFlg = false
                } else {
                    nBits++
                    maxCode = if (nBits == maxBits) maxMaxCode else (1 shl nBits) - 1
                }
            }
            if (code == eofCode) {
                while (curBits > 0) {
                    charOut((curAccum and 0xFF).toByte(), outs)
                    curAccum = curAccum shr 8
                    curBits -= 8
                }
                flushChar(outs)
            }
        }

        private fun charOut(c: Byte, outs: OutputStream) {
            accum[aCount++] = c
            if (aCount >= 254) flushChar(outs)
        }

        private fun flushChar(outs: OutputStream) {
            if (aCount > 0) {
                outs.write(aCount)
                outs.write(accum, 0, aCount)
                aCount = 0
            }
        }
    }
}
