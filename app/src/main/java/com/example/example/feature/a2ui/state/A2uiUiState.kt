package com.example.example.feature.a2ui.state

data class A2uiUiState(
    val prompt: String = "Muestra mis entradas recientes",
    val error: String? = null,
    val isLoading: Boolean = false,
)
