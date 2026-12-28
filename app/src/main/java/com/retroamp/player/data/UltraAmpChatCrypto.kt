package com.retroamp.player.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ChatEcKeyPair(
    val publicKeyB64: String,
    val privateKeyB64: String
)

/**
 * End-to-End Encryption (E2EE) helper for Ultra-Amp Online Chat.
 * - Local secrets at rest: AndroidKeyStore AES-256-GCM wrapping.
 * - 1-on-1 DMs: ECDH (secp256r1 / P-256) + SHA-256 key derivation + AES-256-GCM with AAD.
 * - Private Rooms: PBKDF2-HMAC-SHA256 (65,536 iterations, cached) + AES-256-GCM with AAD.
 * Pure Android JCA — zero external dependencies.
 */
object UltraAmpChatCrypto {

    const val PREFIX_DM = "e2ee:dm1:"
    const val PREFIX_ROOM = "e2ee:rm1:"
    private const val KS_PREFIX = "ks1:"
    private const val KEYSTORE_ALIAS = "retroamp_chat_wrap_key_v1"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private val secureRandom = SecureRandom()

    private val dmKeyCache = ConcurrentHashMap<String, SecretKeySpec>()
    private val roomKeyCache = ConcurrentHashMap<String, SecretKeySpec>()

    fun isEncrypted(text: String): Boolean =
        text.startsWith(PREFIX_DM) || text.startsWith(PREFIX_ROOM)

    fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun getOrCreateKeystoreWrapKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            kg.init(spec)
            kg.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    /** Encrypts a sensitive preference value with AndroidKeyStore AES-256-GCM (retries once on transient keystore failure). */
    fun protectSecret(plaintext: String): String {
        if (plaintext.isBlank() || plaintext.startsWith(KS_PREFIX)) return plaintext
        repeat(2) {
            val key = getOrCreateKeystoreWrapKey() ?: return@repeat
            try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
                val combined = ByteArray(1 + iv.size + ct.size)
                combined[0] = iv.size.toByte()
                System.arraycopy(iv, 0, combined, 1, iv.size)
                System.arraycopy(ct, 0, combined, 1 + iv.size, ct.size)
                return KS_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
            } catch (t: Throwable) {
                Log.w("UltraAmpChatCrypto", "KeyStore wrap attempt failed: ${t.message}")
            }
        }
        Log.w("UltraAmpChatCrypto", "KeyStore unavailable; storing secret unwrapped for lazy re-wrap")
        return plaintext
    }

    /** Decrypts an AndroidKeyStore-wrapped secret (pass-through for legacy plaintext). */
    fun unprotectSecret(stored: String): String {
        if (stored.isBlank() || !stored.startsWith(KS_PREFIX)) return stored
        val key = getOrCreateKeystoreWrapKey() ?: return ""
        return try {
            val combined = Base64.decode(stored.removePrefix(KS_PREFIX), Base64.DEFAULT)
            if (combined.size < 2) return ""
            val ivLen = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivLen) return ""
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ct = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    fun ensureKeyPair(context: Context): ChatEcKeyPair {
        val existingPub = UltraAmpPrefs.getChatEcPublicKey(context)
        val existingPriv = UltraAmpPrefs.getChatEcPrivateKey(context)
        if (existingPub.isNotBlank() && existingPriv.isNotBlank()) {
            return ChatEcKeyPair(existingPub, existingPriv)
        }
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        val privB64 = Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP)
        UltraAmpPrefs.saveChatEcKeyPair(context, pubB64, privB64)
        return ChatEcKeyPair(pubB64, privB64)
    }

    /** Generates a 12-char (~60-bit entropy) room passphrase formatted as XXXX-XXXX-XXXX. */
    fun generateRoomPassphrase(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        fun chunk() = (1..4).map { alphabet[secureRandom.nextInt(alphabet.length)] }.joinToString("")
        return "${chunk()}-${chunk()}-${chunk()}"
    }

    private fun deriveDmAesKey(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String): SecretKeySpec {
        val cacheKey = sha256Hex("dm:$dmRoom:$peerPublicKeyB64:$privateKeyB64")
        dmKeyCache[cacheKey]?.let { return it }
        if (dmKeyCache.size > 64) dmKeyCache.clear()
        val kf = KeyFactory.getInstance("EC")
        val priv = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(privateKeyB64, Base64.DEFAULT)))
        val pub = kf.generatePublic(X509EncodedKeySpec(Base64.decode(peerPublicKeyB64, Base64.DEFAULT)))
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(priv)
        ka.doPhase(pub, true)
        val shared = ka.generateSecret()
        val digest = try {
            val md = MessageDigest.getInstance("SHA-256")
            md.update("retroamp-e2ee-dm-v1:".toByteArray(Charsets.UTF_8))
            md.update(shared)
            md.update(":".toByteArray(Charsets.UTF_8))
            md.update(dmRoom.toByteArray(Charsets.UTF_8))
            md.digest()
        } finally {
            shared.fill(0)
        }
        val derived = SecretKeySpec(digest, "AES")
        dmKeyCache[cacheKey] = derived
        return derived
    }

    private fun deriveRoomAesKey(roomCode: String, passphrase: String): SecretKeySpec {
        val normRoom = roomCode.trim().uppercase()
        val normPass = passphrase.trim()
        val cacheKey = sha256Hex("rm:$normRoom:$normPass")
        roomKeyCache[cacheKey]?.let { return it }
        if (roomKeyCache.size > 32) roomKeyCache.clear()
        val salt = "retroamp-e2ee-room-v1:$normRoom".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(normPass.toCharArray(), salt, 65536, 256)
        val keyBytes = try {
            val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            skf.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        val derived = SecretKeySpec(keyBytes, "AES")
        roomKeyCache[cacheKey] = derived
        return derived
    }

    private fun aesGcmEncrypt(key: SecretKeySpec, plaintext: String, aad: ByteArray?): String {
        val iv = ByteArray(GCM_IV_LEN)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ct, 0, combined, iv.size, ct.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun aesGcmDecrypt(key: SecretKeySpec, payloadB64: String, aad: ByteArray?): String {
        val combined = Base64.decode(payloadB64, Base64.DEFAULT)
        if (combined.size <= GCM_IV_LEN) throw IllegalArgumentException("Ciphertext too short")
        val iv = combined.copyOfRange(0, GCM_IV_LEN)
        val ct = combined.copyOfRange(GCM_IV_LEN, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun aesGcmDecryptWithFallback(key: SecretKeySpec, payloadB64: String, aad: ByteArray): String {
        return try {
            aesGcmDecrypt(key, payloadB64, aad)
        } catch (_: Exception) {
            // Backward compatibility with pre-v2.0.0 ciphertexts encrypted without AAD
            aesGcmDecrypt(key, payloadB64, null)
        }
    }

    fun encryptDm(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String, plaintext: String): String {
        val key = deriveDmAesKey(privateKeyB64, peerPublicKeyB64, dmRoom)
        val aad = "$PREFIX_DM$dmRoom".toByteArray(Charsets.UTF_8)
        return PREFIX_DM + aesGcmEncrypt(key, plaintext, aad)
    }

    fun decryptDm(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String, rawText: String): String {
        if (!rawText.startsWith(PREFIX_DM)) {
            return if (rawText.isBlank()) rawText else "[UNENCRYPTED] $rawText"
        }
        if (privateKeyB64.isBlank() || peerPublicKeyB64.isBlank()) {
            return "[Encrypted DM — waiting for peer key]"
        }
        return try {
            val key = deriveDmAesKey(privateKeyB64, peerPublicKeyB64, dmRoom)
            val aad = "$PREFIX_DM$dmRoom".toByteArray(Charsets.UTF_8)
            aesGcmDecryptWithFallback(key, rawText.removePrefix(PREFIX_DM), aad)
        } catch (_: Exception) {
            "[Encrypted DM — unable to decrypt]"
        }
    }

    fun encryptRoom(roomCode: String, passphrase: String, plaintext: String): String {
        val key = deriveRoomAesKey(roomCode, passphrase)
        val aad = "$PREFIX_ROOM${roomCode.trim().uppercase()}".toByteArray(Charsets.UTF_8)
        return PREFIX_ROOM + aesGcmEncrypt(key, plaintext, aad)
    }

    fun decryptRoom(roomCode: String, passphrase: String, rawText: String): String {
        if (!rawText.startsWith(PREFIX_ROOM)) return rawText
        if (passphrase.isBlank()) {
            return "[Encrypted room message — tap KEY to enter room passphrase]"
        }
        return try {
            val key = deriveRoomAesKey(roomCode, passphrase)
            val aad = "$PREFIX_ROOM${roomCode.trim().uppercase()}".toByteArray(Charsets.UTF_8)
            aesGcmDecryptWithFallback(key, rawText.removePrefix(PREFIX_ROOM), aad)
        } catch (_: Exception) {
            "[Encrypted message — wrong room KEY]"
        }
    }
}
