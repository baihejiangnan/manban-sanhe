package com.manbansanhe.app.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Zero-dependency Architectural Fitness Functions (Poka-Yoke guardrails).
 *
 * Enforces structural discipline on our single-:app module in <150ms without external downloads:
 * 1. Hard ban on `ui/` importing Room DAOs or `AppGraph` directly.
 * 2. Ratchet baseline on `ui -> data/engine/security` cross-layer imports (only allowed to shrink).
 * 3. Hard 600-line cap on any NEW UI file + ratchet ceilings on legacy giant UI files.
 * 4. Single Source of Truth for app version strings (banning hardcoded "v0.x.y" literals in `ui/`).
 */
class ArchitectureGuardrailTest {

    private fun resolveUiRoot(): File {
        val candidates = listOf(
            File("src/main/kotlin/com/manbansanhe/app/ui"),
            File("app/src/main/kotlin/com/manbansanhe/app/ui"),
            File("android/app/src/main/kotlin/com/manbansanhe/app/ui"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Unable to locate ui/ source root from working dir: ${File(".").absolutePath}")
    }

    private fun allUiKotlinFiles(): List<File> =
        resolveUiRoot()
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.name }
            .toList()

    @Test
    fun `ui layer must never import Room DAOs or AppGraph directly`() {
        val forbidden = Regex("""^import\s+com\.manbansanhe\.app\.(data\.db\.dao|di\.AppGraph)\b""")
        val violations = mutableListOf<String>()

        for (file in allUiKotlinFiles()) {
            file.readLines().forEachIndexed { idx, line ->
                if (forbidden.containsMatchIn(line.trim())) {
                    violations += "${file.name}:${idx + 1}: ${line.trim()}"
                }
            }
        }

        assertTrue(
            "Forbidden direct DAO/AppGraph imports detected in ui/:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    @Test
    fun `ui cross-layer data engine security imports must not exceed ratchet baseline`() {
        val crossLayerPattern = Regex("""^import\s+com\.manbansanhe\.app\.(data|engine|security)\.""")
        var total = 0
        val breakdown = mutableListOf<String>()

        for (file in allUiKotlinFiles()) {
            val count = file.readLines().count { crossLayerPattern.containsMatchIn(it.trim()) }
            if (count > 0) {
                total += count
                breakdown += "${file.name}=$count"
            }
        }

        // Ratchet ceiling: lower this number whenever UI direct store/engine imports are hoisted out.
        val maxAllowed = 88
        assertTrue(
            "ui/ cross-layer imports grew to $total (ratchet ceiling = $maxAllowed). " +
                "Hoist new state/actions via ViewModel/Host instead of importing data/engine directly.\n" +
                "Breakdown: ${breakdown.joinToString(", ")}",
            total <= maxAllowed,
        )
    }

    @Test
    fun `no new ui file may exceed 600 lines and legacy giant files must not grow`() {
        val newFileCap = 600
        // Ratchet ceilings for legacy giant files (lower these as Strangler Fig splits land).
        val legacyCeilings = mapOf(
            "AppRoot.kt" to 923,
            "AppUpdateSheet.kt" to 1655,
            "Bookshelf3DShowcase.kt" to 1513,
            "BookshelfScreen.kt" to 2042,
            "CyberWoodfishScreen.kt" to 745,
            "DetailScreen.kt" to 3329,
            "ExploreScreen.kt" to 897,
            "GlobalFeedbackOverlay.kt" to 639,
            "LockDisguiseScreen.kt" to 1125,
            "LockGateScreen.kt" to 647,
            "ManbanComponents.kt" to 2061,
            "ManbanIcons.kt" to 1377,
            "ManbanLoaders.kt" to 909,
            "MineScreens.kt" to 2039,
            "MineVisualSubScreens.kt" to 1578,
            "PetaloMangaSplash.kt" to 920,
            "PetaloOnboardingScreen.kt" to 1229,
            "ReaderScreen.kt" to 2782,
            "ReadingStatsScreen.kt" to 858,
            "SearchScreen.kt" to 1216,
        )

        val violations = mutableListOf<String>()
        for (file in allUiKotlinFiles()) {
            val lineCount = file.readLines().size
            val ceiling = legacyCeilings[file.name] ?: newFileCap
            if (lineCount > ceiling) {
                violations += "${file.name}: $lineCount lines (max allowed = $ceiling)"
            }
        }

        assertTrue(
            "UI file line-count guardrail failed (split into feature-sliced files <= $newFileCap lines):\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun `ui layer must not hardcode app version literals`() {
        val hardcodedVersion = Regex(""""v\d+\.\d+\.\d+""")
        val violations = mutableListOf<String>()

        for (file in allUiKotlinFiles()) {
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && hardcodedVersion.containsMatchIn(trimmed)) {
                    violations += "${file.name}:${idx + 1}: $trimmed"
                }
            }
        }

        assertTrue(
            "Hardcoded version literal found in ui/ (use BuildConfig.VERSION_NAME as SSOT):\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun `ui screen layer must not use raw Material OutlinedTextField`() {
        val rawField = Regex("""\bOutlinedTextField\s*\(""")
        val violations = mutableListOf<String>()

        for (file in allUiKotlinFiles()) {
            if (!file.invariantSeparatorsPath.contains("/ui/screen/")) continue
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && rawField.containsMatchIn(trimmed)) {
                    violations += "${file.name}:${idx + 1}: $trimmed"
                }
            }
        }

        assertTrue(
            "Raw Material OutlinedTextField found in ui/screen/ (use ManbanSoftTextField or ManbanInsetFieldRow):\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }

    @Test
    fun `ui screen layer must not use raw Material Button OutlinedButton or ButtonDefaults`() {
        val rawButton = Regex("""\b(Button|OutlinedButton)\s*\(|ButtonDefaults\.""")
        val violations = mutableListOf<String>()

        for (file in allUiKotlinFiles()) {
            if (!file.invariantSeparatorsPath.contains("/ui/screen/")) continue
            file.readLines().forEachIndexed { idx, line ->
                val trimmed = line.trim()
                if (!trimmed.startsWith("//") && rawButton.containsMatchIn(trimmed)) {
                    violations += "${file.name}:${idx + 1}: $trimmed"
                }
            }
        }

        assertTrue(
            "Raw Material Button/OutlinedButton/ButtonDefaults found in ui/screen/ " +
                "(use ManbanBeamButton / ManbanSecondaryButton / ManbanDangerButton):\n" +
                violations.joinToString("\n"),
            violations.isEmpty(),
        )
    }
}
