package com.gradus.app.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Read local/cloud documents without trusting the provider's optional size metadata. */
fun readTrainingBackup(input: InputStream): String {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(bytes.size() + count <= TrainingBackupParser.MAX_BYTES) { "备份文件超过 10 MB，请选择较小的备份。" }
        bytes.write(buffer, 0, count)
    }
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
    } catch (_: java.nio.charset.CharacterCodingException) {
        throw IllegalArgumentException("备份文件需要使用 UTF-8 编码，请选择 Android 版导出的 JSON 文件。")
    }
}
