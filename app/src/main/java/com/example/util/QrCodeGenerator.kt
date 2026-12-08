package com.example.util

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..8)
 * Generates real scannable UPI QR codes completely offline with zero third-party dependencies.
 */
object QrCodeGenerator {

    data class QrMatrix(val size: Int, val modules: Array<BooleanArray>)

    private data class VersionInfo(
        val version: Int,
        val totalCodewords: Int,
        val eccPerBlock: Int,
        val numBlocks: Int,
        val alignmentPositions: IntArray,
    )

    // Level L capacities (byte mode): v1=17, v2=32, v3=53, v4=78, v5=106, v6=134, v7=154, v8=192
    private val versions = listOf(
        VersionInfo(1, 26, 7, 1, intArrayOf()),
        VersionInfo(2, 44, 10, 1, intArrayOf(6, 18)),
        VersionInfo(3, 70, 15, 1, intArrayOf(6, 22)),
        VersionInfo(4, 100, 20, 1, intArrayOf(6, 26)),
        VersionInfo(5, 134, 26, 1, intArrayOf(6, 30)),
        VersionInfo(6, 172, 18, 2, intArrayOf(6, 34)),
        VersionInfo(7, 196, 20, 2, intArrayOf(6, 22, 38)),
        VersionInfo(8, 242, 24, 2, intArrayOf(6, 24, 42)),
    )

    fun encode(text: String): QrMatrix? {
        val dataBytes = text.toByteArray(Charsets.UTF_8)
        val ver = versions.firstOrNull { info ->
            val dataCodewords = info.totalCodewords - info.eccPerBlock * info.numBlocks
            val capacityBytes = dataCodewords - 2 // 4-bit mode + 8-bit length + 4-bit terminator
            dataBytes.size <= capacityBytes
        } ?: return null

        val size = ver.version * 4 + 17
        val dataCodewordsCount = ver.totalCodewords - ver.eccPerBlock * ver.numBlocks

        // Build bit stream: Mode 0100 (Byte), 8-bit length, payload, terminator, pad bytes
        val bits = ArrayList<Int>(dataCodewordsCount * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        appendBits(0b0100, 4)
        appendBits(dataBytes.size, 8)
        for (b in dataBytes) appendBits(b.toInt() and 0xFF, 8)

        val maxBits = dataCodewordsCount * 8
        val term = minOf(4, maxBits - bits.size)
        repeat(term) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        var padToggle = true
        while (bits.size < maxBits) {
            appendBits(if (padToggle) 0xEC else 0x11, 8)
            padToggle = !padToggle
        }

        val dataCodewords = IntArray(dataCodewordsCount) { idx ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[idx * 8 + b]
            v
        }

        // Split into blocks & compute Reed-Solomon ECC
        val blocksData = ArrayList<IntArray>()
        val blocksEcc = ArrayList<IntArray>()
        val shortBlockLen = dataCodewordsCount / ver.numBlocks
        val longBlocks = dataCodewordsCount % ver.numBlocks
        val rsDivisor = rsComputeDivisor(ver.eccPerBlock)
        var offset = 0
        for (b in 0 until ver.numBlocks) {
            val len = shortBlockLen + if (b >= ver.numBlocks - longBlocks) 1 else 0
            val slice = dataCodewords.copyOfRange(offset, offset + len)
            offset += len
            blocksData.add(slice)
            blocksEcc.add(rsComputeRemainder(slice, rsDivisor))
        }

        // Interleave data + ECC codewords
        val allCodewords = ArrayList<Int>(ver.totalCodewords)
        val maxDataLen = blocksData.maxOf { it.size }
        for (i in 0 until maxDataLen) {
            for (blk in blocksData) if (i < blk.size) allCodewords.add(blk[i])
        }
        for (i in 0 until ver.eccPerBlock) {
            for (ecc in blocksEcc) allCodewords.add(ecc[i])
        }

        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        // Function patterns
        drawFinder(modules, isFunction, 3, 3)
        drawFinder(modules, isFunction, size - 4, 3)
        drawFinder(modules, isFunction, 3, size - 4)

        // Timing patterns
        for (i in 0 until size) {
            setFunc(modules, isFunction, 6, i, i % 2 == 0)
            setFunc(modules, isFunction, i, 6, i % 2 == 0)
        }

        // Alignment patterns
        val pos = ver.alignmentPositions
        for (i in pos.indices) {
            for (j in pos.indices) {
                val isFinderCorner = (i == 0 && j == 0) || (i == 0 && j == pos.lastIndex) || (i == pos.lastIndex && j == 0)
                if (!isFinderCorner) drawAlignment(modules, isFunction, pos[i], pos[j])
            }
        }

        // Reserve format info + dark module
        drawFormatBits(modules, isFunction, 0)
        if (ver.version >= 7) drawVersionBits(modules, isFunction, ver.version)

        // Place data bits (zigzag upwards/downwards)
        var bitIndex = 0
        val totalBits = allCodewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (vert in 0 until size) {
                for (j in 0 until 2) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!isFunction[y][x] && bitIndex < totalBits) {
                        val cw = allCodewords[bitIndex ushr 3]
                        val bit = ((cw ushr (7 - (bitIndex and 7))) and 1) != 0
                        modules[y][x] = bit
                        bitIndex++
                    }
                }
            }
            right -= 2
        }

        // Apply Mask 0 ((x + y) % 2 == 0) — clean & standard
        val mask = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (!isFunction[y][x] && (x + y) % 2 == 0) {
                    modules[y][x] = !modules[y][x]
                }
            }
        }
        drawFormatBits(modules, isFunction, mask)
        return QrMatrix(size, modules)
    }

    private fun setFunc(m: Array<BooleanArray>, f: Array<BooleanArray>, x: Int, y: Int, dark: Boolean) {
        if (y in m.indices && x in m.indices) {
            m[y][x] = dark
            f[y][x] = true
        }
    }

    private fun drawFinder(m: Array<BooleanArray>, f: Array<BooleanArray>, cx: Int, cy: Int) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                val x = cx + dx
                val y = cy + dy
                if (x in m.indices && y in m.indices) {
                    setFunc(m, f, x, y, dist != 2 && dist != 4)
                }
            }
        }
    }

    private fun drawAlignment(m: Array<BooleanArray>, f: Array<BooleanArray>, cx: Int, cy: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                setFunc(m, f, cx + dx, cy + dy, dist != 1)
            }
        }
    }

    private fun drawFormatBits(m: Array<BooleanArray>, f: Array<BooleanArray>, mask: Int) {
        val size = m.size
        val data = (0b01 shl 3) or mask // ECC Level L = 01
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = ((data shl 10) or rem) xor 0x5412

        for (i in 0..5) setFunc(m, f, 8, i, ((bits ushr i) and 1) != 0)
        setFunc(m, f, 8, 7, ((bits ushr 6) and 1) != 0)
        setFunc(m, f, 8, 8, ((bits ushr 7) and 1) != 0)
        setFunc(m, f, 7, 8, ((bits ushr 8) and 1) != 0)
        for (i in 9..14) setFunc(m, f, 14 - i, 8, ((bits ushr i) and 1) != 0)

        for (i in 0..7) setFunc(m, f, size - 1 - i, 8, ((bits ushr i) and 1) != 0)
        for (i in 8..14) setFunc(m, f, 8, size - 15 + i, ((bits ushr i) and 1) != 0)
        setFunc(m, f, 8, size - 8, true) // Dark module
    }

    private fun drawVersionBits(m: Array<BooleanArray>, f: Array<BooleanArray>, version: Int) {
        val size = m.size
        var rem = version
        repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val bit = ((bits ushr i) and 1) != 0
            val a = size - 11 + i % 3
            val b = i / 3
            setFunc(m, f, a, b, bit)
            setFunc(m, f, b, a, bit)
        }
    }

    private fun rsComputeDivisor(degree: Int): IntArray {
        val result = IntArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until degree) {
                result[j] = rsMultiply(result[j], root)
                if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
            }
            root = rsMultiply(root, 0x02)
        }
        return result
    }

    private fun rsComputeRemainder(data: IntArray, divisor: IntArray): IntArray {
        val result = IntArray(divisor.size)
        for (b in data) {
            val factor = b xor result[0]
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.lastIndex] = 0
            for (i in divisor.indices) {
                result[i] = result[i] xor rsMultiply(divisor[i], factor)
            }
        }
        return result
    }

    private fun rsMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }
}
