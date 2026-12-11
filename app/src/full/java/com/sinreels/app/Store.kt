package com.sinreels.app

import android.app.Activity
import android.content.Context

/** Versión full: sin Google Play Billing (GPL, F-Droid). Plus va incluido. */
object Store {
    data class Offer(val id: String, val price: String)

    @Volatile var onChange: (() -> Unit)? = null

    fun refresh(ctx: Context) = Unit
    fun plusOffer(): Offer? = null
    fun donations(): List<Offer> = emptyList()
    fun buy(activity: Activity, id: String): Boolean = false
}
