package com.gust4av033.appcopilotomoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FavoriteDestinationsTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun clear() {
        FavoriteDestinations.forget(context)
    }

    @Test fun togglePersistsNewestFirstAndRemovesOnSecondToggle() {
        val first = TargetDestination("Plaza Central", 13.69, -89.21)
        val second = TargetDestination("Taller", 13.70, -89.22)

        assertEquals(listOf(first), FavoriteDestinations.toggle(context, first))
        assertEquals(listOf(second, first), FavoriteDestinations.toggle(context, second))
        assertTrue(FavoriteDestinations.contains(FavoriteDestinations.list(context), first))

        assertEquals(listOf(first), FavoriteDestinations.toggle(context, second))
        assertFalse(FavoriteDestinations.contains(FavoriteDestinations.list(context), second))
        assertEquals(listOf(first), FavoriteDestinations.list(context))
    }

    @Test fun samePointIgnoresLabelCaseButNotCoordinates() {
        val favorite = TargetDestination("Café Central", 13.72, -89.22)
        FavoriteDestinations.toggle(context, favorite)

        assertTrue(FavoriteDestinations.contains(
            FavoriteDestinations.list(context),
            TargetDestination("café central", 13.72, -89.22)))
        assertFalse(FavoriteDestinations.contains(
            FavoriteDestinations.list(context),
            TargetDestination("Café Central", 13.73, -89.22)))
    }
}
