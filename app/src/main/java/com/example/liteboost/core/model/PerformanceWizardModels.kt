package com.example.liteboost.core.model

enum class WizardStepId {
    ANIMATION_SCALES,
    DATA_SAVER,
    LIVE_WALLPAPER,
    LITE_APPS
}

data class AnimationScaleSnapshot(
    val devOptionsEnabled: Boolean,
    val windowScale: Float,
    val transitionScale: Float,
    val animatorScale: Float
) {
    val allRecommended: Boolean
        get() = windowScale <= 0.5f && transitionScale <= 0.5f && animatorScale <= 0.5f
}

enum class DataSaverState {
    ENABLED,
    WHITELISTED,
    DISABLED,
    UNAVAILABLE
}

data class LiveWallpaperState(
    val isLiveWallpaperActive: Boolean,
    val serviceName: String? = null
)

data class LiteAppRecommendation(
    val heavyPackage: String,
    val heavyAppName: String,
    val litePackage: String,
    val liteAppName: String,
    val liteInstalled: Boolean
)

enum class StepVerificationState {
    NOT_EVALUATED,
    NOT_CHANGED_YET,
    CHANGED_VERIFIED,
    ALREADY_RECOMMENDED,
    SKIPPED
}

data class WizardLiveReadings(
    val animations: AnimationScaleSnapshot,
    val dataSaver: DataSaverState,
    val liveWallpaper: LiveWallpaperState,
    val liteRecommendations: List<LiteAppRecommendation>
)

data class WizardPersistedProgress(
    val currentStepIndex: Int = 0,
    val skippedSteps: Set<WizardStepId> = emptySet(),
    val verifiedSteps: Set<WizardStepId> = emptySet()
)
