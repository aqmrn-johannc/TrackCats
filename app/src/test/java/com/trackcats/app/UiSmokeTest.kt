package com.trackcats.app

import com.trackcats.app.core.GameClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.trackcats.app.core.Roller
import com.trackcats.app.data.Store
import com.trackcats.app.data.UserState
import com.trackcats.app.ui.Changelog
import com.trackcats.app.work.Alerts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Opens every screen with real bundled data to catch crashes; it does not judge how things look. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1500dp-xxhdpi")
class UiSmokeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun everyScreenOpens() {
        // First launch shows the introduction.
        rule.onNodeWithText("Welcome to TrackCats").assertIsDisplayed()
        rule.onNodeWithText("Skip").performClick()
        rule.onNodeWithText("Let's find your seed").assertIsDisplayed()
        assertTrue(Store.user.value.tutorialDone)
        // A new player is not shown the update notes on top of the introduction.
        assertEquals(Changelog.latest.code, Store.user.value.lastSeenVersion)

        // Wizard: choose the first open banner, then the roll entry step appears.
        rule.onNodeWithText("Find my seed").performClick()
        rule.onNodeWithText("Which banner did you roll on?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performScrollTo().performClick()

        // With a seed saved, the roll list appears and "I rolled" advances it.
        val today = GameClock.gameDay()
        val game = Store.game.value
        Store.update(ctx) { UserState(seed = 123456789, tutorialDone = true, tickets = 20, catFood = 3000, platTickets = 1, legendTickets = 1) }
        rule.waitForIdle()
        // Someone updating from an older version sees the update notes once.
        rule.onNodeWithText("What's new in ${Changelog.latest.name}").assertIsDisplayed()
        rule.onNodeWithText("Got it").performClick()
        rule.waitForIdle()
        assertEquals(Changelog.latest.code, Store.user.value.lastSeenVersion)
        rule.onNodeWithText("Your next rolls").assertIsDisplayed()
        // The clock and the carousel of open banners sit above the roll list.
        rule.onNodeWithText("Open right now").assertIsDisplayed()
        rule.onNodeWithText("Philippine time", substring = true).assertIsDisplayed()
        val banner = com.trackcats.app.ui.selectedBanner(game, Store.user.value, today)
        if (banner != null) {
            val expected = Roller.rollOne(game.pool(banner), 123456789, -1)
            rule.onNodeWithText("I rolled").performClick()
            rule.onNodeWithText("What did you roll?").assertIsDisplayed()
            rule.onNodeWithText("Yes, that's what I got").performClick()
            rule.waitForIdle()
            assertEquals(expected.seedAfter.toLong() and 0xFFFFFFFFL, Store.user.value.seed)
            assertEquals(expected.catId, Store.user.value.lastCat)
            assertTrue(Store.user.value.seedConfirmed)
            assertEquals(19, Store.user.value.tickets)
        }

        // Tapping a cat opens its details.
        if (banner != null) {
            val next = Roller.rollOne(game.pool(banner), Store.user.value.seedInt!!, Store.user.value.lastCat)
            rule.onAllNodesWithText(game.name(next.catId)).onFirst().performClick()
            rule.onNodeWithText("Where to get it").assertIsDisplayed()
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()
        }
        // The guaranteed-draw card (or its "not on this banner" note) and the pull-up track table tab are on the Rolls tab.
        rule.onNodeWithText("Track table").assertIsDisplayed().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Track A").assertIsDisplayed()
        rule.onNodeWithText("Track table").performClick()
        rule.waitForIdle()
        Store.update(ctx) { it.copy(advanced = true, themeColor = 0xFF1C7ED6.toInt()) }
        rule.waitForIdle()

        // Calendar on the Banners tab, set progress on My cats; both return to their default view.
        rule.onAllNodesWithText("Banners").onFirst().performClick()
        rule.onNodeWithText("Calendar").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Open now").onFirst().assertExists()
        rule.onNodeWithText("Compare").performClick()
        rule.onAllNodesWithText("My cats").onFirst().performClick()
        rule.onNodeWithText("Sets").performClick()
        rule.waitForIdle()
        rule.onAllNodesWithText("Ubers ", substring = true).onFirst().assertExists()
        rule.onNodeWithText("Cats").performClick()
        rule.onNodeWithText("Mark all ", substring = true).assertExists()
        rule.waitForIdle()

        for (tab in listOf("Banners" to "Compare banners", "Plan" to "What you have", "My cats" to "Any rarity", "More" to "My seed")) {
            rule.onAllNodesWithText(tab.first).onFirst().performClick()
            rule.waitForIdle()
            rule.onNodeWithText(tab.second).assertIsDisplayed()
        }

        // Pages reached from More.
        rule.onNodeWithText("Open history").performScrollTo().performClick()
        rule.onNodeWithText("Undo latest entry").assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(123456789L, Store.user.value.seed)
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("What do these words mean?").performScrollTo().performClick()
        rule.onNodeWithText("Seed").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Back").performScrollTo().performClick()
        rule.onNodeWithText("Dark").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("dark", Store.user.value.darkMode)
        rule.onNodeWithText("Change theme colour").performScrollTo().performClick()
        rule.onNodeWithText("Use this colour").assertIsDisplayed()
        rule.onNodeWithText("Back to the standard orange").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(null, Store.user.value.themeColor)
        rule.onNodeWithText("What's new").performScrollTo().performClick()
        rule.onNodeWithText("Version ${Changelog.latest.name}", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Back").performScrollTo().performClick()
        rule.onNodeWithText("My rolls stopped matching").performScrollTo().performClick()
        rule.onNodeWithText("Add at least 2 cats").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun updateLogMatchesTheBuild() {
        assertEquals(BuildConfig.VERSION_NAME, Changelog.latest.name)
        assertEquals(BuildConfig.VERSION_CODE, Changelog.latest.code)
    }

    @Test
    fun alertsOnlyFireForNewBannersAndWishlistCats() {
        val game = Store.game.value
        val today = LocalDate.parse(game.data.fetched)
        val banner = game.ticketBanners(today).first()
        val wanted = Roller.simulate(game.pool(banner), 42, -1, 3).last().catId
        val user = UserState(seed = 42, wishlist = setOf(wanted))
        val (first, afterFirst) = Alerts.evaluate(game, user, today)
        // First run: banners are recorded silently, but the wishlist cat three rolls away is reported.
        assertTrue(first.none { it.title.startsWith("New banner") })
        assertTrue(first.any { it.title.contains(game.name(wanted)) })
        // Second run with nothing changed stays quiet.
        val (second, _) = Alerts.evaluate(game, afterFirst, today)
        assertTrue(second.isEmpty())
        // A banner the app has not seen before produces one note.
        val (third, _) = Alerts.evaluate(game, afterFirst.copy(seenEvents = afterFirst.seenEvents - banner.k), today)
        assertEquals(1, third.count { it.title.startsWith("New banner") })
    }
}
