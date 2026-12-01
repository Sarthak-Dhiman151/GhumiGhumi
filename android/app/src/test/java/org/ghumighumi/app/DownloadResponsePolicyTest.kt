package org.ghumighumi.app

import org.junit.Assert.*
import org.junit.Test

class DownloadResponsePolicyTest {
    @Test fun permitsBinaryIdentityOrMissingHeaders() {
        assertTrue(DownloadResponsePolicy.acceptable("application/octet-stream", "identity"))
        assertTrue(DownloadResponsePolicy.acceptable(null, null))
    }
    @Test fun rejectsHtmlAndTransformedResponses() {
        assertFalse(DownloadResponsePolicy.acceptable("Text/HTML; charset=utf-8", null))
        assertFalse(DownloadResponsePolicy.acceptable("application/xhtml+xml", "identity"))
        assertFalse(DownloadResponsePolicy.acceptable("application/octet-stream", "gzip"))
    }
}
