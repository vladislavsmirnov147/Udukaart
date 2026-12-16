package com.example.udukaart

import androidx.room.TypeConverter

interface SecretCipher {
    fun encryptToBase64(plain: String): String
    fun decryptFromBase64(stored: String): String
}

data class SecretText(
    val value: String
)

class SecretConverters(
    private val cipher: SecretCipher
) {
    @TypeConverter
    fun encrypt(value: SecretText): String {
        return cipher.encryptToBase64(value.value)
    }

    @TypeConverter
    fun decrypt(value: String): SecretText {
        return SecretText(
            cipher.decryptFromBase64(value)
        )
    }
}