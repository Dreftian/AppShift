package com.talma.inventario.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "inventories",
    indices = [
        Index(value = ["dateTimeMillis"]),
    ],
)
data class InventoryEntity(
    @PrimaryKey val id: String,
    val airline: String,
    val dateTimeMillis: Long,
    val notes: String,
    val updatedAtMillis: Long,
)
