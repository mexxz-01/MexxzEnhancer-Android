package com.mexxz.enhancer.core.billing

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedEntitlementStore @Inject constructor(
    @ApplicationContext private val context: Context
) : EntitlementStore {

    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "mexxz_entitlement_secure",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("mexxz_entitlement_fallback", Context.MODE_PRIVATE)
        }
    }

    override fun load(): EntitlementState {
        return EntitlementState(
            isPro = prefs.getBoolean("is_pro", false),
            activeProductId = prefs.getString("active_product", null),
            purchaseToken = prefs.getString("purchase_token", null),
            updatedAtMs = prefs.getLong("updated_at", 0L),
            statusMessage = prefs.getString("status_msg", "") ?: ""
        )
    }

    override fun save(state: EntitlementState) {
        prefs.edit()
            .putBoolean("is_pro", state.isPro)
            .putString("active_product", state.activeProductId)
            .putString("purchase_token", state.purchaseToken)
            .putLong("updated_at", state.updatedAtMs)
            .putString("status_msg", state.statusMessage)
            .apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }
}

@Singleton
class EntitlementRepository @Inject constructor(
    store: EncryptedEntitlementStore
) {
    private val logic = BillingEntitlementLogic(store)

    private val _entitlement = MutableStateFlow(logic.readState())
    val entitlement: StateFlow<EntitlementState> = _entitlement.asStateFlow()

    val isPro: Boolean get() = _entitlement.value.isPro

    suspend fun onVerifiedPurchase(productId: String, purchaseToken: String) {
        _entitlement.value = logic.grantVerifiedPurchase(productId, purchaseToken)
    }

    fun onPurchasesCleared() {
        _entitlement.value = logic.revokeIfNoPurchasesFound()
    }

    fun setStatus(message: String) {
        _entitlement.value = _entitlement.value.copy(statusMessage = message)
    }
}
