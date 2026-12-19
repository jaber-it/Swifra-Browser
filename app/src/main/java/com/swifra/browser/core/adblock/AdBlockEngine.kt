package com.swifra.browser.core.adblock

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fast, lightweight EasyList-style host & URL ad/tracker/popup blocker.
 * Designed for O(1) host lookup on WebView's IO thread inside shouldInterceptRequest.
 */
@Singleton
class AdBlockEngine @Inject constructor() {

    private val sessionBlockedCount = AtomicInteger(0)

    @Volatile
    var isEnabled: Boolean = true

    /**
     * Curated EasyList / EasyPrivacy high-impact ad & tracker domains.
     * Supports suffix matching (e.g. "doubleclick.net" blocks "ad.doubleclick.net").
     */
    private val blockedHosts: Set<String> = hashSetOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "ads.pubmatic.com",
        "adnxs.com",
        "rubiconproject.com",
        "openx.net",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "amazon-adsystem.com",
        "moatads.com",
        "scorecardresearch.com",
        "quantserve.com",
        "zedo.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
        "mgid.com",
        "revcontent.com",
        "adsterra.com",
        "adsrvr.org",
        "casalemedia.com",
        "smartadserver.com",
        "yieldmo.com",
        "sharethrough.com",
        "33across.com",
        "bidswitch.net",
        "spotxchange.com",
        "teads.tv",
        "hotjar.com",
        "fullstory.com",
        "mixpanel.com",
        "segment.io",
        "appsflyer.com",
        "adjust.com",
        "branch.io",
        "facebook.net"
    )

    private val blockedUrlPatterns: List<String> = listOf(
        "/pagead/",
        "/ads/js/",
        "/adserver/",
        "/adsystem/",
        "/banner_ad",
        "/popunder",
        "/popup.js",
        "googlesyndication.com/pagead",
        "doubleclick.net/gampad",
        "analytics.js",
        "fbevents.js"
    )

    private val popupDomains: Set<String> = hashSetOf(
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "onclickads.net",
        "pushame.com",
        "realsrv.com"
    )

    fun shouldBlock(url: String): Boolean {
        if (!isEnabled) return false
        val lowerUrl = url.lowercase()
        val host = try {
            Uri.parse(lowerUrl).host.orEmpty()
        } catch (_: Exception) {
            return false
        }
        if (host.isEmpty()) return false

        if (isHostInSet(host, blockedHosts) || blockedUrlPatterns.any { lowerUrl.contains(it) }) {
            sessionBlockedCount.incrementAndGet()
            return true
        }
        return false
    }

    fun isPopupBlocked(url: String): Boolean {
        if (!isEnabled) return false
        val host = try {
            Uri.parse(url.lowercase()).host.orEmpty()
        } catch (_: Exception) {
            return false
        }
        if (host.isEmpty()) return false
        val blocked = isHostInSet(host, popupDomains)
        if (blocked) {
            sessionBlockedCount.incrementAndGet()
        }
        return blocked
    }

    fun getBlockedCount(): Int = sessionBlockedCount.get()

    fun resetBlockedCount() {
        sessionBlockedCount.set(0)
    }

    fun createEmptyResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))

    private fun isHostInSet(host: String, domainSet: Set<String>): Boolean {
        if (host in domainSet) return true
        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex < host.length - 1) {
            val parent = host.substring(dotIndex + 1)
            if (parent in domainSet) return true
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return false
    }
}
