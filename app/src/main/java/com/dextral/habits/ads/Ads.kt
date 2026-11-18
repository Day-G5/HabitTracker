package com.dextral.habits.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.dextral.habits.BuildConfig
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Consent (UMP) and AdMob initialisation. Banner only: this app never shows interstitials.
 * Debug builds use Google's test ad units (see app/build.gradle.kts).
 */
class AdsManager(context: Context, private val premium: () -> Boolean) {
    private val appContext = context.applicationContext
    private val initStarted = AtomicBoolean(false)
    private val consentInfo: ConsentInformation = UserMessagingPlatform.getConsentInformation(appContext)

    private val _ready = MutableStateFlow(false)
    /** True once consent allows ad requests and MobileAds is initialised. */
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    /** Call from MainActivity.onCreate. Premium users never see the consent form because they see no ads. */
    fun start(activity: Activity) {
        if (premium()) return
        consentInfo.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "consent form: ${error.message}")
                    onConsentResolved()
                }
            },
            { error ->
                Log.w(TAG, "consent update: ${error.message}")
                onConsentResolved()
            },
        )
        onConsentResolved() // consent gathered in an earlier session allows immediate init
    }

    private fun onConsentResolved() {
        _privacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (consentInfo.canRequestAds()) initialize()
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "privacy options: ${error.message}")
            onConsentResolved()
        }
    }

    private fun initialize() {
        if (!initStarted.compareAndSet(false, true)) return
        Thread { MobileAds.initialize(appContext) { _ready.value = true } }.start()
    }

    private companion object { const val TAG = "AdsManager" }
}

/** Adaptive banner. Callers decide whether to show it (ads ready and not premium). */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value.toInt()
        val adView = remember(widthDp) {
            AdView(context).apply {
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
                adUnitId = BuildConfig.AD_BANNER_ID
                loadAd(AdRequest.Builder().build())
            }
        }
        DisposableEffect(adView) { onDispose { adView.destroy() } }
        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
    }
}
