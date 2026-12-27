package com.ddownloader.app

/** Policy for browser-originated drafts. Does not start downloads or open webpages. */
internal object BrowserIntakePhase1 {
    const val MAX_PENDING = 8

    fun enqueue(pending: List<String>, link: String): List<String> {
        if (BrowserShare102.validLink(link) == null || link in pending || pending.size >= MAX_PENDING) return pending
        return pending + link
    }

    fun restore(saved: List<String>?): List<String> =
        saved.orEmpty().fold(emptyList<String>()) { queue, link -> enqueue(queue, link) }

    fun canConfirm(
        checkedCurrentLink: Boolean,
        isPage: Boolean,
        explicitHtml: Boolean,
        failedCheck: Boolean,
        acknowledgedFailure: Boolean
    ): Boolean = checkedCurrentLink &&
        (!isPage || explicitHtml) &&
        (!failedCheck || acknowledgedFailure)
}
