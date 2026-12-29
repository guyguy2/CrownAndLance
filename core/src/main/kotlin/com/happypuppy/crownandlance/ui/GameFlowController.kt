package com.happypuppy.crownandlance.ui

import com.happypuppy.crownandlance.sim.GamePhase

enum class ActiveModal {
    NONE,
    HELP,
    MUSTER,
    DIPLOMACY,
    BRIARWOOD,
    JOUST_PICKER,
    RAID_PICKER,
    MINIGAME_HUB,
    BATTLE_CONFIRM,
    BATTLE_RESULT,
    TURN_SUMMARY,
    PAUSED,
    SETTINGS,
    HALL_OF_FAME,
    ABOUT,
    RESET_SAVE_CONFIRM,
    VIGNETTE_RULES,
    VIGNETTE_RESULT,
}

data class NavigationState(
    val phase: GamePhase = GamePhase.TITLE,
    val phaseBeforePause: GamePhase = GamePhase.TITLE,
    val activeModal: ActiveModal = ActiveModal.NONE,
    val modalBeforePause: ActiveModal = ActiveModal.NONE,
)

data class NavigationResult(
    val state: NavigationState,
    val dismissVignetteResult: Boolean = false,
    val clearVignetteEngines: Boolean = false,
    val stopLoops: Boolean = false,
    val exitApp: Boolean = false,
)

/**
 * Pure-Kotlin navigation, pause, modal, and hardware BACK state machine (zero libGDX imports)
 * so pause/Settings/About/Abandon-Save/Vignette-Result transitions are 100% JVM-tested.
 */
object GameFlowController {

    fun isGameplayPhase(phase: GamePhase): Boolean =
        phase == GamePhase.REALM_MAP ||
            phase == GamePhase.VIGNETTE_JOUST ||
            phase == GamePhase.VIGNETTE_RAID ||
            phase == GamePhase.VIGNETTE_SIEGE ||
            phase == GamePhase.VIGNETTE_BALLISTA ||
            phase == GamePhase.VIGNETTE_BATTLE ||
            phase == GamePhase.VIGNETTE_ARCHERY

    /**
     * Keeps the active vignette (or realm map) visible behind the translucent Pause modal.
     */
    fun displayPhaseFor(phase: GamePhase, phaseBeforePause: GamePhase): GamePhase =
        if (phase == GamePhase.PAUSED) phaseBeforePause else phase

    fun openModal(state: NavigationState, modal: ActiveModal): NavigationState {
        if (modal == ActiveModal.PAUSED && state.phase != GamePhase.PAUSED) {
            return state.copy(
                phaseBeforePause = state.phase,
                modalBeforePause = state.activeModal,
                phase = GamePhase.PAUSED,
                activeModal = ActiveModal.PAUSED,
            )
        }
        return state.copy(activeModal = modal)
    }

    fun openSettings(state: NavigationState): NavigationState =
        state.copy(activeModal = ActiveModal.SETTINGS)

    fun openAbout(state: NavigationState): NavigationState =
        state.copy(activeModal = ActiveModal.ABOUT)

    fun requestResetSave(state: NavigationState): NavigationState =
        state.copy(activeModal = ActiveModal.RESET_SAVE_CONFIRM)

    /**
     * Clears the active campaign cleanly: if opened from Pause or an in-campaign phase,
     * moves phase back to TITLE while keeping SETTINGS open so closing Settings lands on TITLE.
     */
    fun confirmResetSave(state: NavigationState): NavigationResult {
        val nextPhase = if (state.phase == GamePhase.PAUSED || isGameplayPhase(state.phase) || state.phase == GamePhase.CORONATION) {
            GamePhase.TITLE
        } else {
            state.phase
        }
        return NavigationResult(
            state = NavigationState(
                phase = nextPhase,
                phaseBeforePause = GamePhase.TITLE,
                activeModal = ActiveModal.SETTINGS,
                modalBeforePause = ActiveModal.NONE,
            ),
            clearVignetteEngines = true,
        )
    }

    fun closeModal(state: NavigationState, hasCampaign: Boolean): NavigationResult = when {
        state.activeModal == ActiveModal.VIGNETTE_RESULT -> NavigationResult(
            state = state.copy(
                activeModal = ActiveModal.NONE,
                modalBeforePause = ActiveModal.NONE,
            ),
            dismissVignetteResult = true,
            clearVignetteEngines = true,
        )
        state.activeModal == ActiveModal.RESET_SAVE_CONFIRM -> NavigationResult(
            state = state.copy(activeModal = ActiveModal.SETTINGS),
        )
        state.activeModal == ActiveModal.PAUSED -> NavigationResult(
            state = resumeFromPause(state, hasCampaign),
        )
        state.phase == GamePhase.PAUSED -> {
            if (!hasCampaign) {
                NavigationResult(
                    state = NavigationState(phase = GamePhase.TITLE),
                    clearVignetteEngines = true,
                )
            } else {
                NavigationResult(
                    state = state.copy(activeModal = ActiveModal.PAUSED),
                )
            }
        }
        else -> NavigationResult(
            state = state.copy(activeModal = ActiveModal.NONE),
        )
    }

    fun resumeFromPause(state: NavigationState, hasCampaign: Boolean): NavigationState {
        if (!hasCampaign) {
            return NavigationState(phase = GamePhase.TITLE)
        }
        if (state.phase == GamePhase.PAUSED) {
            val restoredPhase = if (state.phaseBeforePause == GamePhase.PAUSED) {
                GamePhase.REALM_MAP
            } else {
                state.phaseBeforePause
            }
            val restoredModal = if (state.modalBeforePause == ActiveModal.PAUSED) {
                ActiveModal.NONE
            } else {
                state.modalBeforePause
            }
            return state.copy(
                phase = restoredPhase,
                activeModal = restoredModal,
                modalBeforePause = ActiveModal.NONE,
            )
        }
        return state.copy(activeModal = ActiveModal.NONE)
    }

    fun saveAndQuitToTitle(): NavigationResult = NavigationResult(
        state = NavigationState(phase = GamePhase.TITLE),
        clearVignetteEngines = true,
    )

    fun dismissVignetteResult(hasVictory: Boolean): NavigationResult = NavigationResult(
        state = NavigationState(
            phase = if (hasVictory) GamePhase.CORONATION else GamePhase.REALM_MAP,
        ),
        dismissVignetteResult = true,
        clearVignetteEngines = true,
    )

    fun onSystemPause(state: NavigationState): NavigationState {
        if (!isGameplayPhase(state.phase)) return state
        return state.copy(
            phaseBeforePause = state.phase,
            modalBeforePause = if (state.activeModal == ActiveModal.PAUSED) state.modalBeforePause else state.activeModal,
            phase = GamePhase.PAUSED,
            activeModal = ActiveModal.PAUSED,
        )
    }

    fun handleBackKey(state: NavigationState, hasCampaign: Boolean): NavigationResult = when {
        state.activeModal != ActiveModal.NONE -> closeModal(state, hasCampaign)
        isGameplayPhase(state.phase) -> NavigationResult(
            state = onSystemPause(state),
            stopLoops = true,
        )
        state.phase == GamePhase.PAUSED -> {
            if (!hasCampaign) {
                NavigationResult(
                    state = NavigationState(phase = GamePhase.TITLE),
                    clearVignetteEngines = true,
                )
            } else {
                NavigationResult(state = state.copy(activeModal = ActiveModal.PAUSED))
            }
        }
        state.phase == GamePhase.CAMPAIGN_SETUP || state.phase == GamePhase.CORONATION -> NavigationResult(
            state = NavigationState(phase = GamePhase.TITLE),
        )
        state.phase == GamePhase.TITLE -> NavigationResult(
            state = state,
            exitApp = true,
        )
        else -> NavigationResult(state = state)
    }
}
