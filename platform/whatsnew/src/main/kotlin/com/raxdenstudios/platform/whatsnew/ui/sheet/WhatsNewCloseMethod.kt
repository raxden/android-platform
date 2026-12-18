package com.raxdenstudios.platform.whatsnew.ui.sheet

/** How the user closed the what's new sheet. Any of them marks the news as seen. */
internal enum class WhatsNewCloseMethod {

    /** The "Got it" button. */
    BUTTON,

    /** Dragged down or a tap outside the sheet. */
    SWIPE,

    /** The back button or gesture. */
    BACK,
}
