package com.happypuppy.crownandlance

/**
 * Pure helpers for building Play Store / Apple App Store links, kept in :core for JVM unit testing.
 */
object AppStoreLinks {
    const val PRIVACY_POLICY_URL = "https://guyguy2.github.io/crown-and-lance/privacy.html"

    fun playStoreMarketUri(packageName: String): String =
        "market://details?id=$packageName"

    fun playStoreWebUrl(packageName: String): String =
        "https://play.google.com/store/apps/details?id=$packageName"

    fun isValidAppleAppId(appId: String): Boolean =
        appId.isNotEmpty() && appId.all { it in '0'..'9' }

    fun appleWriteReviewUrl(appId: String): String? {
        val id = appId.trim()
        return if (isValidAppleAppId(id)) "https://apps.apple.com/app/id$id?action=write-review" else null
    }
}
