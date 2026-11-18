package com.dextral.habits.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.dextral.habits.BuildConfig
import com.dextral.habits.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class Plan { MONTHLY, YEARLY, LIFETIME }

/**
 * Premium entitlement: one subscription product ([BuildConfig.IAP_SUB_ID]) with two base plans (monthly, yearly)
 * plus one lifetime in-app product ([BuildConfig.IAP_LIFETIME_ID]). [premium] is cached in SharedPreferences so the app
 * works offline, and is only revoked when Play positively reports that no purchase is active.
 */
class BillingManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("billing", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _premium = MutableStateFlow(prefs.getBoolean(KEY_PREMIUM, false))
    val premium: StateFlow<Boolean> = _premium.asStateFlow()

    private val _prices = MutableStateFlow<Map<Plan, String>>(emptyMap())
    /** Localised price per plan once product details are loaded. */
    val prices: StateFlow<Map<Plan, String>> = _prices.asStateFlow()

    private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = 4)
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private var subDetails: ProductDetails? = null
    private var lifetimeDetails: ProductDetails? = null

    private val client: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(PurchasesUpdatedListener { result, purchases -> onPurchasesUpdated(result, purchases) })
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (client.isReady) { refresh(); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
                else Log.w(TAG, "billing setup: ${result.responseCode} ${result.debugMessage}")
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun product(id: String, type: String) =
        QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(type).build()

    private fun basePlanOffer(plan: Plan): ProductDetails.SubscriptionOfferDetails? {
        val id = if (plan == Plan.MONTHLY) BuildConfig.IAP_MONTHLY_PLAN else BuildConfig.IAP_YEARLY_PLAN
        // Base plan without an offer has a null offerId; prefer that over intro offers.
        val all = subDetails?.subscriptionOfferDetails?.filter { it.basePlanId == id } ?: return null
        return all.firstOrNull { it.offerId == null } ?: all.firstOrNull()
    }

    private fun refresh() {
        scope.launch {
            val subs = client.queryProductDetails(
                QueryProductDetailsParams.newBuilder().setProductList(listOf(product(BuildConfig.IAP_SUB_ID, BillingClient.ProductType.SUBS))).build()
            )
            val inapp = client.queryProductDetails(
                QueryProductDetailsParams.newBuilder().setProductList(listOf(product(BuildConfig.IAP_LIFETIME_ID, BillingClient.ProductType.INAPP))).build()
            )
            subDetails = subs.productDetailsList?.firstOrNull()
            lifetimeDetails = inapp.productDetailsList?.firstOrNull()
            val prices = mutableMapOf<Plan, String>()
            basePlanOffer(Plan.MONTHLY)?.pricingPhases?.pricingPhaseList?.lastOrNull()?.let { prices[Plan.MONTHLY] = it.formattedPrice }
            basePlanOffer(Plan.YEARLY)?.pricingPhases?.pricingPhaseList?.lastOrNull()?.let { prices[Plan.YEARLY] = it.formattedPrice }
            lifetimeDetails?.oneTimePurchaseOfferDetails?.formattedPrice?.let { prices[Plan.LIFETIME] = it }
            _prices.value = prices

            val ownedSubs = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build())
            val ownedInapp = client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build())
            val okBoth = ownedSubs.billingResult.responseCode == BillingClient.BillingResponseCode.OK &&
                ownedInapp.billingResult.responseCode == BillingClient.BillingResponseCode.OK
            val active = (ownedSubs.purchasesList + ownedInapp.purchasesList).map { handle(it) }.any { it }
            if (active) setPremium(true) else if (okBoth) setPremium(false)
        }
    }

    fun purchase(activity: Activity, plan: Plan) {
        val params = when (plan) {
            Plan.LIFETIME -> lifetimeDetails?.let { d ->
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build())
            }
            else -> {
                val d = subDetails
                val offer = basePlanOffer(plan)
                if (d == null || offer == null) null
                else listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).setOfferToken(offer.offerToken).build())
            }
        }
        if (!client.isReady || params == null) {
            _messages.tryEmit(R.string.billing_unavailable)
            start()
            return
        }
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(params).build())
        if (result.responseCode != BillingClient.BillingResponseCode.OK) _messages.tryEmit(R.string.billing_unavailable)
    }

    /** "Restore purchases": simply re-queries Play. */
    fun restore() { _messages.tryEmit(R.string.billing_restoring); start() }

    private fun onPurchasesUpdated(result: BillingResult, purchases: List<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> if (purchases?.map { handle(it) }?.any { it } == true) setPremium(true)
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _messages.tryEmit(R.string.billing_failed)
        }
    }

    /** True if [purchase] grants premium (purchased state); acknowledges it if needed (required within 3 days). */
    private fun handle(purchase: Purchase): Boolean {
        if (BuildConfig.IAP_SUB_ID !in purchase.products && BuildConfig.IAP_LIFETIME_ID !in purchase.products) return false
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            _messages.tryEmit(R.string.billing_pending)
            return false
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return false
        if (!purchase.isAcknowledged) {
            scope.launch {
                client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
            }
        }
        return true
    }

    private fun setPremium(value: Boolean) {
        _premium.value = value
        prefs.edit().putBoolean(KEY_PREMIUM, value).apply()
    }

    private companion object {
        const val TAG = "BillingManager"
        const val KEY_PREMIUM = "premium"
    }
}
