package io.github.nahaichukplaton.blstats.core.network.beatsaver

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.DataFormatException
import java.util.zip.Inflater

private const val END_OF_CENTRAL_DIRECTORY_SIGNATURE = 0x06054b50
private const val END_OF_CENTRAL_DIRECTORY_SIZE = 22
private const val EOCD_DIRECTORY_OFFSET = 16

private const val CENTRAL_HEADER_SIGNATURE = 0x02014b50
private const val CENTRAL_HEADER_SIZE = 46
private const val CENTRAL_METHOD = 10
private const val CENTRAL_COMPRESSED_SIZE = 20
private const val CENTRAL_UNCOMPRESSED_SIZE = 24
private const val CENTRAL_NAME_LENGTH = 28
private const val CENTRAL_EXTRA_LENGTH = 30
private const val CENTRAL_COMMENT_LENGTH = 32
private const val CENTRAL_LOCAL_HEADER_OFFSET = 42

private const val LOCAL_HEADER_SIGNATURE = 0x04034b50
private const val LOCAL_HEADER_SIZE = 30
private const val LOCAL_NAME_LENGTH = 26
private const val LOCAL_EXTRA_LENGTH = 28

private const val METHOD_STORED = 0
private const val METHOD_DEFLATED = 8

private const val UNSIGNED_INT_MASK = 0xFFFFFFFFL
private const val UNSIGNED_SHORT_MASK = 0xFFFF

/** Запись центрального каталога zip. Смещение [localHeaderOffset] считается от начала архива. */
private class CentralEntry(
    val name: String,
    val method: Int,
    val compressedSize: Long,
    val uncompressedSize: Long,
    val localHeaderOffset: Long,
)

/**
 * Достаёт из хвоста zip-архива первую запись, чьё имя подходит под [matches].
 *
 * Возвращает `null`, если запись нельзя прочитать из одного только хвоста: каталог или сама запись
 * начинаются раньше, архив в формате zip64, запись больше [maxSize], либо данные повреждены. В этом
 * случае архив нужно читать целиком.
 *
 * @param tail последние байты архива
 * @param tailOffset смещение [tail] от начала архива
 */
internal fun readEntryFromZipTail(
    tail: ByteArray,
    tailOffset: Long,
    maxSize: Int,
    matches: (String) -> Boolean,
): ByteArray? {
    val buffer = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
    val entry = buffer.centralEntries(tailOffset).firstOrNull { matches(it.name) }
    return entry?.takeIf { it.uncompressedSize <= maxSize }?.let { buffer.readEntry(it, tailOffset) }
}

private fun ByteBuffer.centralEntries(tailOffset: Long): Sequence<CentralEntry> {
    val end = (limit() - END_OF_CENTRAL_DIRECTORY_SIZE downTo 0)
        .firstOrNull { getInt(it) == END_OF_CENTRAL_DIRECTORY_SIGNATURE }
    // У zip64 в поле смещения стоит 0xFFFFFFFF: такое значение заведомо не попадает в хвост.
    val start = end?.let { unsignedInt(it + EOCD_DIRECTORY_OFFSET) - tailOffset }
    return if (end != null && start != null && start in 0..end) centralEntries(start.toInt(), end) else emptySequence()
}

private fun ByteBuffer.centralEntries(start: Int, end: Int): Sequence<CentralEntry> = sequence {
    var position = start
    while (position + CENTRAL_HEADER_SIZE <= end && getInt(position) == CENTRAL_HEADER_SIGNATURE) {
        val nameLength = unsignedShort(position + CENTRAL_NAME_LENGTH)
        val next = position + CENTRAL_HEADER_SIZE + nameLength +
            unsignedShort(position + CENTRAL_EXTRA_LENGTH) + unsignedShort(position + CENTRAL_COMMENT_LENGTH)
        if (next > end) break
        yield(
            CentralEntry(
                name = String(array(), position + CENTRAL_HEADER_SIZE, nameLength, Charsets.UTF_8),
                method = unsignedShort(position + CENTRAL_METHOD),
                compressedSize = unsignedInt(position + CENTRAL_COMPRESSED_SIZE),
                uncompressedSize = unsignedInt(position + CENTRAL_UNCOMPRESSED_SIZE),
                localHeaderOffset = unsignedInt(position + CENTRAL_LOCAL_HEADER_OFFSET),
            ),
        )
        position = next
    }
}

private fun ByteBuffer.readEntry(entry: CentralEntry, tailOffset: Long): ByteArray? {
    val dataStart = dataStart(localHeader = entry.localHeaderOffset - tailOffset)
    return if (dataStart == null || dataStart + entry.compressedSize > limit()) {
        null
    } else {
        val start = dataStart.toInt()
        val length = entry.compressedSize.toInt()
        when (entry.method) {
            METHOD_STORED -> array().copyOfRange(start, start + length)
            METHOD_DEFLATED -> inflate(array(), start, length, entry.uncompressedSize.toInt())
            else -> null
        }
    }
}

/** Позиция данных записи в хвосте; `null`, если её локальный заголовок в хвост не попал. */
private fun ByteBuffer.dataStart(localHeader: Long): Long? {
    val inTail = localHeader >= 0 && localHeader + LOCAL_HEADER_SIZE <= limit() &&
        getInt(localHeader.toInt()) == LOCAL_HEADER_SIGNATURE
    return if (inTail) {
        val position = localHeader.toInt()
        localHeader + LOCAL_HEADER_SIZE +
            unsignedShort(position + LOCAL_NAME_LENGTH) + unsignedShort(position + LOCAL_EXTRA_LENGTH)
    } else {
        null
    }
}

private fun inflate(source: ByteArray, start: Int, length: Int, uncompressedSize: Int): ByteArray? {
    // nowrap = true: в zip лежит «сырой» deflate без заголовка zlib.
    val inflater = Inflater(true)
    return try {
        inflater.setInput(source, start, length)
        val result = ByteArray(uncompressedSize)
        val inflated = inflater.inflate(result)
        result.takeIf { inflated == uncompressedSize }
    } catch (_: DataFormatException) {
        null
    } finally {
        inflater.end()
    }
}

private fun ByteBuffer.unsignedInt(index: Int): Long = getInt(index).toLong() and UNSIGNED_INT_MASK

private fun ByteBuffer.unsignedShort(index: Int): Int = getShort(index).toInt() and UNSIGNED_SHORT_MASK
