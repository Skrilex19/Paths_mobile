package io.github.skrilex19.paths.network

import android.content.Context
import android.text.SpannedString
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject
import android.util.Base64

class TokenManager (context: Context){

    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val sharedPreferences = EncryptedSharedPreferences.create(
        context,
        "secret_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun saveToken(token: String) {
        sharedPreferences.edit().putString("jwt_token", token).apply()
    }

    fun getToken(): String? {
        return sharedPreferences.getString("jwt_token",null)
    }

    fun clearToken() {
        sharedPreferences.edit().remove("jwt_token").apply()
    }
    fun isTokenValid() : Boolean{
        val token = getToken() ?: return false
        return try {
            val parts = token.split(".")
            if (parts.size != 3) return false
            val payloadJson = String(Base64.decode(parts[1], Base64.URL_SAFE))
            val expSeconds = JSONObject(payloadJson).getLong("exp")
            expSeconds * 1000L > System.currentTimeMillis()
        } catch (e: Exception){
            false
        }
    }
}