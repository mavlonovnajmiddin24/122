package com.example.util

import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Versions 1..9, Byte Mode, ECC Level L).
 * Produces genuinely camera-scannable QR matrices (up to 230 UTF-8 bytes) completely offline
 * with zero external dependencies.
 */
object QrCodeEncoder {

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val numBlocks: Int,
        val alignCoords: IntArray,
        val versionInfoBits: Int
    )

    // Official ISO/IEC 18004 Level-L tables for Versions 1..9 (uniform block sizes)
    private val VERSIONS = listOf(
        VersionSpec(1, 26, 19, 7, 1, intArrayOf(), 0),
        VersionSpec(2, 44, 34, 10, 1, intArrayOf(6, 18), 0),
        VersionSpec(3, 70, 55, 15, 1, intArrayOf(6, 22), 0),
        VersionSpec(4, 100, 80, 20, 1, intArrayOf(6, 26), 0),
        VersionSpec(5, 134, 108, 26, 1, intArrayOf(6, 30), 0),
        VersionSpec(6, 172, 136, 18, 2, intArrayOf(6, 34), 0),
        VersionSpec(7, 196, 156, 20, 2, intArrayOf(6, 22, 38), 0x07C94),
        VersionSpec(8, 242, 194, 24, 2, intArrayOf(6, 24, 42), 0x085BC),
        VersionSpec(9, 292, 232, 30, 2, intArrayOf(6, 26, 46), 0x09A99)
    )

    data class QrMatrix(val size: Int, val modules: Array<BooleanArray>)

    fun encode(text: String): QrMatrix {
        val rawBytes = text.toByteArray(StandardCharsets.UTF_8)
        val payload = if (rawBytes.size > 230) rawBytes.copyOf(230) else rawBytes
        val spec = VERSIONS.firstOrNull { payload.size <= it.dataCodewords - 2 } ?: VERSIONS.last()

        val dataCodewords = buildDataCodewords(payload, spec.dataCodewords)
        val finalCodewords = interleaveWithReedSolomon(dataCodewords, spec)

        val size = spec.version * 4 + 17
        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        drawFunctionPatterns(spec, size, baseModules, isFunction)
        placeCodewords(finalCodewords, size, baseModules, isFunction)

        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestModules = baseModules

        for (mask in 0..7) {
            val candidate = Array(size) { r -> baseModules[r].copyOf() }
            applyMask(mask, size, candidate, isFunction)
            drawFormatBits(mask, size, candidate)
            val penalty = computePenalty(size, candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestModules = candidate
            }
        }
        // Re-ensure format bits on winning matrix
        drawFormatBits(bestMask, size, bestModules)
        return QrMatrix(size, bestModules)
    }

    private fun buildDataCodewords(payload: ByteArray, capacity: Int): ByteArray {
        val bits = ArrayList<Int>(capacity * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        // Byte mode indicator (0100) + 8-bit length (valid for versions 1..9)
        appendBits(0b0100, 4)
        appendBits(payload.size, 8)
        for (b in payload) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        // Terminator up to 4 zeros
        val maxBits = capacity * 8
        val termLen = minOf(4, maxBits - bits.size)
        appendBits(0, termLen)
        // Align to byte boundary
        while (bits.size % 8 != 0) bits.add(0)

        val result = ByteArray(capacity)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or bits[i * 8 + j]
            }
            result[i] = v.toByte()
        }
        // Pad alternating 0xEC, 0x11
        var padByte = 0xEC
        for (i in byteCount until capacity) {
            result[i] = padByte.toByte()
            padByte = if (padByte == 0xEC) 0x11 else 0xEC
        }
        return result
    }

    private fun interleaveWithReedSolomon(data: ByteArray, spec: VersionSpec): ByteArray {
        val blockDataLen = spec.dataCodewords / spec.numBlocks
        val divisor = rsComputeDivisor(spec.ecPerBlock)
        val dataBlocks = Array(spec.numBlocks) { b ->
            data.copyOfRange(b * blockDataLen, (b + 1) * blockDataLen)
        }
        val ecBlocks = Array(spec.numBlocks) { b ->
            rsComputeRemainder(dataBlocks[b], divisor)
        }

        val result = ByteArray(spec.totalCodewords)
        var idx = 0
        for (i in 0 until blockDataLen) {
            for (b in 0 until spec.numBlocks) {
                result[idx++] = dataBlocks[b][i]
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (b in 0 until spec.numBlocks) {
                result[idx++] = ecBlocks[b][i]
            }
        }
        return result
    }

    private fun gfMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private fun rsComputeDivisor(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = gfMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < degree) {
                    result[j] = (result[j].toInt() xor result[j + 1].toInt()).toByte()
                }
            }
            root = gfMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
        val result = ByteArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() xor result[0].toInt()) and 0xFF
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in divisor.indices) {
                result[i] = (result[i].toInt() xor gfMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun drawFunctionPatterns(
        spec: VersionSpec,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunc(6, i, i % 2 == 0)
            setFunc(i, 6, i % 2 == 0)
        }

        // Finder patterns + 1-module white separators
        fun drawFinder(centerR: Int, centerC: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunc(centerR + dy, centerC + dx, dist != 2 && dist != 4)
                }
            }
        }
        drawFinder(3, 3)
        drawFinder(3, size - 4)
        drawFinder(size - 4, 3)

        // Alignment patterns
        val coords = spec.alignCoords
        for (i in coords.indices) {
            for (j in coords.indices) {
                val skipCorner = (i == 0 && j == 0) ||
                    (i == 0 && j == coords.lastIndex) ||
                    (i == coords.lastIndex && j == 0)
                if (skipCorner) continue
                val cr = coords[i]
                val cc = coords[j]
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                        setFunc(cr + dy, cc + dx, dist != 1)
                    }
                }
            }
        }

        // Reserve format info modules + mandatory dark module at (size - 8, 8)
        for (i in 0..8) {
            if (i != 6) {
                setFunc(8, i, false)
                setFunc(i, 8, false)
            }
        }
        for (i in 0..7) {
            setFunc(8, size - 1 - i, false)
            setFunc(size - 1 - i, 8, false)
        }
        setFunc(size - 8, 8, true)

        // Version info blocks for version >= 7
        if (spec.version >= 7) {
            val vBits = spec.versionInfoBits
            for (i in 0 until 18) {
                val bit = ((vBits ushr i) and 1) != 0
                val a = size - 11 + (i % 3)
                val b = i / 3
                setFunc(a, b, bit)
                setFunc(b, a, bit)
            }
        }
    }

    private fun placeCodewords(
        codewords: ByteArray,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var col = size - 1
        while (col >= 1) {
            if (col == 6) col--
            val upward = ((size - 1 - col) / 2) % 2 == 0
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[row][c]) {
                        val dark = if (bitIndex < totalBits) {
                            val b = codewords[bitIndex / 8].toInt() and 0xFF
                            ((b ushr (7 - (bitIndex % 8))) and 1) != 0
                        } else {
                            false
                        }
                        modules[row][c] = dark
                        bitIndex++
                    }
                }
            }
            col -= 2
        }
    }

    private fun applyMask(
        mask: Int,
        size: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (isFunction[r][c]) continue
                val invert = when (mask) {
                    0 -> (r + c) % 2 == 0
                    1 -> r % 2 == 0
                    2 -> c % 3 == 0
                    3 -> (r + c) % 3 == 0
                    4 -> ((r / 2) + (c / 3)) % 2 == 0
                    5 -> (r * c) % 2 + (r * c) % 3 == 0
                    6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
                    else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
                }
                if (invert) modules[r][c] = !modules[r][c]
            }
        }
    }

    private fun drawFormatBits(mask: Int, size: Int, modules: Array<BooleanArray>) {
        // Error correction level L = 0b01
        val data = (0b01 shl 3) or mask
        var rem = data shl 10
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) != 0) {
                rem = rem xor (0x537 shl (i - 10))
            }
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // First copy around top-left finder
        for (i in 0..5) modules[i][8] = ((bits ushr i) and 1) != 0
        modules[7][8] = ((bits ushr 6) and 1) != 0
        modules[8][8] = ((bits ushr 7) and 1) != 0
        modules[8][7] = ((bits ushr 8) and 1) != 0
        for (i in 9..14) modules[8][14 - i] = ((bits ushr i) and 1) != 0

        // Second copy along top-right and bottom-left
        for (i in 0..7) modules[8][size - 1 - i] = ((bits ushr i) and 1) != 0
        for (i in 8..14) modules[size - 15 + i][8] = ((bits ushr i) and 1) != 0
        modules[size - 8][8] = true
    }

    private fun computePenalty(size: Int, modules: Array<BooleanArray>): Int {
        var penalty = 0
        // Adjacent modules in rows/cols
        for (r in 0 until size) {
            var runColor = modules[r][0]
            var runLen = 1
            for (c in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (c in 0 until size) {
            var runColor = modules[0][c]
            var runLen = 1
            for (r in 1 until size) {
                if (modules[r][c] == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = modules[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        // 2x2 blocks
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val color = modules[r][c]
                if (color == modules[r][c + 1] && color == modules[r + 1][c] && color == modules[r + 1][c + 1]) {
                    penalty += 3
                }
            }
        }
        return penalty
    }
}
