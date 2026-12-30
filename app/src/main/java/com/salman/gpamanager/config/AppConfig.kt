package com.salman.gpamanager.config

object AppLinks {
    const val OWNER = "salmankhan4git"
    const val REPO = "Smart-GPA-Manager"
    const val APK_ASSET_NAME = "smartgpa.apk"
    const val VERSION_ASSET_NAME = "version.json"

    val RELEASE_PAGE_URL = "https://github.com/$OWNER/$REPO/releases/latest"
    val APK_DOWNLOAD_URL = "$RELEASE_PAGE_URL/download/$APK_ASSET_NAME"
    val VERSION_FILE_URL = "$RELEASE_PAGE_URL/download/$VERSION_ASSET_NAME"

    val INVITE_MESSAGE_TEMPLATE = """
        Try Smart GPA Manager: calculate your GPA and CGPA easily.
        Download: $APK_DOWNLOAD_URL
        To install: open the link in Chrome, allow 'Install unknown apps' when asked and tap Install. If Play Protect warns, tap More details, then Install anyway. Needs Android 8 or newer.
    """.trimIndent()
}

object AppConfig {
    @Deprecated("Use AppLinks.INVITE_LINK", ReplaceWith("AppLinks.APK_DOWNLOAD_URL"))
    val INVITE_LINK: String get() = AppLinks.APK_DOWNLOAD_URL

    @Deprecated("Use AppLinks.LATEST_RELEASE_URL", ReplaceWith("AppLinks.RELEASE_PAGE_URL"))
    val LATEST_RELEASE_URL: String get() = AppLinks.RELEASE_PAGE_URL
}
