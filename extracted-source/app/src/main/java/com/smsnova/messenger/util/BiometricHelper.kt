package com.smsnova.messenger.util


import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.smsnova.messenger.R

object BiometricHelper {
    private val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun isAvailable(context: Context): Boolean {
        val bm = BiometricManager.from(context)
        return bm.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun authenticate(activity: FragmentActivity, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val msg = when (errorCode) {
                    BiometricPrompt.ERROR_NO_BIOMETRICS, BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> "اثر انگشت/چهره ثبت نشده یا دستگاه پشتیبانی نمی‌کند"
                    BiometricPrompt.ERROR_HW_UNAVAILABLE, BiometricPrompt.ERROR_HW_NOT_PRESENT -> "سخت‌افزار بیومتریک در دسترس نیست"
                    BiometricPrompt.ERROR_LOCKOUT -> "تلاش‌های زیاد؛ کمی بعد دوباره تلاش کنید"
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> "قفل بیومتریک دائمی؛ رمز دستگاه را وارد کنید"
                    BiometricPrompt.ERROR_CANCELED, BiometricPrompt.ERROR_USER_CANCELED -> "لغو شد"
                    else -> errString.toString()
                }
                onError(msg)
            }
            override fun onAuthenticationFailed() {
                onError(activity.getString(R.string.authentication_failed))
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.biometric_title))
            .setSubtitle(activity.getString(R.string.biometric_subtitle))
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}