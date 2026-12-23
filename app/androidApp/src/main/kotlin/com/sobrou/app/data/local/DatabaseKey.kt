package com.sobrou.app.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object DatabaseKey {
    private const val PROVIDER = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    @Synchronized
    fun readOrCreate(
        context: Context,
        name: String,
    ): ByteArray {
        val alias = "sobrou.wrap.$name"
        val file = AtomicFile(File(context.noBackupFilesDir, "$name.key"))
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        if (file.baseFile.exists() || context.getDatabasePath(name).exists()) {
            // Não recriar a chave quando um banco existente estiver inacessível.
            val payload = file.readFully()
            val key = checkNotNull(store.getKey(alias, null) as? SecretKey)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, payload, 0, 12))
            return cipher.doFinal(payload, 12, payload.size - 12)
        }
        val key =
            KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
                .apply {
                    init(
                        KeyGenParameterSpec
                            .Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256)
                            .build(),
                    )
                }.generateKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        check(cipher.iv.size == 12)
        val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val password = Base64.encode(random, Base64.NO_WRAP)
        random.fill(0)
        val encrypted = cipher.iv + cipher.doFinal(password)
        val output = file.startWrite()
        try {
            output.write(encrypted)
            file.finishWrite(output)
        } catch (failure: Exception) {
            file.failWrite(output)
            throw failure
        }
        return password
    }
}
