package com.mediasieve.app

import com.mediasieve.app.data.legal.LegalDocType
import com.mediasieve.app.data.legal.LegalDocuments
import com.mediasieve.app.data.update.UpdateVersionComparator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateAndLegalTest {

    @Test
    fun `semantic version comparator correctly detects newer, equal, and older releases`() {
        assertTrue(UpdateVersionComparator.isNewer("v1.2.0", "1.1.0"))
        assertTrue(UpdateVersionComparator.isNewer("v1.10.0", "1.2.0"))
        assertTrue(UpdateVersionComparator.isNewer("2.0.0", "v1.9.9"))
        assertTrue(UpdateVersionComparator.isNewer("v1.2.1", "1.2.0"))
        assertTrue(UpdateVersionComparator.isNewer("1.2.0", "1.2.0-beta1"))

        assertFalse(UpdateVersionComparator.isNewer("v1.2.0", "1.2.0"))
        assertFalse(UpdateVersionComparator.isNewer("v1.1.0", "1.2.0"))
        assertFalse(UpdateVersionComparator.isNewer("1.2.0-rc1", "1.2.0"))
    }

    @Test
    fun `legal documents and repository links are non-empty and properly populated`() {
        assertTrue(LegalDocuments.REPO_URL == "https://github.com/UID000000001/Rayline")
        assertTrue(LegalDocuments.AUTHOR_URL.startsWith("https://github.com/"))
        assertTrue(LegalDocuments.CONSENT_SUMMARY.contains("折光归序（Rayline）"))
        LegalDocType.entries.forEach { doc ->
            val content = LegalDocuments.contentFor(doc)
            assertTrue("Legal doc ${doc.name} should have substantial text", content.length > 200)
            assertTrue("Legal doc ${doc.name} should mention 折光归序（Rayline）", content.contains("折光归序（Rayline）"))
        }
    }
}
