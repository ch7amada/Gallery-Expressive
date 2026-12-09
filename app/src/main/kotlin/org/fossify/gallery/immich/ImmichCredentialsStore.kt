package org.fossify.gallery.immich

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ImmichCredentialsStore private constructor(context: Context) {

    private val lock = Any()
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<ImmichConnectionState> = _state.asStateFlow()

    fun currentAccount(): ImmichAccount? =
        (state.value as? ImmichConnectionState.Connected)?.account

    fun saveAccount(account: ImmichAccount) {
        synchronized(lock) {
            val encryptedToken = encryptToken(account.accessToken)
            prefs.edit()
                .putString(KEY_SERVER_URL, account.serverUrl)
                .putString(KEY_ACCESS_TOKEN, encryptedToken)
                .putString(KEY_USER_ID, account.userId)
                .putString(KEY_USER_EMAIL, account.userEmail)
                .putString(KEY_USER_NAME, account.userName)
                .apply()
            _state.value = ImmichConnectionState.Connected(account)
        }
    }

    fun clear() {
        synchronized(lock) {
            prefs.edit().clear().apply()
            _state.value = ImmichConnectionState.Disconnected
        }
    }

    private fun loadInitialState(): ImmichConnectionState {
        val serverUrl = prefs.getString(KEY_SERVER_URL, null)
        val encryptedToken = prefs.getString(KEY_ACCESS_TOKEN, null)
        if (serverUrl.isNullOrBlank() || encryptedToken.isNullOrBlank()) {
            return ImmichConnectionState.Disconnected
        }

        val token = decryptTokenOrNull(encryptedToken)
        if (token.isNullOrBlank()) {
            prefs.edit().clear().apply()
            return ImmichConnectionState.Disconnected
        }

        val account = ImmichAccount(
            serverUrl = serverUrl,
            accessToken = token,
            userId = prefs.getString(KEY_USER_ID, null).orEmpty(),
            userEmail = prefs.getString(KEY_USER_EMAIL, null).orEmpty(),
            userName = prefs.getString(KEY_USER_NAME, null).orEmpty(),
        )
        return ImmichConnectionState.Connected(account)
    }

    private fun encryptToken(plainToken: String): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainToken.toByteArray(Charsets.UTF_8))
        val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ciphertextBase64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivBase64$PAYLOAD_DELIMITER$ciphertextBase64"
    }

    private fun decryptTokenOrNull(payload: String): String? {
        val parts = payload.split(PAYLOAD_DELIMITER)
        if (parts.size != PAYLOAD_PARTS_COUNT) return null

        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val secretKey = if (iv.size == GCM_IV_LENGTH_BYTES && ciphertext.isNotEmpty()) {
                getExistingSecretKey()
            } else {
                null
            }
            secretKey?.let { key ->
                val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
                String(cipher.doFinal(ciphertext), Charsets.UTF_8)
            }
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IOException) {
            null
        } catch (_: ProviderException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IllegalStateException) {
            null
        }
    }

    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_SIZE_BITS)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val PREFS_NAME = "immich_account_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_NAME = "user_name"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "GalleryExpressiveImmichAuthKey"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AES_KEY_SIZE_BITS = 256
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val PAYLOAD_DELIMITER = ":"
        private const val PAYLOAD_PARTS_COUNT = 2

        @Volatile
        private var instance: ImmichCredentialsStore? = null

        fun getInstance(context: Context): ImmichCredentialsStore =
            instance ?: synchronized(this) {
                instance ?: ImmichCredentialsStore(context.applicationContext).also { instance = it }
            }
    }
}
