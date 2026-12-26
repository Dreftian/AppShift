package com.talma.inventario.data.repository

import androidx.room.withTransaction
import com.talma.inventario.data.local.AppDatabase
import com.talma.inventario.data.mapper.toDomain
import com.talma.inventario.data.mapper.toDomainPair
import com.talma.inventario.data.mapper.toEntity
import com.talma.inventario.data.storage.PhotoStorage
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.model.Inventory
import com.talma.inventario.domain.repository.InventoryRepository
import com.talma.inventario.domain.util.DateTimeUtils
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomInventoryRepository(
    private val database: AppDatabase,
    private val photoStorage: PhotoStorage,
) : InventoryRepository {
    private val dao = database.inventoryDao()

    override fun observeAllInventories(): Flow<List<Inventory>> =
        dao.observeAllInventoriesWithContainers().map { list ->
            list.map { it.toDomain() }
        }

    override fun observeInventory(inventoryId: String): Flow<Inventory?> =
        dao.observeInventoryWithContainers(inventoryId).map { it?.toDomain() }

    override fun observeAllContainers(): Flow<List<Pair<Airline, ContainerItem>>> =
        dao.observeAllContainersWithAirline().map { rows ->
            rows.map { it.toDomainPair() }
        }

    override suspend fun getInventory(inventoryId: String): Inventory? =
        dao.getInventoryWithContainers(inventoryId)?.toDomain()

    override suspend fun saveInventory(inventory: Inventory) {
        val now = DateTimeUtils.nowMillis()
        database.withTransaction {
            dao.upsertInventory(inventory.copy(updatedAtMillis = now).toEntity())
            if (inventory.containers.isNotEmpty()) {
                dao.upsertContainers(inventory.containers.map { it.toEntity() })
            }
        }
    }

    override suspend fun deleteInventory(inventoryId: String) {
        val photoPaths = dao.getPhotoPathsForInventory(inventoryId)
        dao.deleteInventoryById(inventoryId)
        photoPaths.forEach { photoStorage.deletePhoto(it) }
    }

    override suspend fun upsertContainer(container: ContainerItem) {
        val previousPhotoPath = dao.getContainerById(container.id)?.photoPath
        val now = DateTimeUtils.nowMillis()
        database.withTransaction {
            dao.upsertContainer(container.toEntity())
            dao.touchInventoryUpdatedAt(container.inventoryId, now)
        }
        if (!previousPhotoPath.isNullOrBlank() && previousPhotoPath != container.photoPath) {
            photoStorage.deletePhoto(previousPhotoPath)
        }
    }

    override suspend fun deleteContainer(containerId: String) {
        val existing = dao.getContainerById(containerId) ?: return
        val now = DateTimeUtils.nowMillis()
        database.withTransaction {
            dao.deleteContainerById(containerId)
            dao.touchInventoryUpdatedAt(existing.inventoryId, now)
        }
        photoStorage.deletePhoto(existing.photoPath)
    }

    override suspend fun seedSampleIfEmpty() {
        // No-op: la aplicación inicia limpia; usar loadSampleInventories() desde el menú.
    }

    override suspend fun loadSampleInventories() {
        val now = DateTimeUtils.nowMillis()
        val samples = buildSampleInventories(now)
        database.withTransaction {
            dao.upsertInventories(samples.map { it.toEntity() })
            dao.upsertContainers(samples.flatMap { inv -> inv.containers.map { it.toEntity() } })
        }
    }

    private fun buildSampleInventories(now: Long): List<Inventory> {
        val hourMs = TimeUnit.HOURS.toMillis(1)
        val minuteMs = TimeUnit.MINUTES.toMillis(1)
        val dayMs = TimeUnit.DAYS.toMillis(1)

        val acTime = now - 2 * hourMs
        val klTime = now - dayMs - 3 * hourMs
        val afTime = now - 2 * dayMs - hourMs
        val dlTime = now - 3 * dayMs - 4 * hourMs

        return listOf(
            Inventory(
                id = "sample-inv-ac",
                airline = Airline.AIR_CANADA,
                dateTimeMillis = acTime,
                notes = "Turno mañana - Plataforma internacional LIM",
                updatedAtMillis = now,
                containers = listOf(
                    ContainerItem(
                        id = "sample-uld-ac-1",
                        inventoryId = "sample-inv-ac",
                        flightType = FlightType.LLEGADA,
                        code = "DPE89773R7",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Sello íntegro y sin abolladuras visibles.",
                        recordedAtMillis = acTime + 5 * minuteMs,
                    ),
                    ContainerItem(
                        id = "sample-uld-ac-2",
                        inventoryId = "sample-inv-ac",
                        flightType = FlightType.SALIDA,
                        code = "PMC12345AC",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Pallet asegurado con malla reglamentaria.",
                        recordedAtMillis = acTime + 12 * minuteMs,
                    ),
                    ContainerItem(
                        id = "sample-uld-ac-3",
                        inventoryId = "sample-inv-ac",
                        flightType = FlightType.LLEGADA,
                        code = "AKE44812AC",
                        condition = ContainerCondition.MAL_ESTADO,
                        observation = "Abolladura en panel lateral izquierdo y cierre flojo.",
                        recordedAtMillis = acTime + 20 * minuteMs,
                    ),
                ),
            ),
            Inventory(
                id = "sample-inv-kl",
                airline = Airline.KLM,
                dateTimeMillis = klTime,
                notes = "Vuelo KL743 / KL744 - Inspección estándar",
                updatedAtMillis = now,
                containers = listOf(
                    ContainerItem(
                        id = "sample-uld-kl-1",
                        inventoryId = "sample-inv-kl",
                        flightType = FlightType.LLEGADA,
                        code = "AKE96705KL",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Estructura en óptimas condiciones.",
                        recordedAtMillis = klTime + 6 * minuteMs,
                    ),
                    ContainerItem(
                        id = "sample-uld-kl-2",
                        inventoryId = "sample-inv-kl",
                        flightType = FlightType.SALIDA,
                        code = "PAG30914KL",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Sin observaciones.",
                        recordedAtMillis = klTime + 14 * minuteMs,
                    ),
                ),
            ),
            Inventory(
                id = "sample-inv-af",
                airline = Airline.AIR_FRANCE,
                dateTimeMillis = afTime,
                notes = "Control rampa bodega delantera",
                updatedAtMillis = now,
                containers = listOf(
                    ContainerItem(
                        id = "sample-uld-af-1",
                        inventoryId = "sample-inv-af",
                        flightType = FlightType.LLEGADA,
                        code = "AKE13975AF",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Limpieza y lona conformes.",
                        recordedAtMillis = afTime + 8 * minuteMs,
                    ),
                    ContainerItem(
                        id = "sample-uld-af-2",
                        inventoryId = "sample-inv-af",
                        flightType = FlightType.SALIDA,
                        code = "AKX55210AF",
                        condition = ContainerCondition.MAL_ESTADO,
                        observation = "Fisura en riel inferior; reportado a mantenimiento.",
                        recordedAtMillis = afTime + 18 * minuteMs,
                    ),
                ),
            ),
            Inventory(
                id = "sample-inv-dl",
                airline = Airline.DELTA_AIRLINES,
                dateTimeMillis = dlTime,
                notes = "Turno noche - Carga prioritaria",
                updatedAtMillis = now,
                containers = listOf(
                    ContainerItem(
                        id = "sample-uld-dl-1",
                        inventoryId = "sample-inv-dl",
                        flightType = FlightType.LLEGADA,
                        code = "AKY17302DL",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Identificación legible y puertas operativas.",
                        recordedAtMillis = dlTime + 7 * minuteMs,
                    ),
                    ContainerItem(
                        id = "sample-uld-dl-2",
                        inventoryId = "sample-inv-dl",
                        flightType = FlightType.SALIDA,
                        code = "AKE81234DL",
                        condition = ContainerCondition.BUEN_ESTADO,
                        observation = "Listo para embarque.",
                        recordedAtMillis = dlTime + 15 * minuteMs,
                    ),
                ),
            ),
        )
    }
}
