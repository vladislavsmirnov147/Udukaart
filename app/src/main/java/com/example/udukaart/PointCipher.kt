package com.example.udukaart

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val POINTS_KEY_ALIAS = "udukaart.points"

class AesSecretCipher(
    private val key: SecretKey
) : SecretCipher {

    override fun encryptToBase64(
        plain: String
    ): String {
        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

        cipher.init(Cipher.ENCRYPT_MODE, key)

        val blob = packBlob(
            cipher.iv,
            cipher.doFinal(plain.toByteArray())
        )

        return Base64.encodeToString(
            blob,
            Base64.NO_WRAP
        )
    }

    override fun decryptFromBase64(
        stored: String
    ): String {
        val parts = unpackBlob(
            Base64.decode(stored, Base64.NO_WRAP)
        )

        val cipher = Cipher.getInstance(
            "AES/GCM/NoPadding"
        )

        cipher.init(
            Cipher.DECRYPT_MODE,
            key,
            GCMParameterSpec(
                GCM_TAG_BITS,
                parts.iv
            )
        )

        return String(
            cipher.doFinal(parts.payload)
        )
    }
}

fun pointsKey(): SecretKey {
    val store = KeyStore.getInstance(
        "AndroidKeyStore"
    ).apply {
        load(null)
    }

    (store.getKey(
        POINTS_KEY_ALIAS,
        null
    ) as? SecretKey)?.let {
        return it
    }

    val spec = KeyGenParameterSpec.Builder(
        POINTS_KEY_ALIAS,
        KeyProperties.PURPOSE_ENCRYPT or
                KeyProperties.PURPOSE_DECRYPT
    )
        .setBlockModes(
            KeyProperties.BLOCK_MODE_GCM
        )
        .setEncryptionPaddings(
            KeyProperties.ENCRYPTION_PADDING_NONE
        )
        .build()

    return KeyGenerator.getInstance(
        KeyProperties.KEY_ALGORITHM_AES,
        "AndroidKeyStore"
    )
        .apply {
            init(spec)
        }
        .generateKey()
}