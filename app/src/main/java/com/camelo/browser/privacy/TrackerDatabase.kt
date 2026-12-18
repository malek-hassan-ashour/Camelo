package com.camelo.browser.privacy

data class TrackerMatch(
    val trackerDomain: String,
    val companyName: String,
    val category: String,
)

object TrackerDatabase {

    private val domainToTracker: Map<String, Pair<String, String>> = mapOf(
        "doubleclick.net" to ("Google" to "Advertising"),
        "googlesyndication.com" to ("Google" to "Advertising"),
        "googleadservices.com" to ("Google" to "Advertising"),
        "google-analytics.com" to ("Google" to "Analytics"),
        "googletagmanager.com" to ("Google" to "Analytics"),
        "googletagservices.com" to ("Google" to "Advertising"),
        "adservice.google.com" to ("Google" to "Advertising"),
        "connect.facebook.net" to ("Meta" to "Social Tracking"),
        "pixel.facebook.com" to ("Meta" to "Social Tracking"),
        "an.facebook.com" to ("Meta" to "Advertising"),
        "analytics.tiktok.com" to ("ByteDance" to "Analytics"),
        "ads.tiktok.com" to ("ByteDance" to "Advertising"),
        "ads-twitter.com" to ("X Corp" to "Advertising"),
        "analytics.twitter.com" to ("X Corp" to "Analytics"),
        "static.ads-twitter.com" to ("X Corp" to "Advertising"),
        "app.adjust.com" to ("Adjust" to "Attribution"),
        "adjust.com" to ("Adjust" to "Attribution"),
        "api2.branch.io" to ("Branch Metrics" to "Attribution"),
        "app.link" to ("Branch Metrics" to "Attribution"),
        "scorecardresearch.com" to ("Comscore" to "Analytics"),
        "sb.scorecardresearch.com" to ("Comscore" to "Analytics"),
        "criteo.com" to ("Criteo" to "Advertising"),
        "static.criteo.net" to ("Criteo" to "Advertising"),
        "taboola.com" to ("Taboola" to "Advertising"),
        "cdn.taboola.com" to ("Taboola" to "Advertising"),
        "outbrain.com" to ("Outbrain" to "Advertising"),
        "widgets.outbrain.com" to ("Outbrain" to "Advertising"),
        "amazon-adsystem.com" to ("Amazon" to "Advertising"),
        "aax.amazon-adsystem.com" to ("Amazon" to "Advertising"),
        "quantserve.com" to ("Quantcast" to "Analytics"),
        "pixel.quantserve.com" to ("Quantcast" to "Analytics"),
        "hotjar.com" to ("Hotjar" to "Analytics"),
        "static.hotjar.com" to ("Hotjar" to "Analytics"),
        "mixpanel.com" to ("Mixpanel" to "Analytics"),
        "api.mixpanel.com" to ("Mixpanel" to "Analytics"),
        "segment.io" to ("Twilio Segment" to "Analytics"),
        "cdn.segment.com" to ("Twilio Segment" to "Analytics"),
        "api.segment.io" to ("Twilio Segment" to "Analytics"),
        "amplitude.com" to ("Amplitude" to "Analytics"),
        "api2.amplitude.com" to ("Amplitude" to "Analytics"),
        "adnxs.com" to ("Microsoft Xandr" to "Advertising"),
        "ib.adnxs.com" to ("Microsoft Xandr" to "Advertising"),
        "bat.bing.com" to ("Microsoft" to "Advertising"),
        "clarity.ms" to ("Microsoft" to "Analytics"),
        "pubmatic.com" to ("PubMatic" to "Advertising"),
        "ads.pubmatic.com" to ("PubMatic" to "Advertising"),
        "rubiconproject.com" to ("Magnite" to "Advertising"),
        "fastlane.rubiconproject.com" to ("Magnite" to "Advertising"),
        "openx.net" to ("OpenX" to "Advertising"),
        "casalemedia.com" to ("Index Exchange" to "Advertising"),
        "demdex.net" to ("Adobe" to "Audience Tracking"),
        "omtrdc.net" to ("Adobe" to "Analytics"),
        "appsflyer.com" to ("AppsFlyer" to "Attribution"),
        "t.co" to ("X Corp" to "Link Tracking"),
        "sentry.io" to ("Sentry" to "Telemetry"),
        "nr-data.net" to ("New Relic" to "Analytics"),
        "bam.nr-data.net" to ("New Relic" to "Analytics"),
        "ads.yahoo.com" to ("Yahoo" to "Advertising"),
        "analytics.yahoo.com" to ("Yahoo" to "Analytics"),
        "liadm.com" to ("LiveIntent" to "Advertising"),
        "rlcdn.com" to ("LiveRamp" to "Identity Tracking"),
        "idsync.rlcdn.com" to ("LiveRamp" to "Identity Tracking"),
        "3lift.com" to ("TripleLift" to "Advertising"),
        "sharethrough.com" to ("Sharethrough" to "Advertising"),
        "teads.tv" to ("Teads" to "Advertising"),
    )

    private val youTubeAdPathMarkers = listOf(
        "/pagead/",
        "/api/stats/ads",
        "/ptracking",
        "/get_midroll_info",
        "doubleclick.net",
        "googlesyndication.com",
    )

    fun matchTracker(requestUrl: String, pageHost: String?): TrackerMatch? {
        val host = UrlClassifier.extractHost(requestUrl)?.lowercase() ?: return null
        val normalizedPageHost = pageHost?.lowercase()?.removePrefix("www.")

        // First-party host exemption
        if (normalizedPageHost != null &&
            (host == normalizedPageHost || host.endsWith(".$normalizedPageHost"))
        ) {
            return null
        }

        // Exact or subdomain match in tracker map
        domainToTracker.entries.firstOrNull { (trackerDomain, _) ->
            host == trackerDomain || host.endsWith(".$trackerDomain")
        }?.let { (trackerDomain, info) ->
            return TrackerMatch(
                trackerDomain = trackerDomain,
                companyName = info.first,
                category = info.second,
            )
        }

        return null
    }

    fun isYouTubeAdRequest(requestUrl: String): Boolean {
        val lower = requestUrl.lowercase()
        return youTubeAdPathMarkers.any { lower.contains(it) }
    }
}
