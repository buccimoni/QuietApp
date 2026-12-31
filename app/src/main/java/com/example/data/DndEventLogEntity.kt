package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dnd_event_logs")
data class DndEventLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val packageName: String,
    val appLabel: String,
    val eventType: String,
    val dndMode: String,
    val detail: String = ""
)
