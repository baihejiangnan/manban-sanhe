package com.manbansanhe.app.security.lock

import com.manbansanhe.app.contract.LockMethod
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.abs

private const val KDF = "PBKDF2WithHmacSHA256"
private const val ROUNDS = 600_000
private val random = SecureRandom()

@Serializable
data class Verifier(val kdf: String, val iterations: Int, val salt: ByteArray, val hash: ByteArray) {
    init {
        require(kdf == KDF && iterations == ROUNDS && salt.size == 16 && hash.size == 32)
    }

    fun matches(secret: CharArray): Boolean {
        val test = derive(secret, salt)
        return try { MessageDigest.isEqual(test, hash) } finally { test.fill(0) }
    }

    companion object {
        fun create(secret: CharArray): Verifier {
            val salt = ByteArray(16).also(random::nextBytes)
            return Verifier(KDF, ROUNDS, salt, derive(secret, salt))
        }

        private fun derive(secret: CharArray, salt: ByteArray): ByteArray {
            val spec = PBEKeySpec(secret, salt, ROUNDS, 256)
            return try { SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded }
            finally { spec.clearPassword() }
        }
    }
}

internal val bioCheck get() = "manban.lock.bio.v1".toByteArray()

@Serializable
data class LockRecord(
    val enabled: Boolean, val method: LockMethod?, val primary: Verifier?, val duress: Verifier?,
    val biometric: Boolean, val bioIv: ByteArray?, val bioCiphertext: ByteArray?,
    val failures: Int, val retryAtMs: Long
) {
    init {
        require(enabled == (method != null) && enabled == (primary != null))
        require(enabled || (duress == null && !biometric && failures == 0))
        require(failures >= 0 && retryAtMs >= 0 && (failures >= 5) == (retryAtMs > 0))
        require(duress == null || !duress.salt.contentEquals(primary!!.salt))
        if (biometric) require(bioIv?.size == 12 && bioCiphertext?.size == bioCheck.size + 16)
        else require(bioIv == null && bioCiphertext == null)
    }

    companion object {
        val disabled = LockRecord(false, null, null, null, false, null, null, 0, 0)
    }
}

interface LockVault {
    /** Only a verified first installation may create a disabled envelope here. */
    fun read(): LockRecord
    fun save(record: LockRecord)
    fun reset()
}

internal fun normalize(method: LockMethod, secret: CharArray): CharArray? {
    if (method == LockMethod.PIN)
        return if (secret.size in 4..8 && secret.all { it in '0'..'9' }) secret.copyOf() else null
    if (secret.size !in 2..9) return null
    val points = CharArray(9)
    var count = 0
    try {
        for (point in secret) {
            if (point !in '0'..'8' || point in points) return null
            if (count > 0) {
                val a = points[count - 1] - '0'
                val b = point - '0'
                val dx = abs(a % 3 - b % 3)
                val dy = abs(a / 3 - b / 3)
                if (dx % 2 == 0 && dy % 2 == 0) {
                    val mid = '0' + (a + b) / 2
                    if (mid !in points) points[count++] = mid
                }
            }
            points[count++] = point
        }
        return if (count >= 4) points.copyOf(count) else null
    } finally { points.fill('\u0000') }
}
