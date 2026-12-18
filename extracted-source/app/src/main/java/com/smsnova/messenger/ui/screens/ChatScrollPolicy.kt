package com.smsnova.messenger.ui.screens

/**
 * Pure decision helper for chat auto-scroll.
 *
 * Auto-scroll to the newest message is allowed only when the newest message id
 * changed (a new message arrived) or on the first load. Pagination of older
 * messages keeps the newest id unchanged, so it must not trigger a jump.
 */
object ChatScrollPolicy {
    fun shouldAutoScroll(lastTopMessageId: Long?, firstMessageId: Long?): Boolean {
        if (firstMessageId == null) return false
        return lastTopMessageId == null || firstMessageId != lastTopMessageId
    }
}