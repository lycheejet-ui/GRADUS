package com.gradus.app.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class CredentialStoreException(message: String) : Exception(message)

/** Stores ciphertext in noBackupFilesDir. The AES key stays inside Android Keystore. */
class CredentialStore(context: Context) {
    private val applicationContext = context.applicationContext
    private val encryptedFile = AtomicFile(File(applicationContext.noBackupFilesDir, "gradus-ai-credential.bin"))
    private val alias = applicationContext.packageName + ".ai.credentials.v1"
    private val associatedData = alias.toByteArray(Charsets.UTF_8)

    @Synchronized
    fun hasCredential(): Boolean = encryptedFile.baseFile.exists()

    @Synchronized
    fun save(apiKey: String) {
        val value = apiKey.trim()
        require(value.isNotEmpty() && value.length <= 8_192 && !value.contains('\n') && !value.contains('\r')) { "API Key 格式无效。" }
        val clear = value.toByteArray(Charsets.UTF_8)
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            cipher.updateAAD(associatedData)
            val encrypted = cipher.doFinal(clear)
            val payload = ByteArrayOutputStream().use { bytes ->
                DataOutputStream(bytes).use { output ->
                    output.writeInt(FORMAT_VERSION)
                    output.writeInt(cipher.iv.size)
                    output.write(cipher.iv)
                    output.write(encrypted)
                }
                bytes.toByteArray()
            }
            val output = encryptedFile.startWrite()
            try {
                output.write(payload)
                encryptedFile.finishWrite(output)
            } catch (error: Exception) {
                encryptedFile.failWrite(output)
                throw error
            }
        } catch (_: Exception) {
            throw CredentialStoreException("API Key 安全保存失败，请重试。")
        } finally {
            clear.fill(0)
        }
    }

    @Synchronized
    fun read(): String? {
        if (!hasCredential()) return null
        try {
            val payload = encryptedFile.openRead().use { input ->
                val bytes = input.readBytes()
                require(bytes.size <= 16_384)
                bytes
            }
            val input = DataInputStream(ByteArrayInputStream(payload))
            require(input.readInt() == FORMAT_VERSION)
            val ivLength = input.readInt()
            require(ivLength in 12..32)
            val iv = ByteArray(ivLength).also(input::readFully)
            val encrypted = input.readBytes()
            val key = (keyStore().getKey(alias, null) as? SecretKey)
                ?: throw IllegalStateException("Key unavailable")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD(associatedData)
            val clear = cipher.doFinal(encrypted)
            return try { String(clear, Charsets.UTF_8) } finally { clear.fill(0) }
        } catch (_: Exception) {
            throw CredentialStoreException("无法读取保存的 API Key，请重新输入并保存。")
        }
    }

    @Synchronized
    fun clear() {
        encryptedFile.delete()
        runCatching { keyStore().deleteEntry(alias) }
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun getOrCreateKey(): SecretKey {
        (keyStore().getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build())
        }.generateKey()
    }

    private companion object { const val FORMAT_VERSION = 1 }
}
