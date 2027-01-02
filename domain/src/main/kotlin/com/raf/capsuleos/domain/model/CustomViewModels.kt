package com.raf.capsuleos.domain.model

/**
 * Curated icon identifiers selectable for the user's Custom View horizontal pill.
 */
enum class CustomViewIconKind {
    STAR,
    BOLT,
    BOOKMARK,
    LINK,
    ROCKET,
    HEART,
    EVENT,
    NOTE,
    WALLET,
    PIN,
    HOME,
    WORK,
    MUSIC,
    COFFEE,
    CODE,
    SHIELD,
}

/**
 * Supported interactive actions attached to buttons inside the expanded Custom View card.
 */
enum class CustomViewActionType {
    OPEN_LINK,
    OPEN_APP,
    COPY_TEXT,
    SHARE_TEXT,
}

/**
 * User-defined action button rendered inside the expanded Custom View capsule card.
 *
 * @property id Stable identifier for editing and Compose keys.
 * @property label Button text shown on the card.
 * @property actionType Execution behavior when tapped.
 * @property targetValue URL, Android package name, or text payload depending on [actionType].
 */
data class CustomViewActionButton(
    val id: String,
    val label: String,
    val actionType: CustomViewActionType = CustomViewActionType.OPEN_LINK,
    val targetValue: String = "",
)

/**
 * Persisted configuration for the user's single customizable capsule view (State 2 pill + State 3 card).
 *
 * @property enabled Enables showing the custom view inside the horizontal swipe carousel.
 * @property pillIcon Icon rendered on the left wing of the horizontal pill.
 * @property pillText Compact text rendered on the right wing of the horizontal pill.
 * @property expandedTitle Headline shown inside the fully expanded card.
 * @property expandedBody Optional body text shown inside the fully expanded card.
 * @property imagePath Optional internal app-private file path to a persisted banner image.
 * @property actions Up to [MAX_ACTION_BUTTONS] interactive action buttons.
 */
data class CustomViewConfig(
    val enabled: Boolean = false,
    val pillIcon: CustomViewIconKind = CustomViewIconKind.STAR,
    val pillText: String = "",
    val expandedTitle: String = "",
    val expandedBody: String = "",
    val imagePath: String? = null,
    val actions: List<CustomViewActionButton> = emptyList(),
) {
    companion object {
        const val MAX_ACTION_BUTTONS = 3
    }
}
