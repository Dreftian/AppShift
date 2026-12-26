package com.talma.inventario.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "containers",
    foreignKeys = [
        ForeignKey(
            entity = InventoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["inventoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["inventoryId"]),
        Index(value = ["code"]),
    ],
)
data class ContainerEntity(
    @PrimaryKey val id: String,
    val inventoryId: String,
    val flightType: String,
    val code: String,
    val condition: String,
    val photoPath: String?,
    val observation: String,
    val recordedAtMillis: Long,
)
