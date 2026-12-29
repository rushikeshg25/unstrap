package org.openstrap.app.export

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal interface StravaStore {
    fun load(): JSONObject
    fun save(data: JSONObject)
    fun clear()
}

/** This store is outside both app backups and Android restore. All callers run under the link mutex on IO. */
internal class StravaVault(context: Context) : StravaStore {
    private val file = AtomicFile(context.noBackupFilesDir.resolve("strava.bin"))

    private fun key(create: Boolean): SecretKey {
        val existing = ring().getKey(ALIAS, null) as? SecretKey
        if (existing != null) return existing
        check(create)
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    override fun load(): JSONObject {
        if (!file.baseFile.exists()) return JSONObject()
        val bytes = file.readFully()
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(TAG_BITS, bytes, 0, IV_BYTES))
        return JSONObject(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString())
    }

    override fun save(data: JSONObject) {
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key(true))
        check(cipher.iv.size == IV_BYTES)
        val body = cipher.doFinal(data.toString().encodeToByteArray())
        val output = file.startWrite()
        try {
            output.write(cipher.iv)
            output.write(body)
            file.finishWrite(output)
        } catch (error: java.io.IOException) {
            file.failWrite(output)
            throw error
        }
        check(file.readFully().contentEquals(cipher.iv + body))
    }

    override fun clear() {
        file.delete()
        check(!file.baseFile.exists())
        ring().deleteEntry(ALIAS)
    }

    private fun ring() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "unstrap-strava-v1"
        const val MODE = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val IV_BYTES = 12
    }
}
