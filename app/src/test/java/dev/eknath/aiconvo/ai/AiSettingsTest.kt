package dev.eknath.aiconvo.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSettingsTest {

    @Test fun onlineProviderNeedsItsOwnKey() {
        val s = AiSettings(provider = AiProvider.OPENAI, apiKeys = mapOf(AiProvider.GEMINI to "gemini-key"))
        assertFalse(s.isConfigured)
        assertTrue(s.copy(apiKeys = s.apiKeys + (AiProvider.OPENAI to "sk-x")).isConfigured)
    }

    @Test fun ollamaNeedsAddressButNoKeyOrInternet() {
        val s = AiSettings(provider = AiProvider.OLLAMA)
        assertTrue(s.isConfigured)
        assertFalse(s.needsInternet)
        assertFalse(s.copy(ollamaUrl = "").isConfigured)
    }

    @Test fun modelFallsBackToProviderDefault() {
        AiProvider.entries.forEach { assertEquals(it.defaultModelId, AiSettings(provider = it).modelId) }
    }

    @Test fun everyOnlineProviderHasModelsAndTheDefaultIsOneOfThem() {
        AiProvider.entries.filter { it.needsKey }.forEach { p ->
            assertTrue("${p.name} has no models", p.models.isNotEmpty())
            assertEquals(p.defaultModelId, p.modelFor(p.defaultModelId).id)
        }
    }

    @Test fun unknownModelNameBecomesACustomModel() {
        assertEquals("qwen3:8b", AiProvider.OLLAMA.modelFor("qwen3:8b").id)
    }

    @Test fun geminiNanoNeedsNothingFromTheUserAndNoInternet() {
        val s = AiSettings(provider = AiProvider.GEMINI_NANO)
        assertTrue(s.isConfigured)
        assertFalse(s.needsInternet)
        assertFalse(AiProvider.GEMINI_NANO.needsKey)
    }
}
