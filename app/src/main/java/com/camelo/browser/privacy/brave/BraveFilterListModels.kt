package com.camelo.browser.privacy.brave

data class BraveFilterListSpec(
    val id: String,
    val title: String,
    val url: String,
    val licenseSummary: String,
    val fileName: String,
) {
    companion object {
        val EASY_LIST = BraveFilterListSpec(
            id = "easylist",
            title = "EasyList",
            url = "https://easylist.to/easylist/easylist.txt",
            licenseSummary = "GPLv3+ / CC BY-SA 3.0+ (The EasyList authors)",
            fileName = "easylist.txt",
        )

        val EASY_PRIVACY = BraveFilterListSpec(
            id = "easyprivacy",
            title = "EasyPrivacy",
            url = "https://easylist.to/easylist/easyprivacy.txt",
            licenseSummary = "GPLv3+ / CC BY-SA 3.0+ (The EasyList authors)",
            fileName = "easyprivacy.txt",
        )

        val OFFICIAL_LISTS: List<BraveFilterListSpec> = listOf(EASY_LIST, EASY_PRIVACY)
    }
}

enum class BraveEngineStatus {
    IDLE,
    LOADING,
    READY,
    UNAVAILABLE,
    FAILED,
}

data class BraveRuntimeState(
    val engineStatus: BraveEngineStatus = BraveEngineStatus.IDLE,
    val engineVersion: String = "adblock-rust 0.13.7",
    val activeListIds: Set<String> = emptySet(),
    val isUpdatingLists: Boolean = false,
    val lastError: String? = null,
)
