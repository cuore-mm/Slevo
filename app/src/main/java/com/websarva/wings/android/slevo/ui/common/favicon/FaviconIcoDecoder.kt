package com.websarva.wings.android.slevo.ui.common.favicon

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import okio.ByteString.Companion.toByteString

/**
 * ICO ファイル内の 1 エントリを表すメタデータ。
 */
internal data class IcoDirectoryEntry(
    val width: Int,
    val height: Int,
    val colorCount: Int,
    val bitCount: Int,
    val bytesInRes: Int,
    val imageOffset: Int,
)

/**
 * ICO から抽出されたエントリの生ペイロード種別を表す。
 */
internal sealed interface ExtractedIcoPayload {
    /** PNG バイト列がそのまま埋め込まれているエントリ。 */
    class Png(val bytes: ByteArray) : ExtractedIcoPayload

    /** DIB（BITMAPINFOHEADER + ピクセル + AND マスク）から復元した ARGB ピクセル配列。 */
    class ArgbPixels(
        val width: Int,
        val height: Int,
        val pixels: IntArray,
    ) : ExtractedIcoPayload
}

/**
 * Windows `.ico` フォーマット（PNG 埋め込みおよび 1/4/8/24/32bpp BMP 埋め込み）を
 * Coil 3 でデコードするためのカスタム [Decoder]。
 *
 * 掲示板サイトの `/favicon.ico` にはパレット付き BMP や AND マスク透過を含む古い ICO が多いため、
 * 最大解像度エントリを優先して選択し、標準 `BitmapFactory` で失敗する形式も確実に復元する。
 */
class FaviconIcoDecoder(
    private val source: ImageSource,
) : Decoder {

    /**
     * ICO バイト列を読み込み、最適なエントリを [DecodeResult] としてデコードする。
     */
    override suspend fun decode(): DecodeResult? {
        val bytes = source.source().use { it.readByteArray() }
        val payload = extractBestIcoPayload(bytes) ?: return null
        val bitmap = when (payload) {
            is ExtractedIcoPayload.Png -> {
                BitmapFactory.decodeByteArray(payload.bytes, 0, payload.bytes.size)
            }
            is ExtractedIcoPayload.ArgbPixels -> {
                Bitmap.createBitmap(
                    payload.pixels,
                    payload.width,
                    payload.height,
                    Bitmap.Config.ARGB_8888,
                )
            }
        } ?: return null
        return DecodeResult(
            image = bitmap.asImage(),
            isSampled = false,
        )
    }

    /**
     * 先頭 4 バイトの ICO マジック（`00 00 01 00`）を非消費で検査し、[FaviconIcoDecoder] を生成するファクトリ。
     */
    class Factory : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder? {
            if (!result.source.source().rangeEquals(0, ICO_MAGIC_BYTE_STRING)) {
                return null
            }
            return FaviconIcoDecoder(result.source)
        }
    }

    private companion object {
        val ICO_MAGIC_BYTE_STRING = byteArrayOf(0x00, 0x00, 0x01, 0x00).toByteString()
    }
}

/**
 * ICO バイト列から最大解像度かつ高ビット深度のエントリを選び、デコード済みペイロードを返す。
 *
 * 不正なヘッダや対応外フォーマットの場合は `null` を返す。
 */
internal fun extractBestIcoPayload(bytes: ByteArray): ExtractedIcoPayload? {
    // --- Header validation ---
    if (bytes.size < ICO_HEADER_SIZE) return null
    val reserved = readUInt16LE(bytes, 0)
    val type = readUInt16LE(bytes, 2)
    val count = readUInt16LE(bytes, 4)
    if (reserved != 0 || type != ICO_TYPE_ICON || count <= 0) return null

    // --- Directory parsing ---
    val entries = buildList {
        for (i in 0 until count) {
            val offset = ICO_HEADER_SIZE + i * ICO_DIR_ENTRY_SIZE
            if (offset + ICO_DIR_ENTRY_SIZE > bytes.size) break
            val rawWidth = bytes[offset].toInt() and 0xFF
            val rawHeight = bytes[offset + 1].toInt() and 0xFF
            val colorCount = bytes[offset + 2].toInt() and 0xFF
            val bitCount = readUInt16LE(bytes, offset + 6)
            val bytesInRes = readInt32LE(bytes, offset + 8)
            val imageOffset = readInt32LE(bytes, offset + 12)
            if (bytesInRes <= 0 || imageOffset < ICO_HEADER_SIZE) continue
            if (imageOffset.toLong() + bytesInRes.toLong() > bytes.size.toLong()) continue
            add(
                IcoDirectoryEntry(
                    width = if (rawWidth == 0) 256 else rawWidth,
                    height = if (rawHeight == 0) 256 else rawHeight,
                    colorCount = colorCount,
                    bitCount = bitCount,
                    bytesInRes = bytesInRes,
                    imageOffset = imageOffset,
                ),
            )
        }
    }
    if (entries.isEmpty()) return null

    // --- Entry selection (largest resolution, then PNG / highest bpp) ---
    val sortedEntries = entries.sortedWith(
        compareByDescending<IcoDirectoryEntry> { maxOf(it.width, it.height) }
            .thenByDescending { isPngSlice(bytes, it.imageOffset, it.bytesInRes) }
            .thenByDescending { it.bitCount }
            .thenByDescending { it.bytesInRes },
    )

    for (entry in sortedEntries) {
        if (isPngSlice(bytes, entry.imageOffset, entry.bytesInRes)) {
            val pngBytes = bytes.copyOfRange(entry.imageOffset, entry.imageOffset + entry.bytesInRes)
            return ExtractedIcoPayload.Png(pngBytes)
        }
        val decoded = decodeDibEntry(bytes, entry)
        if (decoded != null) return decoded
    }
    return null
}

/**
 * ICO 内の DIB（BITMAPINFOHEADER + ピクセル配列 + AND マスク）エントリを ARGB ピクセル配列へ変換する。
 */
private fun decodeDibEntry(
    bytes: ByteArray,
    entry: IcoDirectoryEntry,
): ExtractedIcoPayload.ArgbPixels? {
    // --- BITMAPINFOHEADER ---
    val base = entry.imageOffset
    val end = entry.imageOffset + entry.bytesInRes
    if (entry.bytesInRes < BITMAP_INFO_HEADER_SIZE) return null

    val headerSize = readInt32LE(bytes, base)
    if (headerSize < BITMAP_INFO_HEADER_SIZE || base + headerSize > end) return null

    val dibWidth = readInt32LE(bytes, base + 4)
    val dibHeight = readInt32LE(bytes, base + 8)
    val bitCount = readUInt16LE(bytes, base + 14)
    val compression = readInt32LE(bytes, base + 16)
    val clrUsed = readInt32LE(bytes, base + 32)
    if (compression != BI_RGB) return null

    val width = if (dibWidth > 0) dibWidth else entry.width
    val isTopDown = dibHeight < 0
    val absDibHeight = kotlin.math.abs(dibHeight)
    // ICO の DIB は XOR と AND マスク両方の高さを合算した値（実高さの 2 倍）を持つ。
    val height = when {
        absDibHeight == entry.height * 2 -> entry.height
        absDibHeight > 0 && absDibHeight % 2 == 0 -> absDibHeight / 2
        else -> entry.height
    }
    if (width <= 0 || height <= 0 || width > MAX_ICO_DIMENSION || height > MAX_ICO_DIMENSION) {
        return null
    }
    if (bitCount !in SUPPORTED_BIT_COUNTS) return null

    // --- Color palette ---
    val paletteOffset = base + headerSize
    val paletteCount = when {
        bitCount <= 8 -> if (clrUsed > 0) clrUsed else (1 shl bitCount)
        else -> if (clrUsed > 0) clrUsed else 0
    }
    val paletteByteLength = paletteCount * 4
    val xorOffset = paletteOffset + paletteByteLength
    if (xorOffset > end) return null

    val palette = IntArray(paletteCount) { index ->
        val p = paletteOffset + index * 4
        val b = bytes[p].toInt() and 0xFF
        val g = bytes[p + 1].toInt() and 0xFF
        val r = bytes[p + 2].toInt() and 0xFF
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    // --- XOR pixel decoding ---
    val xorRowStride = ((width * bitCount + 31) / 32) * 4
    val xorByteLength = xorRowStride * height
    if (xorOffset + xorByteLength > end) return null

    val pixels = IntArray(width * height)
    var hasNonZeroAlphaIn32bpp = false

    for (row in 0 until height) {
        val dstY = if (isTopDown) row else (height - 1 - row)
        val rowStart = xorOffset + row * xorRowStride
        for (x in 0 until width) {
            val argb = when (bitCount) {
                32 -> {
                    val p = rowStart + x * 4
                    val b = bytes[p].toInt() and 0xFF
                    val g = bytes[p + 1].toInt() and 0xFF
                    val r = bytes[p + 2].toInt() and 0xFF
                    val a = bytes[p + 3].toInt() and 0xFF
                    if (a != 0) hasNonZeroAlphaIn32bpp = true
                    (a shl 24) or (r shl 16) or (g shl 8) or b
                }
                24 -> {
                    val p = rowStart + x * 3
                    val b = bytes[p].toInt() and 0xFF
                    val g = bytes[p + 1].toInt() and 0xFF
                    val r = bytes[p + 2].toInt() and 0xFF
                    (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
                8 -> {
                    val idx = bytes[rowStart + x].toInt() and 0xFF
                    palette.getOrElse(idx) { 0 }
                }
                4 -> {
                    val byteVal = bytes[rowStart + (x / 2)].toInt() and 0xFF
                    val idx = if (x % 2 == 0) (byteVal ushr 4) else (byteVal and 0x0F)
                    palette.getOrElse(idx) { 0 }
                }
                1 -> {
                    val byteVal = bytes[rowStart + (x / 8)].toInt() and 0xFF
                    val idx = (byteVal ushr (7 - (x % 8))) and 1
                    palette.getOrElse(idx) { 0 }
                }
                else -> 0
            }
            pixels[dstY * width + x] = argb
        }
    }

    // --- AND mask transparency ---
    val andOffset = xorOffset + xorByteLength
    val andRowStride = ((width + 31) / 32) * 4
    val hasAndMask = andOffset + andRowStride * height <= end
    val applyAndMask = hasAndMask && (bitCount != 32 || !hasNonZeroAlphaIn32bpp)

    if (bitCount == 32 && !hasNonZeroAlphaIn32bpp) {
        // 全ピクセル alpha == 0 の 32bpp ICO は不透明扱いにしてから AND マスクで抜く。
        for (i in pixels.indices) {
            pixels[i] = pixels[i] or (0xFF shl 24)
        }
    }
    if (applyAndMask) {
        for (row in 0 until height) {
            val dstY = if (isTopDown) row else (height - 1 - row)
            val rowStart = andOffset + row * andRowStride
            for (x in 0 until width) {
                val byteVal = bytes[rowStart + (x / 8)].toInt() and 0xFF
                val maskBit = (byteVal ushr (7 - (x % 8))) and 1
                if (maskBit == 1) {
                    pixels[dstY * width + x] = pixels[dstY * width + x] and 0x00FFFFFF
                }
            }
        }
    }

    return ExtractedIcoPayload.ArgbPixels(width = width, height = height, pixels = pixels)
}

private fun isPngSlice(bytes: ByteArray, offset: Int, length: Int): Boolean {
    if (length < PNG_SIGNATURE.size || offset + PNG_SIGNATURE.size > bytes.size) return false
    for (i in PNG_SIGNATURE.indices) {
        if (bytes[offset + i] != PNG_SIGNATURE[i]) return false
    }
    return true
}

private fun readUInt16LE(bytes: ByteArray, offset: Int): Int {
    return (bytes[offset].toInt() and 0xFF) or
        ((bytes[offset + 1].toInt() and 0xFF) shl 8)
}

private fun readInt32LE(bytes: ByteArray, offset: Int): Int {
    return (bytes[offset].toInt() and 0xFF) or
        ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
        ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
        ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}

private const val ICO_HEADER_SIZE = 6
private const val ICO_DIR_ENTRY_SIZE = 16
private const val ICO_TYPE_ICON = 1
private const val BITMAP_INFO_HEADER_SIZE = 40
private const val BI_RGB = 0
private const val MAX_ICO_DIMENSION = 512
private val SUPPORTED_BIT_COUNTS = setOf(1, 4, 8, 24, 32)
private val PNG_SIGNATURE = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
)
