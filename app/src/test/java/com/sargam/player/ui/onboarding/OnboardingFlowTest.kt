package com.sargam.player.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class OnboardingFlowTest {

    @Test
    fun signInSuccess_advancesToArtistPickerPreferences_neverReturnsToName() {
        var step = OnboardingStep.NAME
        step = OnboardingFlow.nextAfterName()
        assertEquals(OnboardingStep.CONNECT_ACCOUNT, step)

        // Sign in succeeds -> moves forward to artist picker / preferences
        step = OnboardingFlow.nextAfterSignIn()
        assertEquals(OnboardingStep.PREFERENCES, step)
        assertNotEquals(OnboardingStep.NAME, step)
    }

    @Test
    fun notNow_advancesToArtistPickerPreferences_neverReturnsToName() {
        var step = OnboardingStep.NAME
        step = OnboardingFlow.nextAfterName()
        assertEquals(OnboardingStep.CONNECT_ACCOUNT, step)

        step = OnboardingFlow.nextAfterNotNow()
        assertEquals(OnboardingStep.PREFERENCES, step)
    }

    @Test
    fun backFromSignIn_returnsToConnectAccountScreen() {
        assertEquals(OnboardingStep.CONNECT_ACCOUNT, OnboardingFlow.stepAfterSignInBack())
    }
}
