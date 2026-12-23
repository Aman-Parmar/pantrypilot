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

data class OfferInfo(val productId: String, val title: String, val formattedPrice: String,
                     val offerToken: String?, val isSubscription: Boolean)

class BillingManager(context: Context) : PurchasesUpdatedListener {
    private val appContext = context.applicationContext
    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro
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
        client.queryPurchasesAsync(subs) { _, subPurchases ->
            client.queryPurchasesAsync(inapp) { _, inappPurchases ->
                val all = subPurchases + inappPurchases
                all.forEach { handlePurchase(it) }
                _isPro.value = all.any {
                    it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                        it.products.any { p -> p in Products.SUBS || p == Products.LIFETIME }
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
                val offer = d.subscriptionOfferDetails?.firstOrNull()
                val price = offer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice ?: ""
                found += OfferInfo(d.productId, d.title, price, offer?.offerToken, true)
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
            offer.offerToken?.let { builder.setOfferToken(it) }
            val flow = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(builder.build())).build()
            client.launchBillingFlow(activity, flow)
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> { purchases?.forEach { handlePurchase(it) }; queryPurchases() }
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _message.value = "Purchase could not be completed (${result.responseCode})."
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
            client.acknowledgePurchase(params) { }
        }
    }

    fun clearMessage() { _message.value = null }
}
