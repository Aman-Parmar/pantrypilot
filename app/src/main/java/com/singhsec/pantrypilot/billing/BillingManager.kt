package com.singhsec.pantrypilot.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Play Billing 8. Products (create in Play Console, see docs/play/BILLING.md):
 *  - pantrypilot_pro_monthly  (subscription, $3.99/mo)
 *  - pantrypilot_pro_annual   (subscription, $19.99/yr, 7-day free trial offer)
 *  - pantrypilot_pro_lifetime (one-time, $39.99)
 * Entitlement is re-queried on every connect, which covers grace period /
 * account hold transitions reported by Play. Existing data is never locked:
 * losing Pro only stops creating beyond free limits.
 */
object Products {
    const val MONTHLY = "pantrypilot_pro_monthly"
    const val ANNUAL = "pantrypilot_pro_annual"
    const val LIFETIME = "pantrypilot_pro_lifetime"
    val SUBS = listOf(MONTHLY, ANNUAL)
}

/** Entitlement rule: a PURCHASED subscription or lifetime product grants
 * Pro; pending payments and other products do not. */
internal fun grantsPro(productIds: List<String>, purchased: Boolean): Boolean =
    purchased && productIds.any { it in Products.SUBS || it == Products.LIFETIME }

data class OfferInfo(val productId: String, val title: String, val formattedPrice: String,
                     val offerToken: String?, val isSubscription: Boolean,
                     val hasFreeTrial: Boolean = false)

class BillingManager(context: Context) : PurchasesUpdatedListener {
    private val appContext = context.applicationContext
    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro
    /**
     * Null until Play answers a purchases query successfully; then the true
     * entitlement. Lets the caller refresh its offline cache in BOTH directions
     * (a lapsed/refunded subscription must stop counting as Pro), while a
     * Play-unavailable device keeps the last known cache.
     */
    private val _entitlementKnown = MutableStateFlow<Boolean?>(null)
    val entitlementKnown: StateFlow<Boolean?> = _entitlementKnown
    private val _offers = MutableStateFlow<List<OfferInfo>>(emptyList())
    val offers: StateFlow<List<OfferInfo>> = _offers
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val client: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build())
        .build()

    fun start() {
        if (client.isReady) { refresh(); return }
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh()
            }
            override fun onBillingServiceDisconnected() { /* reconnect on next start() */ }
        })
    }

    fun refresh() {
        queryPurchases()
        queryOffers()
    }

    private fun queryPurchases() {
        val subs = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        val inapp = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(subs) { subsResult, subPurchases ->
            client.queryPurchasesAsync(inapp) { inappResult, inappPurchases ->
                val all = subPurchases + inappPurchases
                all.forEach { handlePurchase(it) }
                val pro = all.any {
                    grantsPro(it.products, it.purchaseState == Purchase.PurchaseState.PURCHASED)
                }
                _isPro.value = pro
                if (subsResult.responseCode == BillingClient.BillingResponseCode.OK &&
                    inappResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _entitlementKnown.value = pro
                }
            }
        }
    }

    private fun queryOffers() {
        val subParams = QueryProductDetailsParams.newBuilder().setProductList(
            Products.SUBS.map { QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it).setProductType(BillingClient.ProductType.SUBS).build() }
        ).build()
        val inappParams = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder()
                .setProductId(Products.LIFETIME).setProductType(BillingClient.ProductType.INAPP).build())
        ).build()
        val found = mutableListOf<OfferInfo>()
        client.queryProductDetailsAsync(subParams) { _, result ->
            result.productDetailsList.forEach { d ->
                val offer = preferredOffer(d)
                val phases = offer?.pricingPhases?.pricingPhaseList.orEmpty()
                val price = phases.lastOrNull()?.formattedPrice ?: ""
                val trial = phases.any { it.priceAmountMicros == 0L }
                found += OfferInfo(d.productId, d.title, price, offer?.offerToken, true, trial)
            }
            client.queryProductDetailsAsync(inappParams) { _, inappResult ->
                inappResult.productDetailsList.forEach { d ->
                    found += OfferInfo(d.productId, d.title,
                        d.oneTimePurchaseOfferDetails?.formattedPrice ?: "", null, false)
                }
                _offers.value = found.sortedBy { it.productId }
            }
        }
    }

    fun launchPurchase(activity: Activity, offer: OfferInfo) {
        val type = if (offer.isSubscription) BillingClient.ProductType.SUBS else BillingClient.ProductType.INAPP
        val params = QueryProductDetailsParams.newBuilder().setProductList(
            listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(offer.productId).setProductType(type).build())
        ).build()
        client.queryProductDetailsAsync(params) { _, result ->
            val d = result.productDetailsList.firstOrNull() ?: run { _message.value = "Product not available yet."; return@queryProductDetailsAsync }
            val builder = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
            // Use the token from the fresh product details (trial offer preferred),
            // falling back to the token captured when offers were listed.
            val token = preferredOffer(d)?.offerToken ?: offer.offerToken
            token?.let { builder.setOfferToken(it) }
            val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(builder.build())).build()
            val result = client.launchBillingFlow(activity, flow)
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _message.value = "Google Play could not start checkout (${result.responseCode})."
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> { purchases?.forEach { handlePurchase(it) }; queryPurchases() }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _message.value = "Purchase could not be completed (${result.responseCode})."
        }
    }

    /** The offer with a free-trial phase if one exists, else the first offer. */
    private fun preferredOffer(d: ProductDetails): ProductDetails.SubscriptionOfferDetails? =
        d.subscriptionOfferDetails?.firstOrNull { offer ->
            offer.pricingPhases.pricingPhaseList.any { it.priceAmountMicros == 0L }
        } ?: d.subscriptionOfferDetails?.firstOrNull()

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        if (!grantsPro(purchase.products, purchased = true)) return
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            client.acknowledgePurchase(params) { }
        }
    }

    fun clearMessage() { _message.value = null }
}
