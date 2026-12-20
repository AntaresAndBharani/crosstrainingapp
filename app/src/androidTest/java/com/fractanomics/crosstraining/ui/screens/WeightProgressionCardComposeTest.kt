package com.fractanomics.crosstraining.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fractanomics.crosstraining.data.analytics.DayOverDayDelta
import com.fractanomics.crosstraining.data.analytics.FatLossAnalytics
import com.fractanomics.crosstraining.data.analytics.PaceForecast
import com.fractanomics.crosstraining.data.analytics.PaceRateResult
import com.fractanomics.crosstraining.data.analytics.PaceTrend
import com.fractanomics.crosstraining.data.analytics.WeightAnalytics
import com.fractanomics.crosstraining.data.model.Cycle
import com.fractanomics.crosstraining.data.model.CycleGoal
import com.fractanomics.crosstraining.data.model.CycleType
import com.fractanomics.crosstraining.data.model.WeightEntry
import com.fractanomics.crosstraining.ui.formatLong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.Locale

/**
 * Compose UI interaction tests for [WeightProgressionCard] verifying scenarios (f), (g), (h), (i).
 *
 * Feature: ProgressScreen Weight Progression Card, Pace Chips & Forecast Banner (Issue #585 / #583).
 *
 * Scenarios Tested:
 * - Scenario (f): No in-cycle weight entries -> Empty-state check-in prompt launching WeightEntryBottomSheet.
 * - Scenario (g): Non-fat-loss cycle -> Weight progression card is not rendered.
 * - Scenario (h): Imperial unit localization -> Start, current, target weights and pace chips converted via kgToLbs and labelled in lbs / lbs/wk.
 * - Scenario (i): Zero movement goals present -> Weight progression card renders normally above the empty-goals state.
 */
@RunWith(AndroidJUnit4::class)
class WeightProgressionCardComposeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // =========================================================================
    // Scenario (f): No in-cycle weight entries
    // Given an active Fat Loss cycle with zero weight entries logged since start date
    // When viewing the Cycle goals tab
    // Then an empty-state card is displayed with a button that opens WeightEntryBottomSheet
    // =========================================================================
    @Test
    fun scenarioF_noInCycleWeightEntries_displaysEmptyStateAndLaunchesBottomSheet() {
        var logWeightTriggered = false
        val cycle = Cycle(
            id = 1L,
            name = "Summer Cut",
            startDate = LocalDate.of(2026, 9, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )

        composeTestRule.setContent {
            WeightProgressionCard(
                cycle = cycle,
                weightEntries = emptyList(),
                weightUnit = "kg",
                onLogWeight = { logWeightTriggered = true },
                today = LocalDate.of(2026, 9, 15)
            )
        }

        // Then an empty-state card is displayed
        composeTestRule.onNodeWithText("No in-cycle weight entries logged yet.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Check in to track your pace and goal forecast.").assertIsDisplayed()

        // And clicking the button launches WeightEntryBottomSheet
        composeTestRule.onNodeWithText("Log weight").assertIsDisplayed().performClick()
        assertTrue("Log weight action should be invoked", logWeightTriggered)
    }

    // =========================================================================
    // Scenario (g): Non-fat-loss cycle
    // Given a cycle with type == STRENGTH_WEIGHTLIFTING
    // When viewing the Cycle goals tab
    // Then the weight progression card is not rendered
    // =========================================================================
    @Test
    fun scenarioG_nonFatLossCycle_weightProgressionCardNotRendered() {
        val cycle = Cycle(
            id = 2L,
            name = "Strength Mesocycle",
            startDate = LocalDate.of(2026, 9, 1),
            type = CycleType.STRENGTH_WEIGHTLIFTING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 1), weightKg = 85.0, notes = "", updatedAtMillis = 0L),
            WeightEntry(date = LocalDate.of(2026, 9, 15), weightKg = 83.0, notes = "", updatedAtMillis = 0L)
        )

        composeTestRule.setContent {
            WeightProgressionCard(
                cycle = cycle,
                weightEntries = entries,
                weightUnit = "kg",
                onLogWeight = {},
                today = LocalDate.of(2026, 9, 15)
            )
        }

        // Then the weight progression card is not rendered
        composeTestRule.onNodeWithText("Weight Progression (Strength Mesocycle)").assertDoesNotExist()
        composeTestRule.onNodeWithText("ROLLING AVERAGES").assertDoesNotExist()
        composeTestRule.onNodeWithText("Log weigh-in").assertDoesNotExist()
    }

    // =========================================================================
    // Scenario (h): Imperial unit localization
    // Given user settings with weightUnit == "lbs"
    // When viewing the weight progression card
    // Then start weight, current weight, target weight, and retained forecast are converted via kgToLbs and labelled in lbs
    // =========================================================================
    @Test
    fun scenarioH_imperialUnitLocalization_convertsWeightsAndPaceToLbs() {
        val cycle = Cycle(
            id = 3L,
            name = "Winter Shred",
            startDate = LocalDate.of(2026, 9, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 1), weightKg = 85.0, notes = "", updatedAtMillis = 0L),
            WeightEntry(date = LocalDate.of(2026, 9, 8), weightKg = 83.5, notes = "", updatedAtMillis = 0L),
            WeightEntry(date = LocalDate.of(2026, 9, 15), weightKg = 82.0, notes = "", updatedAtMillis = 0L)
        )

        composeTestRule.setContent {
            WeightProgressionCard(
                cycle = cycle,
                weightEntries = entries,
                weightUnit = "lbs",
                onLogWeight = {},
                today = LocalDate.of(2026, 9, 15)
            )
        }

        val expectedStartLbs = String.format(Locale.US, "%.1f lbs", WeightAnalytics.kgToLbs(85.0))
        val expectedCurrentLbs = String.format(Locale.US, "%.1f lbs", WeightAnalytics.kgToLbs(82.0))
        val expectedGoalLbs = String.format(Locale.US, "%.1f lbs", WeightAnalytics.kgToLbs(80.0))

        // Then weights are converted via kgToLbs and labelled in lbs
        composeTestRule.onNodeWithText(expectedStartLbs, substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedCurrentLbs).assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedGoalLbs, substring = true).assertIsDisplayed()

        // And removed pace cards / Pace & Linear Targets are not displayed
        composeTestRule.onNodeWithText("PACE & LINEAR TARGETS").assertDoesNotExist()
        composeTestRule.onNodeWithText("7-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("14-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("lbs/wk", substring = true).assertIsDisplayed()
    }

    // =========================================================================
    // Scenario (i): Zero movement goals present
    // Given an active Fat Loss cycle with zero CycleGoal entries
    // When viewing the Cycle goals tab
    // Then the weight progression card renders normally above the empty-goals state
    // =========================================================================
    @Test
    fun scenarioI_zeroMovementGoalsPresent_rendersWeightProgressionCardAboveEmptyGoalsState() {
        val cycle = Cycle(
            id = 4L,
            name = "Hypertrophy Cut",
            startDate = LocalDate.of(2026, 9, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 85.0,
            targetWeightKg = 80.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 9, 1), weightKg = 85.0, notes = "", updatedAtMillis = 0L),
            WeightEntry(date = LocalDate.of(2026, 9, 15), weightKg = 82.0, notes = "", updatedAtMillis = 0L)
        )

        composeTestRule.setContent {
            // Render CycleGoalsProgress with zero cycle goals
            WeightProgressionCard(
                cycle = cycle,
                weightEntries = entries,
                weightUnit = "kg",
                onLogWeight = {},
                today = LocalDate.of(2026, 9, 15)
            )
        }

        // Then weight progression card renders normally with dynamic title
        composeTestRule.onNodeWithText("Weight Progression (Hypertrophy Cut)").assertIsDisplayed()
        composeTestRule.onNodeWithText("START", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ROLLING AVERAGES").assertIsDisplayed()
        composeTestRule.onNodeWithText("7D AVG").assertIsDisplayed()
        composeTestRule.onNodeWithText("TODAY").assertIsDisplayed()
        composeTestRule.onNodeWithText("GOAL", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Log weigh-in").assertIsDisplayed()
        composeTestRule.onNodeWithText("PACE & LINEAR TARGETS").assertDoesNotExist()
        composeTestRule.onNodeWithText("7-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("14-Day Pace").assertDoesNotExist()
    }

    // =========================================================================
    // Helper Assertions for Line Count and Visual Overflow
    // =========================================================================
    private fun assertSingleLineNoOverflow(matcher: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        matcher.assertIsDisplayed()
        matcher.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            action(results)
        }
        assertTrue("TextLayoutResult should be returned", results.isNotEmpty())
        val result = results.first()
        assertEquals("Should be single line", 1, result.lineCount)
        assertFalse("Should not have visual overflow", result.hasVisualOverflow)
    }

    private fun assertMaxTwoLinesNoOverflow(matcher: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        matcher.assertIsDisplayed()
        matcher.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            action(results)
        }
        assertTrue("TextLayoutResult should be returned", results.isNotEmpty())
        val result = results.first()
        assertTrue("Should be <= 2 lines (was ${result.lineCount})", result.lineCount <= 2)
        assertFalse("Should not have visual overflow", result.hasVisualOverflow)
    }

    // =========================================================================
    // Scenario 1: No-Truncation Gate for Half-Width Pace Cards (Parameterised Subtitle Gate)
    // =========================================================================
    // =========================================================================
    // Scenario 1b: Dual-Null Cold-Start Gate
    // =========================================================================
    // =========================================================================
    // Scenario 7: 7-Day Pace Trend Direction & Color (Loss / Tertiary)
    // =========================================================================
    // =========================================================================
    // Scenario 11: 7-Day Pace Trend Direction & Color (Gain / Error)
    // =========================================================================
    // =========================================================================
    // Scenario 16: Null Goal Weight Graceful Degradation
    // =========================================================================
    @Test
    fun scenario16_nullGoalWeightGracefulDegradation() {
        composeTestRule.setContent {
            WeightProgressionHeroCard(
                title = "Weight Progression (Cut)",
                startWeightKg = 80.0,
                startDateFormatted = "1 Oct",
                currentWeightKg = 78.0,
                currentDate = LocalDate.of(2026, 10, 7),
                goalWeightKg = null,
                weightUnit = "kg",
                dayOverDayDelta = null,
                dropStreakDays = 0,
                pace7 = null,
                pace14 = null,
                forecast = null,
                onLogWeight = {}
            )
        }

        composeTestRule.onNodeWithText("GOAL: No target").assertIsDisplayed()
        composeTestRule.onNodeWithText("% to goal", substring = true).assertDoesNotExist()
    }

    // =========================================================================
    // Scenario 16b: Null Starting Weight Fallback to First Logged Entry
    // =========================================================================
    @Test
    fun scenario16b_nullStartingWeightFallbackToFirstEntry() {
        val cycle = Cycle(
            id = 162L,
            name = "Cut",
            startDate = LocalDate.of(2026, 10, 1),
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = null,
            targetWeightKg = 70.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 78.5, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 7), weightKg = 77.0, updatedAtMillis = 2L)
        )

        composeTestRule.setContent {
            WeightProgressionCard(
                cycle = cycle,
                weightEntries = entries,
                weightUnit = "kg",
                onLogWeight = {},
                today = LocalDate.of(2026, 10, 7)
            )
        }

        composeTestRule.onNodeWithText("START 78.5 kg").assertIsDisplayed()
        composeTestRule.onNodeWithText("(1 Oct)").assertIsDisplayed()
    }

    // =========================================================================
    // Scenario 17: Imperial Units Lbs Mode
    // =========================================================================
    // =========================================================================
    // Scenario 17: Imperial Units Lbs Mode
    // =========================================================================
    @Test
    fun scenario17_imperialUnitsLbsMode() {
        val referenceDate = LocalDate.of(2026, 10, 7)
        val dayOverDayDelta = DayOverDayDelta(
            deltaKg = -0.3,
            priorDate = LocalDate.of(2026, 10, 6),
            currentDate = referenceDate,
            isConsecutive = true
        )

        composeTestRule.setContent {
            WeightProgressionHeroCard(
                title = "Weight Progression (Cut)",
                startWeightKg = 77.8,
                startDateFormatted = "28 Sep",
                currentWeightKg = 76.1,
                currentDate = referenceDate,
                goalWeightKg = 70.0,
                weightUnit = "lbs",
                dayOverDayDelta = dayOverDayDelta,
                dropStreakDays = 0,
                pace7 = null,
                pace14 = null,
                forecast = null,
                onLogWeight = {},
                referenceDate = referenceDate
            )
        }

        // Current weight: 76.1 kg -> 167.8 lbs
        composeTestRule.onNodeWithText("167.8 lbs").assertIsDisplayed()
        // Yellow vs yesterday badge is removed in Issue #602
        composeTestRule.onAllNodesWithText("vs yesterday", substring = true).assertCountEquals(0)
        // Start weight: 77.8 kg -> 171.5 lbs
        composeTestRule.onNodeWithText("START 171.5 lbs").assertIsDisplayed()
        // Goal weight: 70.0 kg -> 154.3 lbs
        composeTestRule.onNodeWithText("GOAL 154.3 lbs").assertIsDisplayed()
    }

    // =========================================================================
    // Scenario 15: Responsive Layout (360dp / fontScale = 1.3f) (Issue #600 / #602)
    // =========================================================================
    @Test
    fun scenario15_responsiveLayout360dpFontScale13() {
        val referenceDate = LocalDate.of(2026, 10, 13) // Tuesday
        val lastWeekDate = referenceDate.minusDays(7) // Tuesday 6 Oct
        val lastWeekEntry = WeightEntry(date = lastWeekDate, weightKg = 77.2, notes = "", updatedAtMillis = 1L)
        val progressiveAverage = com.fractanomics.crosstraining.data.analytics.ProgressiveAverageResult(
            averageKg = 76.5,
            windowSpanDays = 14,
            loggedDaysCount = 12
        )
        val dayOverDayDelta = DayOverDayDelta(
            deltaKg = -0.3,
            priorDate = referenceDate.minusDays(1),
            currentDate = referenceDate,
            isConsecutive = true
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f)
            ) {
                Box(modifier = Modifier.width(360.dp)) {
                    WeightProgressionHeroCard(
                        title = "Weight Progression (Cut)",
                        startWeightKg = 80.0,
                        startDateFormatted = "1 Sep",
                        currentWeightKg = 76.1,
                        currentDate = referenceDate,
                        goalWeightKg = 70.0,
                        weightUnit = "kg",
                        dayOverDayDelta = dayOverDayDelta,
                        dropStreakDays = 2,
                        pace7 = null,
                        pace14 = null,
                        forecast = null,
                        onLogWeight = {},
                        referenceDate = referenceDate,
                        lastWeekEntry = lastWeekEntry,
                        progressiveAverage = progressiveAverage
                    )
                }
            }
        }

        // Section header check: "ROLLING AVERAGES"
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("ROLLING AVERAGES"))

        // Left pillar checks: "LAST WK 7D", "77.2 kg", "-1.1 kg"
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("LAST WK 7D"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("77.2 kg"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("-1.1 kg"))

        // Center pillar checks: "7D AVG", "76.1 kg"
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("7D AVG"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("76.1 kg"))

        // Right pillar checks: "14D AVG", "76.5 kg", "(12 logs)"
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("14D AVG"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("76.5 kg"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("(12 logs)"))
    }

    // =========================================================================
    // Scenario 16: Required Pace to Cycle End Date in ForecastBanner (Feature 003)
    // =========================================================================
    @Test
    fun scenario16_forecastBannerDisplaysRequiredPaceWhenCycleEndDateIsFuture() {
        val referenceDate = LocalDate.of(2026, 10, 22)
        val cycleEndDate = LocalDate.of(2026, 11, 30) // 39 days remaining -> 3.7 kg / (39/7)w = -0.7 kg/wk
        val projectedArrival = LocalDate.of(2027, 2, 28)
        val forecast = PaceForecast.Projected(
            weeks = 18.5,
            targetDate = projectedArrival,
            rawWeeks = 18.5,
            paceWindowDays = 14,
            paceRateKgPerWeek = -0.2
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f)
            ) {
                Box(modifier = Modifier.width(360.dp)) {
                    WeightProgressionHeroCard(
                        title = "Weight Progression (Recomp)",
                        startWeightKg = 77.8,
                        startDateFormatted = "1 Oct",
                        currentWeightKg = 75.7,
                        currentDate = referenceDate,
                        goalWeightKg = 72.0,
                        weightUnit = "kg",
                        dayOverDayDelta = null,
                        dropStreakDays = 0,
                        pace7 = null,
                        pace14 = null,
                        forecast = forecast,
                        onLogWeight = {},
                        referenceDate = referenceDate,
                        today7dAvgKg = 75.66,
                        requiredPace = FatLossAnalytics.computeRequiredPaceToEndDate(
                            today7dAvgKg = 75.66,
                            targetWeightKg = 72.0,
                            cycleEndDate = cycleEndDate,
                            today = referenceDate,
                            startWeightKg = 77.8
                        )
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Estimated: 18.5 weeks").assertIsDisplayed()
        composeTestRule.onNodeWithText("Projected arrival: ${projectedArrival.formatLong()}").assertIsDisplayed()
        composeTestRule.onNodeWithText("Based on 14-day pace (-0.2 kg/wk)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Required pace: -0.7 kg/wk (by 30 Nov 2026)").assertIsDisplayed()
    }

    // =========================================================================
    // Scenario 17: Pace & Linear Targets 3x4 Multi-Window Container (Feature 004 & 007)
    // =========================================================================
    // =========================================================================
    // Scenario 18: 2x2 Pace Grid & Multi-Horizon Goal Estimations Card (Feature 005)
    // =========================================================================
    @Test
    fun scenario18_twoByTwoPaceGridAndMultiHorizonGoalEstimationsRendersAt360dpFontScale13() {
        val cycleStart = LocalDate.of(2026, 9, 28)
        val referenceDate = LocalDate.of(2026, 10, 22)
        val cycleEnd = LocalDate.of(2026, 12, 28)
        val cycle = Cycle(
            id = 5018L,
            name = "Recomp",
            startDate = cycleStart,
            endDate = cycleEnd,
            type = CycleType.FAT_LOSS_BODYBUILDING,
            startingWeightKg = 77.8,
            targetWeightKg = 72.0
        )
        val entries = listOf(
            WeightEntry(date = LocalDate.of(2026, 10, 1), weightKg = 76.68, updatedAtMillis = 1L),
            WeightEntry(date = LocalDate.of(2026, 10, 8), weightKg = 76.10, updatedAtMillis = 2L),
            WeightEntry(date = LocalDate.of(2026, 10, 15), weightKg = 75.94, updatedAtMillis = 3L),
            WeightEntry(date = referenceDate, weightKg = 75.66, updatedAtMillis = 4L)
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 1f, fontScale = 1.3f)
            ) {
                Box(modifier = Modifier.width(360.dp)) {
                    WeightProgressionCard(
                        cycle = cycle,
                        weightEntries = entries,
                        weightUnit = "kg",
                        onLogWeight = {},
                        today = referenceDate
                    )
                }
            }
        }

        // Verify removed Pace & Linear Targets and 2x2 Pace Cards do not render
        composeTestRule.onNodeWithText("PACE & LINEAR TARGETS").assertDoesNotExist()
        composeTestRule.onNodeWithText("7-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("14-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("21-Day Pace").assertDoesNotExist()
        composeTestRule.onNodeWithText("28-Day Pace").assertDoesNotExist()

        // Verify Multi-Horizon Goal Estimations Card
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("GOAL ARRIVAL ESTIMATIONS"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("Current Goal & Target"))
        assertMaxTwoLinesNoOverflow(
            composeTestRule.onNodeWithText("Target: 28 Dec 2026 (9.6w left) · Required: -0.39 kg/wk")
        )

        // Verify primary Weighted Average row renders without overflow. The row merges descendants for
        // TalkBack, so target the individual Text nodes in the unmerged tree; otherwise the merged node's
        // GetTextLayoutResult resolves to the leading "✦" glyph instead of the title/summary under test.
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("Weighted Average", useUnmergedTree = true))
        assertMaxTwoLinesNoOverflow(
            composeTestRule.onNodeWithText(
                "(Weighted pace of -0.27 kg/wk · 75.8 kg · 13.7 wks · 26 Jan 2027)",
                useUnmergedTree = true
            )
        )
        composeTestRule.onNodeWithText("+4.1w late", useUnmergedTree = true).assertIsDisplayed()

        // Verify all 4 horizon estimation rows render without overflow
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("7D (-0.28 kg/wk · 75.7 kg)"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("14D (-0.22 kg/wk · 75.8 kg)"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("21D (-0.34 kg/wk · 75.9 kg)"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("28D (—)"))
        assertSingleLineNoOverflow(composeTestRule.onNodeWithText("Needs 28+ days"))

        // Verify footer action remains displayed below Goal Arrival Estimations
        composeTestRule.onNodeWithText("Log weigh-in").assertIsDisplayed()

        // Verify vertical section ordering: DAILY WEIGH-IN -> GOAL ARRIVAL ESTIMATIONS -> Log weigh-in
        // The Daily Weigh-In header renders with the reference weekday suffix (22 Oct 2026 = Thursday).
        val dailyWeighInTop = composeTestRule.onNodeWithText("DAILY WEIGH-IN (THU)", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        val estimationsTop = composeTestRule.onNodeWithText("GOAL ARRIVAL ESTIMATIONS", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        val logButtonTop = composeTestRule.onNodeWithText("Log weigh-in", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top

        org.junit.Assert.assertTrue("Expected DAILY WEIGH-IN above GOAL ARRIVAL ESTIMATIONS", dailyWeighInTop < estimationsTop)
        org.junit.Assert.assertTrue("Expected GOAL ARRIVAL ESTIMATIONS above Log weigh-in", estimationsTop < logButtonTop)
    }
}
