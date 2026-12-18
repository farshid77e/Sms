package com.smsnova.messenger.ui.designsystem.menu

import com.smsnova.messenger.R

object NovaMenuIcons {
    fun canonical(action: String): String = when (action.lowercase()) {
        "copy_space", "copy_url" -> "copy"
        "trash" -> "delete"
        "lock" -> "hidden"
        "unmute" -> "mute"
        "chatlook", "chat_look" -> "avatar_color"
        "menu_archive" -> "archive"
        "menu_banking" -> "banking"
        "menu_spam_blocked" -> "spam"
        "quick_replies" -> "quickreplies"
        "mark_read" -> "markread"
        "call_action" -> "call"
        "send_message_action" -> "sms"
        "add_to_contacts" -> "contact"
        "menu_backup" -> "backup"
        "pinned", "unpin" -> "pin"
        "unhide" -> "hide"
        else -> action.lowercase()
    }

    val allActions: Set<String> = setOf(
        "reply", "send", "copy", "archive", "delete", "block", "hide", "spam", "hidden",
        "pin", "settings", "banking", "scheduled", "quickreplies", "channels", "markread", "call",
        "sms", "contact", "backup", "mute", "avatar_color", "restore", "more", "star", "check",
        "newchat", "close",
    )

    fun iconFor(action: String): Int = when (canonical(action)) {
        "reply" -> R.drawable.novai_reply
        "send" -> R.drawable.novai_send
        "copy" -> R.drawable.novai_copy
        "archive" -> R.drawable.novai_archive
        "delete" -> R.drawable.novai_delete
        "block" -> R.drawable.novai_block
        "hide" -> R.drawable.novai_hide
        "spam" -> R.drawable.novai_spam
        "hidden" -> R.drawable.novai_hidden
        "pin" -> R.drawable.novai_pin
        "settings" -> R.drawable.novai_settings
        "banking" -> R.drawable.novai_banking
        "scheduled" -> R.drawable.novai_scheduled
        "quickreplies" -> R.drawable.novai_quickreplies
        "channels" -> R.drawable.novai_channels
        "markread" -> R.drawable.novai_markread
        "call" -> R.drawable.novai_call
        "sms" -> R.drawable.novai_sms
        "contact" -> R.drawable.novai_contact
        "backup" -> R.drawable.novai_backup
        "mute" -> R.drawable.novai_mute
        "avatar_color" -> R.drawable.novai_avatar_color
        "restore" -> R.drawable.novai_restore
        "more" -> R.drawable.novai_more
        "star" -> R.drawable.novai_star
        "check" -> R.drawable.novai_check
        "newchat" -> R.drawable.novai_newchat
        "close" -> R.drawable.novai_close
        else -> R.drawable.novai_more
    }

    fun tintFor(action: String): NovaTint = when (canonical(action)) {
        "reply", "send", "sms", "contact", "check" -> NovaTint.ACTION_BLUE
        "copy", "quickreplies" -> NovaTint.ACTION_CYAN
        "star", "pin", "scheduled" -> NovaTint.ACTION_AMBER
        "archive" -> NovaTint.ACTION_YELLOW
        "delete", "block" -> NovaTint.ACTION_RED
        "spam" -> NovaTint.ACTION_SPAM
        "hide", "hidden" -> NovaTint.ACTION_PURPLE
        "channels" -> NovaTint.ACTION_CHANNEL
        "mute" -> NovaTint.ACTION_PINK
        "markread", "call", "restore", "newchat" -> NovaTint.ACTION_GREEN
        "settings", "more", "close" -> NovaTint.ACTION_SETTINGS
        "backup" -> NovaTint.ACTION_BACKUP
        "banking" -> NovaTint.ACTION_BANKING
        else -> NovaTint.ACTION_SETTINGS
    }
}