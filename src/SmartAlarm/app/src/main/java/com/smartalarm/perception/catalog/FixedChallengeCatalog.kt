package com.smartalarm.perception.catalog

import com.smartalarm.domain.model.ChallengeCatalogItem
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.repository.ChallengeCatalogRepository

/**
 * Predefined Mode (Spec 4.1.1): Fixed, curated database of cognitive challenges
 * and recognizable household target items/codes/exercises for MVP.
 * Easily swappable later with a user-writable SQLite catalog for Customizable Mode.
 */
class FixedChallengeCatalog : ChallengeCatalogRepository {

    private val items: List<ChallengeCatalogItem> = listOf(
        // Arithmetic — EASY
        ChallengeCatalogItem("math_e1", ChallengeType.ARITHMETIC, "Quick Sum", "14 + 27 = ?", "41", "EASY"),
        ChallengeCatalogItem("math_e2", ChallengeType.ARITHMETIC, "Quick Sum", "38 + 19 = ?", "57", "EASY"),
        ChallengeCatalogItem("math_e3", ChallengeType.ARITHMETIC, "Quick Difference", "64 - 28 = ?", "36", "EASY"),
        ChallengeCatalogItem("math_e4", ChallengeType.ARITHMETIC, "Quick Product", "8 x 7 = ?", "56", "EASY"),
        ChallengeCatalogItem("math_e5", ChallengeType.ARITHMETIC, "Quick Sum", "45 + 37 = ?", "82", "EASY"),
        ChallengeCatalogItem("math_e6", ChallengeType.ARITHMETIC, "Quick Difference", "91 - 34 = ?", "57", "EASY"),

        // Arithmetic — MEDIUM
        ChallengeCatalogItem("math_m1", ChallengeType.ARITHMETIC, "Multiply", "13 x 7 = ?", "91", "MEDIUM"),
        ChallengeCatalogItem("math_m2", ChallengeType.ARITHMETIC, "Two-Step", "16 x 4 + 9 = ?", "73", "MEDIUM"),
        ChallengeCatalogItem("math_m3", ChallengeType.ARITHMETIC, "Subtract", "125 - 48 = ?", "77", "MEDIUM"),
        ChallengeCatalogItem("math_m4", ChallengeType.ARITHMETIC, "Multiply", "19 x 6 = ?", "114", "MEDIUM"),
        ChallengeCatalogItem("math_m5", ChallengeType.ARITHMETIC, "Two-Step", "9 x 12 - 15 = ?", "93", "MEDIUM"),
        ChallengeCatalogItem("math_m6", ChallengeType.ARITHMETIC, "Division", "144 / 12 + 19 = ?", "31", "MEDIUM"),

        // Arithmetic — HARD
        ChallengeCatalogItem("math_h1", ChallengeType.ARITHMETIC, "Multi-Step", "(24 x 3) - 19 = ?", "53", "HARD"),
        ChallengeCatalogItem("math_h2", ChallengeType.ARITHMETIC, "Multi-Step", "(17 x 8) + 29 = ?", "165", "HARD"),
        ChallengeCatalogItem("math_h3", ChallengeType.ARITHMETIC, "Multi-Step", "(35 x 4) - 57 = ?", "83", "HARD"),
        ChallengeCatalogItem("math_h4", ChallengeType.ARITHMETIC, "Multi-Step", "(19 x 9) - 42 = ?", "129", "HARD"),
        ChallengeCatalogItem("math_h5", ChallengeType.ARITHMETIC, "Multi-Step", "(27 x 6) + 18 = ?", "180", "HARD"),
        ChallengeCatalogItem("math_h6", ChallengeType.ARITHMETIC, "Multi-Step", "(48 / 4) x 11 = ?", "132", "HARD"),

        // Wake-Up Phrases (Exact Transcription)
        ChallengeCatalogItem("phrase_1", ChallengeType.TEXT_TRANSCRIPTION, "Morning Focus", "I am awake and ready for today", "I am awake and ready for today"),
        ChallengeCatalogItem("phrase_2", ChallengeType.TEXT_TRANSCRIPTION, "No Snooze", "Discipline beats snoozing every morning", "Discipline beats snoozing every morning"),
        ChallengeCatalogItem("phrase_3", ChallengeType.TEXT_TRANSCRIPTION, "Start Moving", "Get up now and drink a glass of water", "Get up now and drink a glass of water"),
        ChallengeCatalogItem("phrase_4", ChallengeType.TEXT_TRANSCRIPTION, "Clear Mind", "Today starts with focus and energy", "Today starts with focus and energy"),
        ChallengeCatalogItem("phrase_5", ChallengeType.TEXT_TRANSCRIPTION, "Active Morning", "Step out of bed and open the blinds", "Step out of bed and open the blinds"),
        ChallengeCatalogItem("phrase_6", ChallengeType.TEXT_TRANSCRIPTION, "Stay Sharp", "Small morning wins build great days", "Small morning wins build great days"),

        // Cognitive / Memory Sequence Puzzles (Spec 3.3.2 — backs colleague's "Memory Game")
        ChallengeCatalogItem("puzzle_1", ChallengeType.COGNITIVE_PUZZLE, "Next Number", "Complete the sequence: 2, 6, 12, 20, ?", "30"),
        ChallengeCatalogItem("puzzle_2", ChallengeType.COGNITIVE_PUZZLE, "Reverse Code", "Type this sequence backwards: 4829", "9284"),
        ChallengeCatalogItem("puzzle_3", ChallengeType.COGNITIVE_PUZZLE, "Pattern Step", "Complete the sequence: 3, 9, 27, ?", "81"),
        ChallengeCatalogItem("puzzle_4", ChallengeType.COGNITIVE_PUZZLE, "Reverse Word", "Spell 'ALARM' backwards:", "MRALA"),
        ChallengeCatalogItem("puzzle_5", ChallengeType.COGNITIVE_PUZZLE, "Memory Recall", "What is the 3rd digit of 75941?", "9"),

        // Household Target Objects (Fixed DB for Local VLM — Spec 2 & 4.1.1)
        ChallengeCatalogItem(
            id = "vlm_coffee_mug",
            type = ChallengeType.VLM_OBJECT_SCAN,
            title = "Coffee Mug",
            prompt = "Point your camera at a coffee mug or cup.",
            metadata = mapOf("semanticPrompt" to "a ceramic coffee mug or cup held or placed on a table")
        ),
        ChallengeCatalogItem(
            id = "vlm_toothbrush",
            type = ChallengeType.VLM_OBJECT_SCAN,
            title = "Toothbrush",
            prompt = "Walk to the bathroom and scan your toothbrush.",
            metadata = mapOf("semanticPrompt" to "a toothbrush in a bathroom or held in hand")
        ),
        ChallengeCatalogItem(
            id = "vlm_desk_lamp",
            type = ChallengeType.VLM_OBJECT_SCAN,
            title = "Desk Lamp",
            prompt = "Point your camera at your desk lamp.",
            metadata = mapOf("semanticPrompt" to "a desk lamp on a study desk or nightstand")
        ),
        ChallengeCatalogItem(
            id = "vlm_water_bottle",
            type = ChallengeType.VLM_OBJECT_SCAN,
            title = "Water Bottle",
            prompt = "Scan your reusable water bottle.",
            metadata = mapOf("semanticPrompt" to "a reusable water bottle or drinking bottle")
        ),
        ChallengeCatalogItem(
            id = "vlm_keys",
            type = ChallengeType.VLM_OBJECT_SCAN,
            title = "Front Door Keys",
            prompt = "Walk to the entryway and scan your house keys.",
            metadata = mapOf("semanticPrompt" to "a keychain with metal house keys")
        ),

        // Optical Code Stickers (Fixed DB for QR/Barcode — Spec 3.1)
        ChallengeCatalogItem(
            id = "qr_bathroom",
            type = ChallengeType.OPTICAL_CODE,
            title = "Bathroom QR",
            prompt = "Scan the QR sticker placed in your bathroom.",
            expectedAnswer = "SMARTALARM-QR-BATHROOM",
            metadata = mapOf("codeSignature" to "SMARTALARM-QR-BATHROOM")
        ),
        ChallengeCatalogItem(
            id = "qr_kitchen",
            type = ChallengeType.OPTICAL_CODE,
            title = "Kitchen Sticker",
            prompt = "Scan the barcode or QR sticker in your kitchen.",
            expectedAnswer = "SMARTALARM-QR-KITCHEN",
            metadata = mapOf("codeSignature" to "SMARTALARM-QR-KITCHEN")
        ),

        // Physical Motion Challenges (Fixed DB for IMU — Spec 3.2)
        ChallengeCatalogItem(
            id = "motion_squats_15",
            type = ChallengeType.PHYSICAL_MOTION,
            title = "15 Squats",
            prompt = "Hold your phone and perform 15 squats.",
            expectedAnswer = "15",
            metadata = mapOf("targetReps" to "15", "exercise" to "squats")
        ),
        ChallengeCatalogItem(
            id = "motion_steps_30",
            type = ChallengeType.PHYSICAL_MOTION,
            title = "30 Steps",
            prompt = "Walk 30 steps around the room.",
            expectedAnswer = "30",
            metadata = mapOf("targetReps" to "30", "exercise" to "steps")
        )
    )

    private val itemsById: Map<String, ChallengeCatalogItem> = items.associateBy { it.id }

    override fun getAllItems(): List<ChallengeCatalogItem> = items

    override fun getItemsByType(type: ChallengeType): List<ChallengeCatalogItem> =
        items.filter { it.type == type }

    override fun getItemById(id: String): ChallengeCatalogItem? = itemsById[id]
}
