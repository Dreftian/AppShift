package com.talma.inventario.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class InventoryWithContainers(
    @Embedded val inventory: InventoryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "inventoryId",
    )
    val containers: List<ContainerEntity>,
)
