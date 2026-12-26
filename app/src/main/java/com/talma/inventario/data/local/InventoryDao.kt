package com.talma.inventario.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    @Transaction
    @Query("SELECT * FROM inventories ORDER BY dateTimeMillis DESC")
    fun observeAllInventoriesWithContainers(): Flow<List<InventoryWithContainers>>

    @Transaction
    @Query("SELECT * FROM inventories WHERE id = :inventoryId LIMIT 1")
    fun observeInventoryWithContainers(inventoryId: String): Flow<InventoryWithContainers?>

    @Transaction
    @Query("SELECT * FROM inventories WHERE id = :inventoryId LIMIT 1")
    suspend fun getInventoryWithContainers(inventoryId: String): InventoryWithContainers?

    @Query(
        "SELECT i.airline AS airline, c.* " +
            "FROM containers c " +
            "INNER JOIN inventories i ON i.id = c.inventoryId " +
            "ORDER BY i.dateTimeMillis DESC, c.recordedAtMillis ASC",
    )
    fun observeAllContainersWithAirline(): Flow<List<ContainerWithAirlineRow>>

    @Query("SELECT * FROM containers WHERE id = :containerId LIMIT 1")
    suspend fun getContainerById(containerId: String): ContainerEntity?

    @Query("SELECT photoPath FROM containers WHERE inventoryId = :inventoryId AND photoPath IS NOT NULL")
    suspend fun getPhotoPathsForInventory(inventoryId: String): List<String>

    @Query("SELECT COUNT(*) FROM inventories")
    suspend fun countInventories(): Int

    @Upsert
    suspend fun upsertInventory(entity: InventoryEntity)

    @Upsert
    suspend fun upsertInventories(entities: List<InventoryEntity>)

    @Upsert
    suspend fun upsertContainer(entity: ContainerEntity)

    @Upsert
    suspend fun upsertContainers(entities: List<ContainerEntity>)

    @Query("UPDATE inventories SET updatedAtMillis = :updatedAtMillis WHERE id = :inventoryId")
    suspend fun touchInventoryUpdatedAt(inventoryId: String, updatedAtMillis: Long)

    @Query("DELETE FROM inventories WHERE id = :inventoryId")
    suspend fun deleteInventoryById(inventoryId: String)

    @Query("DELETE FROM containers WHERE id = :containerId")
    suspend fun deleteContainerById(containerId: String)
}
