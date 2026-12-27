package com.shailesh.aryaai.testing

import com.shailesh.aryaai.core.FeatureRegistry450
import com.shailesh.aryaai.core.FeatureStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureRegistryTest {

    @Test
    fun registryContainsExactly450UniqueSequentialFeatures() {
        val all = FeatureRegistry450.all
        assertEquals(450, all.size)
        val ids = all.map { it.id }
        assertEquals(450, ids.toSet().size)
        for (i in 1..450) {
            val expected = i.toString().padStart(3, '0')
            assertNotNull("Missing feature ID $expected", FeatureRegistry450.findById(expected))
        }
    }

    @Test
    fun registryCoversAll25Modules() {
        val modules = FeatureRegistry450.modules()
        assertEquals(25, modules.size)
        assertEquals(1, modules.first().first)
        assertEquals(25, modules.last().first)
    }

    @Test
    fun noFeatureIsFalselyMarkedVerifiedBeforeBuild() {
        val verifiedCount = FeatureRegistry450.byStatus(FeatureStatus.VERIFIED).size
        assertEquals(0, verifiedCount)
    }

    @Test
    fun searchFindsBankingAndVoiceFeatures() {
        assertTrue(FeatureRegistry450.search("Banking").isNotEmpty())
        assertTrue(FeatureRegistry450.search("Hindi").isNotEmpty())
        assertTrue(FeatureRegistry450.search("001").any { it.id == "001" })
    }
}
