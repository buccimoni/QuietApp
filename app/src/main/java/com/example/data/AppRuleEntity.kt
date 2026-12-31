package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_rules")
data class AppRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val isEnabled: Boolean = true,
    /** Null means inherit global default DndMode. */
    val dndModeOverride: String? = null,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)
