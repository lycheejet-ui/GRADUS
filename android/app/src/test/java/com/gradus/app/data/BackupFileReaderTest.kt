package com.gradus.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

class BackupFileReaderTest {
    @Test
    fun utf8DocumentIsReadWithoutLosingChineseCharacters() {
        val content = "{\"备注\":\"训练备份 💪\"}"
        assertEquals(content, readTrainingBackup(ByteArrayInputStream(content.toByteArray(Charsets.UTF_8))))
    }

    @Test
    fun oversizedStreamStopsBeforeReadingEntireDocument() {
        var readCount = 0
        val input = object : InputStream() {
            override fun read(): Int { readCount++; return 32 }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                buffer.fill(32, offset, offset + length)
                readCount += length
                return length
            }
        }
        assertTrue(runCatching { readTrainingBackup(input) }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(readCount <= TrainingBackupParser.MAX_BYTES + 8 * 1024)
    }

    @Test
    fun malformedUtf8IsRejectedInsteadOfCorruptingRestoredText() {
        val error = runCatching { readTrainingBackup(ByteArrayInputStream(byteArrayOf(0xC3.toByte(), 0x28))) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error!!.message!!.contains("UTF-8"))
    }
}
