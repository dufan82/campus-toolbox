package cn.campuslife.assistant.schedule

import java.net.URI

/** No password or form data enters the app. Restrict Android Autofill to a committed student site. */
internal object SchoolLoginSafety {
    fun trusted(url: String?): Boolean {
        val uri = runCatching { URI(url ?: return false) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.rawAuthority in setOf("m.fjpit.com", "m.fjpit.com:443")
    }

    fun allowFill(committed: String?, visible: String?, consent: Boolean) =
        consent && trusted(committed) && trusted(visible)

    fun accept(candidate: String, rejected: String?, manual: Boolean, attempted: Boolean) =
        candidate != rejected && (manual || !attempted)
}
