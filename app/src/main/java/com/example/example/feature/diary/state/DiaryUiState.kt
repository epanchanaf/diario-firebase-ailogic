package com.example.example.feature.diary.state

/** State consumed by the diary Compose screens. Business state stays outside UI files. */
data class DiaryUiState(
    val isBusy: Boolean = false,
    val message: String? = null,
)
