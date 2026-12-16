package com.mexxz.enhancer.core.billing

import android.app.Activity
import android.content.Context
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
import com.mexxz.enhancer.app.DiagnosticsExporter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val entitlementRepo: EntitlementRepository
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val productDetailsMap = HashMap<String, ProductDetails>()

    private val _offers = MutableStateFlow(
        SubscriptionPlanId.entries.map {
            BillingProductOffer(
                plan = it,
                formattedPrice = it.fallbackPrice,
                trialText = if (it == SubscriptionPlanId.YEARLY) "7-day free trial" else null
            )
        }
    )
    val offers: StateFlow<List<BillingProductOffer>> = _offers.asStateFlow()

    val entitlement: StateFlow<EntitlementState> = entitlementRepo.entitlement

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun connectAndQuery() {
        if (billingClient.isReady) {
            queryCatalogAndRestore()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryCatalogAndRestore()
                } else {
                    DiagnosticsExporter.log("billing", "Setup non-OK: ${result.debugMessage}")
                }
            }

            override fun onBillingServiceDisconnected() {
                DiagnosticsExporter.log("billing", "Billing service disconnected")
            }
        })
    }

    private fun queryCatalogAndRestore() {
        val subsProducts = SubscriptionPlanId.entries
            .filter { !it.isOneTime }
            .map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it.productId)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            }
        val inAppProducts = SubscriptionPlanId.entries
            .filter { it.isOneTime }
            .map {
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(it.productId)
                    .setProductType(BillingClient.ProductType.INAPP)
                    .build()
            }

        if (subsProducts.isNotEmpty()) {
            val params = QueryProductDetailsParams.newBuilder().setProductList(subsProducts).build()
            billingClient.queryProductDetailsAsync(params) { result, list ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    handleProductDetails(list)
                }
            }
        }
        if (inAppProducts.isNotEmpty()) {
            val params = QueryProductDetailsParams.newBuilder().setProductList(inAppProducts).build()
            billingClient.queryProductDetailsAsync(params) { result, list ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    handleProductDetails(list)
                }
            }
        }
        restorePurchases(silent = true)
    }

    private fun handleProductDetails(details: List<ProductDetails>) {
        details.forEach { d -> productDetailsMap[d.productId] = d }
        _offers.value = SubscriptionPlanId.entries.map { plan ->
            val d = productDetailsMap[plan.productId]
            val price = when {
                d == null -> plan.fallbackPrice
                plan.isOneTime -> d.oneTimePurchaseOfferDetails?.formattedPrice ?: plan.fallbackPrice
                else -> d.subscriptionOfferDetails
                    ?.firstOrNull()
                    ?.pricingPhases
                    ?.pricingPhaseList
                    ?.lastOrNull()
                    ?.formattedPrice ?: plan.fallbackPrice
            }
            BillingProductOffer(
                plan = plan,
                formattedPrice = price,
                trialText = if (plan == SubscriptionPlanId.YEARLY) "7-day free trial" else null
            )
        }
    }

    fun launchPurchase(activity: Activity, plan: SubscriptionPlanId) {
        if (!billingClient.isReady) {
            entitlementRepo.setStatus("Play Billing unavailable (connect Play Store to subscribe)")
            connectAndQuery()
            return
        }
        val details = productDetailsMap[plan.productId]
        if (details == null) {
            entitlementRepo.setStatus("Plan ${plan.productId} requires Play Console configuration")
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .apply {
                if (!plan.isOneTime) {
                    val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                    if (!offerToken.isNullOrEmpty()) setOfferToken(offerToken)
                }
            }
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()
        billingClient.launchBillingFlow(activity, flowParams)
    }

    fun restorePurchases(silent: Boolean = false) {
        if (!billingClient.isReady) {
            if (!silent) entitlementRepo.setStatus("Billing service unavailable")
            return
        }
        var foundActive = false
        val subsParams = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        billingClient.queryPurchasesAsync(subsParams) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach {
                    foundActive = true
                    processPurchase(it)
                }
            }
            val inAppParams = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            billingClient.queryPurchasesAsync(inAppParams) { r2, p2 ->
                if (r2.responseCode == BillingClient.BillingResponseCode.OK) {
                    p2.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach {
                        foundActive = true
                        processPurchase(it)
                    }
                }
                if (!foundActive && !silent) {
                    entitlementRepo.onPurchasesCleared()
                }
            }
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            purchases.forEach { processPurchase(it) }
        } else if (result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
            entitlementRepo.setStatus("Purchase cancelled")
        } else {
            entitlementRepo.setStatus("Billing error: ${result.debugMessage}")
        }
    }

    private fun processPurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        val productId = purchase.products.firstOrNull() ?: return
        if (!purchase.isAcknowledged) {
            val ack = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ack) { res ->
                DiagnosticsExporter.log("billing", "Ack ${productId}: ${res.responseCode}")
            }
        }
        scope.launch {
            entitlementRepo.onVerifiedPurchase(productId, purchase.purchaseToken)
        }
    }
}
