package com.sinreels.app

import android.app.Activity
import android.content.Context
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * Google Play Billing, sin servidor ni cuentas ni permiso de internet (habla con la app de
 * Play Store del móvil). Productos (compras únicas, se crean en la Play Console):
 *  - "plus": SinReels Plus. Mientras no esté ACTIVO en la Console, Plus es gratis para todos;
 *    activarlo o desactivarlo allí cambia la app de todos sin publicar una versión nueva.
 *  - "donate_1", "donate_3", "donate_5", "donate_10": donaciones (consumibles; no desbloquean nada).
 */
object Store {
    const val PLUS = "plus"
    val DONATIONS = listOf("donate_1", "donate_3", "donate_5", "donate_10")

    data class Offer(val id: String, val price: String)

    /** Se llama (en el hilo principal) cuando cambia algo que la pantalla deba mostrar. */
    @Volatile var onChange: (() -> Unit)? = null

    private var client: BillingClient? = null
    private lateinit var app: Context
    private val details = HashMap<String, ProductDetails>()
    private val waiting = ArrayList<(BillingClient) -> Unit>()
    private var connecting = false

    private fun client(ctx: Context): BillingClient {
        client?.let { return it }
        app = ctx.applicationContext
        return BillingClient.newBuilder(app)
            .setListener { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
                    handle(purchases, fromBuy = true)
                }
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }
    }

    private fun withClient(ctx: Context, block: (BillingClient) -> Unit) {
        val c = client(ctx)
        if (c.isReady) { block(c); return }
        waiting += block
        if (connecting) return
        connecting = true
        c.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                connecting = false
                val run = waiting.toList(); waiting.clear()
                if (result.responseCode == BillingClient.BillingResponseCode.OK) run.forEach { it(c) }
            }
            override fun onBillingServiceDisconnected() { connecting = false }
        })
    }

    /** Pregunta a Play qué productos están activos y qué compró el usuario. */
    fun refresh(ctx: Context) = withClient(ctx) { c ->
        val products = (listOf(PLUS) + DONATIONS).map {
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(it)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder().setProductList(products).build()
        c.queryProductDetailsAsync(params) { result, found ->
            // Si Play no responde bien no se cambia nada (nunca se bloquea por no saber).
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            synchronized(details) {
                details.clear()
                found.productDetailsList.forEach { details[it.productId] = it }
            }
            val active = synchronized(details) { PLUS in details }
            val q = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
            c.queryPurchasesAsync(q) { r2, purchases ->
                val owned = if (r2.responseCode == BillingClient.BillingResponseCode.OK) {
                    handle(purchases, fromBuy = false)
                } else null
                Premium.onStore(app, active, owned)
                onChange?.invoke()
            }
        }
    }

    /** Reconoce Plus (si no, Google lo reembolsa a los 3 días) y consume las donaciones. */
    private fun handle(purchases: List<Purchase>, fromBuy: Boolean): Boolean {
        val c = client ?: return false
        var plus = false
        var donated = false
        for (p in purchases) {
            if (p.purchaseState != Purchase.PurchaseState.PURCHASED) continue
            if (PLUS in p.products) {
                plus = true
                if (!p.isAcknowledged) {
                    c.acknowledgePurchase(
                        AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()
                    ) { }
                }
            }
            if (p.products.any { it in DONATIONS }) {
                donated = true
                c.consumeAsync(ConsumeParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { _, _ -> }
            }
        }
        if (fromBuy) {
            if (plus) Premium.onStore(app, null, true)
            if (plus || donated) Toast.makeText(app, R.string.store_thanks, Toast.LENGTH_LONG).show()
            onChange?.invoke()
        }
        return plus
    }

    private fun price(id: String): String? = synchronized(details) {
        @Suppress("DEPRECATION")
        details[id]?.oneTimePurchaseOfferDetails?.formattedPrice
    }

    fun plusOffer(): Offer? = price(PLUS)?.let { Offer(PLUS, it) }

    fun donations(): List<Offer> = DONATIONS.mapNotNull { id -> price(id)?.let { Offer(id, it) } }

    fun buy(activity: Activity, id: String): Boolean {
        val d = synchronized(details) { details[id] } ?: return false
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).build())
            )
            .build()
        client(activity).launchBillingFlow(activity, flow)
        return true
    }
}
