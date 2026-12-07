package com.clicklocal.vvn.android.owner

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Ciphertext and installation identity are excluded from backup and device transfer. */
class OwnerSessionStore(context: Context, namespace: String = "owner") {
    private val file = File(context.noBackupFilesDir, "$namespace-session-v1")
    private val alias = "${context.packageName}.$namespace.v1"
    data class Session(val token: String, val device: String, val pendingPayload: String = "")
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias,null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun read(preserveOnFailure: Boolean = false): Session? = try {
        if(!file.exists()) null else {
            val bytes=file.readBytes(); val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,bytes.copyOfRange(0,12)))
            val values=String(cipher.doFinal(bytes.copyOfRange(12,bytes.size)),Charsets.UTF_8).split('\n',limit=3)
            Session(values[0],values[1],values.getOrElse(2){""})
        }
    } catch (failure: Exception) {
        if (preserveOnFailure) throw failure
        file.delete()
        null
    }
    fun create(payload:String): Session {
        fun secret()=ByteArray(32).also { SecureRandom().nextBytes(it) }.joinToString(""){"%02x".format(it.toInt() and 255)}
        return Session(secret(),secret(),payload).also(::save)
    }
    fun save(session: Session) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key())
        val encoded=cipher.iv+cipher.doFinal("${session.token}\n${session.device}\n${session.pendingPayload}".toByteArray())
        val temporary=File(file.path+".tmp");temporary.writeBytes(encoded)
        check(temporary.renameTo(file)) { "No se pudo guardar el acceso de forma segura." }
    }
    fun clear() { file.delete() }
}
