package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.ZzcCatalog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface BillingUiState {
    data object Connecting : BillingUiState
    data object Ready : BillingUiState
    data class Unavailable(val reason: String) : BillingUiState
}

class PlayBillingManager(
    context: Context,
    private val onZzcGranted: (productId: String, amount: Long, purchaseToken: String) -> Unit,
    private val onBillingStatusMessage: (String) -> Unit
) {
    private val appContext = context.applicationContext

    private val _billingState = MutableStateFlow<BillingUiState>(BillingUiState.Connecting)
    val billingState: StateFlow<BillingUiState> = _billingState.asStateFlow()

    private val _products = MutableStateFlow<Map<String, ProductDetails>>(emptyMap())
    val products: StateFlow<Map<String, ProductDetails>> = _products.asStateFlow()

    private val processedTokens = mutableSetOf<String>()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingStatusMessage("تم إلغاء عملية الشراء")
            }
            else -> {
                onBillingStatusMessage("تعذر إتمام الشراء (${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }})")
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryCatalogAndPending()
            return
        }
        _billingState.value = BillingUiState.Connecting
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryCatalogAndPending()
                } else {
                    _billingState.value = BillingUiState.Unavailable(
                        "متجر Google Play غير متاح حالياً (${billingResult.responseCode})"
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                _billingState.value = BillingUiState.Unavailable("انقطع الاتصال بمتجر Google Play")
            }
        })
    }

    private fun queryCatalogAndPending() {
        val productList = ZzcCatalog.PACKS.map { pack ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(pack.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { result, detailsList ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                _products.value = detailsList.associateBy { it.productId }
                _billingState.value = if (detailsList.isEmpty()) {
                    BillingUiState.Unavailable(
                        "باقات الشحن تحتاج رفع النسخة الموقعة على Google Play Console وتعريف المنتجات (${ZzcCatalog.PACKS.joinToString { it.productId }}) وربط حسابك البنكي لتصلك الأرباح."
                    )
                } else {
                    BillingUiState.Ready
                }
            } else {
                _billingState.value = BillingUiState.Unavailable(
                    "تعذر تحميل أسعار متجر Google Play (${result.responseCode})"
                )
            }
        }

        val purchasesParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(purchasesParams) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    fun launchPurchase(activity: Activity, productId: String, userId: String) {
        val details = _products.value[productId]
        if (!billingClient.isReady || details == null) {
            onBillingStatusMessage(
                "الشراء الحقيقي يعمل عند نشر التطبيق على Google Play Console وربط حساب التاجر البنكي بباقات ZC (Zero Cash)."
            )
            return
        }
        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .setObfuscatedAccountId(userId.take(64))
            .build()
        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            onBillingStatusMessage("تعذر فتح نافذة الدفع: ${result.debugMessage}")
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
                onBillingStatusMessage("عملية الشراء قيد التأكيد من Google Play...")
            }
            return
        }
        val token = purchase.purchaseToken
        if (!processedTokens.add(token)) return

        val consumeParams = ConsumeParams.newBuilder()
            .setPurchaseToken(token)
            .build()
        billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
            if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                var grantedAny = false
                purchase.products.forEach { productId ->
                    val amount = ZzcCatalog.zzcForProduct(productId) * purchase.quantity
                    if (amount > 0L) {
                        grantedAny = true
                        onZzcGranted(productId, amount, token)
                    }
                }
                if (!grantedAny) {
                    Log.w("PlayBilling", "Purchased unknown SKU: ${purchase.products}")
                }
            } else {
                processedTokens.remove(token)
                onBillingStatusMessage("فشل تأكيد استهلاك عملية الشراء")
            }
        }
    }

    fun destroy() {
        runCatching { billingClient.endConnection() }
    }
}
