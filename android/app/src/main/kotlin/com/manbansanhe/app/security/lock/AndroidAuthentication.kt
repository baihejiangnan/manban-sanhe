package com.manbansanhe.app.security.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.*
import java.lang.ref.WeakReference
import java.security.MessageDigest
import javax.crypto.Cipher
import kotlin.coroutines.resume

interface LockAuthentication {
    fun bind(host: FragmentActivity)
    suspend fun enroll(): Pair<ByteArray, ByteArray>
    suspend fun biometric(record: LockRecord): Boolean
    suspend fun deviceCredential(): Boolean
}

class AndroidAuthentication(private val vault: AndroidLockVault) : LockAuthentication {
    private var activity = WeakReference<FragmentActivity>(null)
    override fun bind(host: FragmentActivity) { activity = WeakReference(host) }

    private suspend fun prompt(cipher: Cipher?): Boolean = withContext(Dispatchers.Main.immediate) {
        val host = checkNotNull(activity.get()) { "认证窗口不可用" }
        if (cipher == null && Build.VERSION.SDK_INT < 30) {
            return@withContext suspendCancellableCoroutine { cont ->
                val fragment = CredentialFragment()
                fragment.result = { if (cont.isActive) cont.resume(it) }
                host.supportFragmentManager.beginTransaction().add(fragment, null).commitNow()
                fragment.request()
            }
        }
        suspendCancellableCoroutine { cont ->
            val main = ContextCompat.getMainExecutor(host)
            val dialog = BiometricPrompt(host, main, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (cont.isActive) cont.resume(false)
                }
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val valid = if (cipher == null)
                        result.authenticationType == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_DEVICE_CREDENTIAL
                    else result.cryptoObject?.cipher === cipher
                    if (cont.isActive) cont.resume(valid)
                }
            })
            cont.invokeOnCancellation { main.execute { dialog.cancelAuthentication() } }
            val builder = BiometricPrompt.PromptInfo.Builder()
            if (cipher == null) {
                dialog.authenticate(builder.setTitle("验证设备凭据并重置应用锁")
                    .setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL).build())
            } else {
                val info = builder.setTitle("验证应用锁").setNegativeButtonText("取消")
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG).build()
                dialog.authenticate(info, BiometricPrompt.CryptoObject(cipher))
            }
        }
    }

    override suspend fun enroll(): Pair<ByteArray, ByteArray> {
        val cipher = vault.enrollCipher()
        check(prompt(cipher)) { "未完成生物验证" }
        return cipher.iv to cipher.doFinal(bioCheck)
    }

    override suspend fun biometric(record: LockRecord): Boolean {
        val cipher = vault.unlockCipher(checkNotNull(record.bioIv))
        return prompt(cipher) && MessageDigest.isEqual(cipher.doFinal(record.bioCiphertext), bioCheck)
    }

    override suspend fun deviceCredential() = prompt(null)
}

@Suppress("DEPRECATION")
class CredentialFragment : Fragment() {
    internal var result: ((Boolean) -> Unit)? = null

    internal fun request() {
        val manager = requireContext().getSystemService(KeyguardManager::class.java)
        val intent = manager.createConfirmDeviceCredentialIntent("重置应用锁", "验证设备凭据后才能重置")
        if (intent == null) finish(false) else startActivityForResult(intent, 7)
    }

    @Deprecated("Legacy device credential callback for API 26–29")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        finish(requestCode == 7 && resultCode == Activity.RESULT_OK)
    }

    private fun finish(ok: Boolean) {
        result?.invoke(ok)
        result = null
        parentFragmentManager.beginTransaction().remove(this).commitAllowingStateLoss()
    }
}
