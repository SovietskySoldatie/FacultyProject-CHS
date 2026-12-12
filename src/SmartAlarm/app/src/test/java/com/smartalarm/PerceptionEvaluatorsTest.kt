package com.smartalarm

import com.smartalarm.domain.model.ChallengeCatalogItem
import com.smartalarm.domain.model.ChallengeSessionState
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.perception.ChallengeInput
import com.smartalarm.perception.ChallengeRegistry
import com.smartalarm.perception.catalog.FixedChallengeCatalog
import com.smartalarm.perception.impl.ArithmeticChallengeEvaluator
import com.smartalarm.perception.impl.ArithmeticChallengePlugin
import com.smartalarm.perception.impl.CognitivePuzzleChallengePlugin
import com.smartalarm.perception.impl.CognitivePuzzleEvaluator
import com.smartalarm.perception.impl.OpticalCodeStubPlugin
import com.smartalarm.perception.impl.PhysicalMotionStubPlugin
import com.smartalarm.perception.impl.TextTranscriptionChallengeEvaluator
import com.smartalarm.perception.impl.TextTranscriptionChallengePlugin
import com.smartalarm.perception.impl.VlmObjectScanStubPlugin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerceptionEvaluatorsTest {

    @Test
    fun `arithmetic evaluator rejects wrong answer and succeeds after all correct answers`() {
        val items = listOf(
            ChallengeCatalogItem("q1", ChallengeType.ARITHMETIC, "Q1", "2 + 2 = ?", "4", "EASY"),
            ChallengeCatalogItem("q2", ChallengeType.ARITHMETIC, "Q2", "5 + 3 = ?", "8", "EASY")
        )
        val evaluator = ArithmeticChallengeEvaluator(items)
        evaluator.start()

        evaluator.processInput(ChallengeInput.TextAnswer("99"))
        assertTrue((evaluator.state.value as ChallengeSessionState.Active).isError)

        evaluator.processInput(ChallengeInput.TextAnswer("4"))
        assertEquals("Question 2 of 2", (evaluator.state.value as ChallengeSessionState.Active).progressText)

        evaluator.processInput(ChallengeInput.TextAnswer("8"))
        assertEquals(ChallengeSessionState.Succeeded, evaluator.state.value)
    }

    @Test
    fun `phrase transcription enforces case sensitivity when configured`() {
        val item = ChallengeCatalogItem("p1", ChallengeType.TEXT_TRANSCRIPTION, "Focus", "Wake Up", "Wake Up")
        val strict = TextTranscriptionChallengeEvaluator(listOf(item), caseSensitive = true)
        strict.start()
        strict.processInput(ChallengeInput.TextAnswer("wake up"))
        assertTrue((strict.state.value as ChallengeSessionState.Active).isError)
        strict.processInput(ChallengeInput.TextAnswer("Wake Up"))
        assertEquals(ChallengeSessionState.Succeeded, strict.state.value)
    }

    @Test
    fun `cognitive puzzle evaluator matches answers case-insensitively`() {
        val item = ChallengeCatalogItem("z1", ChallengeType.COGNITIVE_PUZZLE, "Reverse", "Spell ALARM backwards", "MRALA")
        val evaluator = CognitivePuzzleEvaluator(listOf(item))
        evaluator.start()
        evaluator.processInput(ChallengeInput.TextAnswer("mrala"))
        assertEquals(ChallengeSessionState.Succeeded, evaluator.state.value)
    }

    @Test
    fun `challenge registry covers every ChallengeType and validates default configs`() {
        val catalog = FixedChallengeCatalog()
        val registry = ChallengeRegistry(
            plugins = listOf(
                ArithmeticChallengePlugin(),
                TextTranscriptionChallengePlugin(),
                CognitivePuzzleChallengePlugin(),
                VlmObjectScanStubPlugin(),
                OpticalCodeStubPlugin(),
                PhysicalMotionStubPlugin()
            ),
            catalog = catalog
        )

        ChallengeType.entries.forEach { type ->
            val plugin = registry.getPlugin(type)
            val cfg = plugin.defaultConfig(catalog)
            assertTrue("Default config for $type should be valid", registry.validateConfig(cfg).isValid)
        }
    }
}
