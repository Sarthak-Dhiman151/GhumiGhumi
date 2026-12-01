package org.ghumighumi.app

import java.util.Locale

/** Reject server error pages and transformed payloads before touching a resumable partial. */
internal object DownloadResponsePolicy {
    fun acceptable(contentType: String?, contentEncoding: String?): Boolean {
        val type = contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        val encoding = contentEncoding?.trim()?.lowercase(Locale.ROOT)
        return type != "text/html" && type != "application/xhtml+xml" &&
            (encoding.isNullOrEmpty() || encoding == "identity")
    }
}
