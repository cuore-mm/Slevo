package com.websarva.wings.android.slevo.ui.common.favicon

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream

/**
 * [FaviconUrlResolver] と [FaviconIcoDecoder]（ICO 抽出・DIB デコード）のユニットテスト。
 */
class FaviconSupportTest {

    @Before
    fun setUp() {
        FaviconUrlResolver.clearCache()
    }

    @Test
    fun resolveCandidates_subdomainUrl_returnsHostThenParentDomain() {
        val candidates = FaviconUrlResolver.resolveCandidates("https://nova.5ch.net/livegalileo/")

        assertEquals(
            listOf(
                "https://nova.5ch.net/favicon.ico",
                "https://5ch.net/favicon.ico",
            ),
            candidates,
        )
    }

    @Test
    fun resolveCandidates_twoLabelDomain_returnsSingleCandidate() {
        val candidates = FaviconUrlResolver.resolveCandidates("https://5ch.io/test/")

        assertEquals(listOf("https://5ch.io/favicon.ico"), candidates)
    }

    @Test
    fun resolveCandidates_multiPartPublicSuffix_preservesRegistrableDomain() {
        assertEquals(
            listOf("https://example.co.jp/favicon.ico"),
            FaviconUrlResolver.resolveCandidates("https://example.co.jp/board/"),
        )
        assertEquals(
            listOf(
                "https://bbs.example.co.jp/favicon.ico",
                "https://example.co.jp/favicon.ico",
            ),
            FaviconUrlResolver.resolveCandidates("https://bbs.example.co.jp/board/"),
        )
    }

    @Test
    fun resolveCandidates_invalidOrNonHttpUrl_returnsEmpty() {
        assertTrue(FaviconUrlResolver.resolveCandidates("").isEmpty())
        assertTrue(FaviconUrlResolver.resolveCandidates("ftp://example.com/board/").isEmpty())
        assertTrue(FaviconUrlResolver.resolveCandidates("not a url").isEmpty())
    }

    @Test
    fun extractBestIcoPayload_prefersLargestPngEntry() {
        val smallPng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x01, 0x02,
        )
        val largePng = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x0A, 0x0B, 0x0C, 0x0D,
        )
        val icoBytes = buildMultiEntryIco(
            listOf(
                IcoTestEntry(width = 16, height = 16, bitCount = 32, data = smallPng),
                IcoTestEntry(width = 64, height = 64, bitCount = 32, data = largePng),
            ),
        )

        val payload = extractBestIcoPayload(icoBytes)
        assertTrue(payload is ExtractedIcoPayload.Png)
        assertArrayEquals(largePng, (payload as ExtractedIcoPayload.Png).bytes)
    }

    @Test
    fun extractBestIcoPayload_decodes32bppDibWithAlpha() {
        // 2x2 ボトムアップ 32bpp DIB:
        // 下段 (y=1): [赤(alpha=255), 透明(alpha=0)]
        // 上段 (y=0): [緑(alpha=128), 青(alpha=255)]
        val dib = ByteArrayOutputStream().apply {
            writeDibHeader(width = 2, height = 4, bitCount = 32, clrUsed = 0)
            // bottom row (y=1): BGRA
            write(byteArrayOf(0x00, 0x00, 0xFF.toByte(), 0xFF.toByte()))
            write(byteArrayOf(0x00, 0x00, 0x00, 0x00))
            // top row (y=0): BGRA
            write(byteArrayOf(0x00, 0xFF.toByte(), 0x00, 0x80.toByte()))
            write(byteArrayOf(0xFF.toByte(), 0x00, 0x00, 0xFF.toByte()))
            // AND mask (4 bytes per row * 2 rows)
            write(ByteArray(8))
        }.toByteArray()

        val icoBytes = buildMultiEntryIco(
            listOf(IcoTestEntry(width = 2, height = 2, bitCount = 32, data = dib)),
        )
        val payload = extractBestIcoPayload(icoBytes) as ExtractedIcoPayload.ArgbPixels

        assertEquals(2, payload.width)
        assertEquals(2, payload.height)
        assertEquals(0x8000FF00.toInt(), payload.pixels[0]) // (0, 0) 緑 alpha=0x80
        assertEquals(0xFF0000FF.toInt(), payload.pixels[1]) // (1, 0) 青 alpha=0xFF
        assertEquals(0xFFFF0000.toInt(), payload.pixels[2]) // (0, 1) 赤 alpha=0xFF
        assertEquals(0x00000000, payload.pixels[3]) // (1, 1) 透明
    }

    @Test
    fun extractBestIcoPayload_decodes8bppPaletteWithAndMask() {
        // 2x1 8bpp パレット (2 色): index0=白, index1=赤。AND マスクで x=1 を透過にする。
        val dib = ByteArrayOutputStream().apply {
            writeDibHeader(width = 2, height = 2, bitCount = 8, clrUsed = 2)
            // palette (BGRA): [白, 赤]
            write(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x00))
            write(byteArrayOf(0x00, 0x00, 0xFF.toByte(), 0x00))
            // XOR row (4-byte aligned): index0, index1, pad, pad
            write(byteArrayOf(0x00, 0x01, 0x00, 0x00))
            // AND mask row (4-byte aligned): bit7(x=0)=0(opaque), bit6(x=1)=1(transparent) -> 0x40
            write(byteArrayOf(0x40, 0x00, 0x00, 0x00))
        }.toByteArray()

        val icoBytes = buildMultiEntryIco(
            listOf(IcoTestEntry(width = 2, height = 1, bitCount = 8, data = dib)),
        )
        val payload = extractBestIcoPayload(icoBytes) as ExtractedIcoPayload.ArgbPixels

        assertEquals(2, payload.width)
        assertEquals(1, payload.height)
        assertEquals(0xFFFFFFFF.toInt(), payload.pixels[0])
        assertEquals(0x00FF0000, payload.pixels[1])
    }

    @Test
    fun extractBestIcoPayload_decodes4bppPaletteWithAndMask() {
        // 2x1 4bpp パレット (2 色): index0=青, index1=緑。AND マスクで x=0 を透過にする。
        val dib = ByteArrayOutputStream().apply {
            writeDibHeader(width = 2, height = 2, bitCount = 4, clrUsed = 2)
            // palette (BGRA): [青, 緑]
            write(byteArrayOf(0xFF.toByte(), 0x00, 0x00, 0x00))
            write(byteArrayOf(0x00, 0xFF.toByte(), 0x00, 0x00))
            // XOR row: high nibble=0 (x=0), low nibble=1 (x=1) -> 0x01, pad 3 bytes
            write(byteArrayOf(0x01, 0x00, 0x00, 0x00))
            // AND mask row: bit7(x=0)=1(transparent), bit6(x=1)=0(opaque) -> 0x80
            write(byteArrayOf(0x80.toByte(), 0x00, 0x00, 0x00))
        }.toByteArray()

        val icoBytes = buildMultiEntryIco(
            listOf(IcoTestEntry(width = 2, height = 1, bitCount = 4, data = dib)),
        )
        val payload = extractBestIcoPayload(icoBytes) as ExtractedIcoPayload.ArgbPixels

        assertEquals(0x000000FF, payload.pixels[0])
        assertEquals(0xFF00FF00.toInt(), payload.pixels[1])
    }

    @Test
    fun extractBestIcoPayload_invalidData_returnsNull() {
        assertNull(extractBestIcoPayload(byteArrayOf()))
        assertNull(extractBestIcoPayload(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x00, 0x00)))
    }

    private class IcoTestEntry(
        val width: Int,
        val height: Int,
        val bitCount: Int,
        val data: ByteArray,
    )

    private fun buildMultiEntryIco(entries: List<IcoTestEntry>): ByteArray {
        val out = ByteArrayOutputStream()
        out.writeUInt16LE(0) // reserved
        out.writeUInt16LE(1) // type = icon
        out.writeUInt16LE(entries.size)

        var currentOffset = 6 + entries.size * 16
        entries.forEach { entry ->
            out.write(if (entry.width >= 256) 0 else entry.width)
            out.write(if (entry.height >= 256) 0 else entry.height)
            out.write(0) // colorCount
            out.write(0) // reserved
            out.writeUInt16LE(1) // planes
            out.writeUInt16LE(entry.bitCount)
            out.writeInt32LE(entry.data.size)
            out.writeInt32LE(currentOffset)
            currentOffset += entry.data.size
        }
        entries.forEach { out.write(it.data) }
        return out.toByteArray()
    }

    private fun ByteArrayOutputStream.writeDibHeader(
        width: Int,
        height: Int,
        bitCount: Int,
        clrUsed: Int,
    ) {
        writeInt32LE(40) // headerSize
        writeInt32LE(width)
        writeInt32LE(height)
        writeUInt16LE(1) // planes
        writeUInt16LE(bitCount)
        writeInt32LE(0) // BI_RGB
        writeInt32LE(0) // imageSize
        writeInt32LE(0) // xPpm
        writeInt32LE(0) // yPpm
        writeInt32LE(clrUsed)
        writeInt32LE(0) // clrImportant
    }

    private fun ByteArrayOutputStream.writeUInt16LE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
    }

    private fun ByteArrayOutputStream.writeInt32LE(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }
}
