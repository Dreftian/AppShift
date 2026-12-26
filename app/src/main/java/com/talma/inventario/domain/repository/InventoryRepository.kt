package com.talma.inventario.domain.repository

import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.Inventory
import kotlinx.coroutines.flow.Flow

interface InventoryRepository {
    fun observeAllInventories(): Flow<List<Inventory>>
    fun observeInventory(inventoryId: String): Flow<Inventory?>
    fun observeAllContainers(): Flow<List<Pair<Airline, ContainerItem>>>
    suspend fun getInventory(inventoryId: String): Inventory?
    suspend fun saveInventory(inventory: Inventory)
    suspend fun deleteInventory(inventoryId: String)
    suspend fun upsertContainer(container: ContainerItem)
    suspend fun deleteContainer(containerId: String)
    suspend fun seedSampleIfEmpty()
    suspend fun loadSampleInventories()
}
