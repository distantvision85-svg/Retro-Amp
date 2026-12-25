package com.retroamp.player.data

import android.content.Context
import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ChatEcKeyPair(
    val publicKeyB64: String,
    val privateKeyB64: String
)

/**
 * End-to-End Encryption (E2EE) helper for Retro-Amp Online Chat.
 * - 1-on-1 DMs: ECDH (secp256r1 / P-256) + SHA-256 key derivation + AES-256-GCM.
 * - Private Rooms: PBKDF2-HMAC-SHA256 (65,536 iterations) + AES-256-GCM.
 * Pure Android JCA — zero external dependencies.
 */
object RetroAmpChatCrypto {

    const val PREFIX_DM = "e2ee:dm1:"
    const val PREFIX_ROOM = "e2ee:rm1:"
    private const val GCM_IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private val secureRandom = SecureRandom()

    fun isEncrypted(text: String): Boolean =
        text.startsWith(PREFIX_DM) || text.startsWith(PREFIX_ROOM)

    fun ensureKeyPair(context: Context): ChatEcKeyPair {
        val existingPub = RetroAmpPrefs.getChatEcPublicKey(context)
        val existingPriv = RetroAmpPrefs.getChatEcPrivateKey(context)
        if (existingPub.isNotBlank() && existingPriv.isNotBlank()) {
            return ChatEcKeyPair(existingPub, existingPriv)
        }
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val kp = kpg.generateKeyPair()
        val pubB64 = Base64.encodeToString(kp.public.encoded, Base64.NO_WRAP)
        val privB64 = Base64.encodeToString(kp.private.encoded, Base64.NO_WRAP)
        RetroAmpPrefs.saveChatEcKeyPair(context, pubB64, privB64)
        return ChatEcKeyPair(pubB64, privB64)
    }

    fun generateRoomPassphrase(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val p1 = (1..4).map { alphabet[secureRandom.nextInt(alphabet.length)] }.joinToString("")
        val p2 = (1..4).map { alphabet[secureRandom.nextInt(alphabet.length)] }.joinToString("")
        return "$p1-$p2"
    }

    private fun deriveDmAesKey(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String): SecretKeySpec {
        val kf = KeyFactory.getInstance("EC")
        val priv = kf.generatePrivate(PKCS8EncodedKeySpec(Base64.decode(privateKeyB64, Base64.DEFAULT)))
        val pub = kf.generatePublic(X509EncodedKeySpec(Base64.decode(peerPublicKeyB64, Base64.DEFAULT)))
        val ka = KeyAgreement.getInstance("ECDH")
        ka.init(priv)
        ka.doPhase(pub, true)
        val shared = ka.generateSecret()
        val md = MessageDigest.getInstance("SHA-256")
        md.update("retroamp-e2ee-dm-v1:".toByteArray(Charsets.UTF_8))
        md.update(shared)
        md.update(":".toByteArray(Charsets.UTF_8))
        md.update(dmRoom.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(md.digest(), "AES")
    }

    private fun deriveRoomAesKey(roomCode: String, passphrase: String): SecretKeySpec {
        val salt = "retroamp-e2ee-room-v1:${roomCode.uppercase()}".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(passphrase.trim().toCharArray(), salt, 65536, 256)
        val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = skf.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun aesGcmEncrypt(key: SecretKeySpec, plaintext: String): String {
        val iv = ByteArray(GCM_IV_LEN)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ct, 0, combined, iv.size, ct.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun aesGcmDecrypt(key: SecretKeySpec, payloadB64: String): String {
        val combined = Base64.decode(payloadB64, Base64.DEFAULT)
        if (combined.size <= GCM_IV_LEN) throw IllegalArgumentException("Ciphertext too short")
        val iv = combined.copyOfRange(0, GCM_IV_LEN)
        val ct = combined.copyOfRange(GCM_IV_LEN, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    fun encryptDm(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String, plaintext: String): String {
        val key = deriveDmAesKey(privateKeyB64, peerPublicKeyB64, dmRoom)
        return PREFIX_DM + aesGcmEncrypt(key, plaintext)
    }

    fun decryptDm(privateKeyB64: String, peerPublicKeyB64: String, dmRoom: String, rawText: String): String {
        if (!rawText.startsWith(PREFIX_DM)) return rawText
        if (privateKeyB64.isBlank() || peerPublicKeyB64.isBlank()) {
            return "[Encrypted DM — waiting for peer key]"
        }
        return try {
            val key = deriveDmAesKey(privateKeyB64, peerPublicKeyB64, dmRoom)
            aesGcmDecrypt(key, rawText.removePrefix(PREFIX_DM))
        } catch (_: Exception) {
            "[Encrypted DM — unable to decrypt]"
        }
    }

    fun encryptRoom(roomCode: String, passphrase: String, plaintext: String): String {
        val key = deriveRoomAesKey(roomCode, passphrase)
        return PREFIX_ROOM + aesGcmEncrypt(key, plaintext)
    }

    fun decryptRoom(roomCode: String, passphrase: String, rawText: String): String {
        if (!rawText.startsWith(PREFIX_ROOM)) return rawText
        if (passphrase.isBlank()) {
            return "[Encrypted room message — tap KEY to enter room passphrase]"
        }
        return try {
            val key = deriveRoomAesKey(roomCode, passphrase)
            aesGcmDecrypt(key, rawText.removePrefix(PREFIX_ROOM))
        } catch (_: Exception) {
            "[Encrypted message — wrong room KEY]"
        }
    }
}
