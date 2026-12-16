package com.mexxz.enhancer.core.billing

import androidx.compose.runtime.Immutable

enum class SubscriptionPlanId(
    val productId: String,
    val title: String,
    val subtitle: String,
    val badge: String?,
    val fallbackPrice: String,
    val isOneTime: Boolean = false
) {
    WEEKLY("mexxz_pro_weekly", "Weekly Pass", "Flexible short-term studio access", null, "₹149 / wk"),
    MONTHLY("mexxz_pro_monthly", "Monthly Pro", "Full 4K, LUTs, VFX & AI Super-Res", null, "₹399 / mo"),
    YEARLY("mexxz_pro_yearly", "Yearly Pro", "7-day free trial • Best creator plan", "SAVE 58%", "₹1,999 / yr"),
    LIFETIME("mexxz_pro_lifetime", "Lifetime Unlock", "One-time purchase, own forever", "FOREVER", "₹4,499", isOneTime = true)
}

@Immutable
data class BillingProductOffer(
    val plan: SubscriptionPlanId,
    val formattedPrice: String,
    val trialText: String? = null
)

@Immutable
data class EntitlementState(
    val isPro: Boolean = false,
    val activeProductId: String? = null,
    val purchaseToken: String? = null,
    val updatedAtMs: Long = 0L,
    val statusMessage: String = ""
)

interface ReceiptVerifier {
    suspend fun verifyPurchase(productId: String, purchaseToken: String): Boolean
}

class DefaultReceiptVerifier : ReceiptVerifier {
    override suspend fun verifyPurchase(productId: String, purchaseToken: String): Boolean {
        // Production hook for backend Google Play Developer API verification.
        return productId.isNotBlank() && purchaseToken.isNotBlank()
    }
}

interface EntitlementStore {
    fun load(): EntitlementState
    fun save(state: EntitlementState)
    fun clear()
}

class BillingEntitlementLogic(
    private val store: EntitlementStore,
    private val verifier: ReceiptVerifier = DefaultReceiptVerifier()
) {
    fun readState(): EntitlementState = store.load()

    suspend fun grantVerifiedPurchase(productId: String, purchaseToken: String): EntitlementState {
        val verified = verifier.verifyPurchase(productId, purchaseToken)
        if (!verified) {
            return store.load().copy(statusMessage = "Receipt verification failed")
        }
        val next = EntitlementState(
            isPro = true,
            activeProductId = productId,
            purchaseToken = purchaseToken,
            updatedAtMs = System.currentTimeMillis(),
            statusMessage = "Mexxz Pro Active ($productId)"
        )
        store.save(next)
        return next
    }

    fun revokeIfNoPurchasesFound(): EntitlementState {
        val cleared = EntitlementState(
            isPro = false,
            statusMessage = "No active Pro subscription found"
        )
        store.save(cleared)
        return cleared
    }
}
