package com.example.example.feature.diary.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

enum class Sentiment(val emoji: String, val label: String) {
    VERY_POSITIVE("😄", "Muy positivo"),
    POSITIVE("😊", "Positivo"),
    NEUTRAL("😐", "Neutral"),
    NEGATIVE("😔", "Negativo"),
    VERY_NEGATIVE("😢", "Muy negativo"),
    MIXED("🤔", "Mixto");

    companion object {
        fun parse(value: String): Sentiment =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: NEUTRAL
    }
}

@Entity(tableName = "entries")
data class DiaryEntry(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long? = null,
    val title: String = "",
    val content: String,
    val audioPath: String? = null,
    /** Pipe-delimited paths. Media is kept in private app storage. */
    val imagePaths: String = "",
    val sentiment: String = Sentiment.NEUTRAL.name,
    val tags: String = "",
    val aiSummary: String? = null,
)
