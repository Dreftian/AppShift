package com.talma.inventario.data.mapper

import com.talma.inventario.data.local.ContainerEntity
import com.talma.inventario.data.local.ContainerWithAirlineRow
import com.talma.inventario.data.local.InventoryEntity
import com.talma.inventario.data.local.InventoryWithContainers
import com.talma.inventario.domain.model.Airline
import com.talma.inventario.domain.model.ContainerCondition
import com.talma.inventario.domain.model.ContainerItem
import com.talma.inventario.domain.model.FlightType
import com.talma.inventario.domain.model.Inventory

fun ContainerEntity.toDomain(): ContainerItem = ContainerItem(
    id = id,
    inventoryId = inventoryId,
    flightType = FlightType.fromStored(flightType),
    code = code,
    condition = ContainerCondition.fromStored(condition),
    photoPath = photoPath,
    observation = observation,
    recordedAtMillis = recordedAtMillis,
)

fun ContainerItem.toEntity(): ContainerEntity = ContainerEntity(
    id = id,
    inventoryId = inventoryId,
    flightType = flightType.name,
    code = code,
    condition = condition.name,
    photoPath = photoPath,
    observation = observation,
    recordedAtMillis = recordedAtMillis,
)

fun InventoryEntity.toDomain(containers: List<ContainerItem> = emptyList()): Inventory = Inventory(
    id = id,
    airline = Airline.fromNameOrDefault(airline),
    dateTimeMillis = dateTimeMillis,
    notes = notes,
    containers = containers,
    updatedAtMillis = updatedAtMillis,
)

fun Inventory.toEntity(): InventoryEntity = InventoryEntity(
    id = id,
    airline = airline.name,
    dateTimeMillis = dateTimeMillis,
    notes = notes,
    updatedAtMillis = updatedAtMillis,
)

fun InventoryWithContainers.toDomain(): Inventory {
    val sortedContainers = containers
        .sortedBy { it.recordedAtMillis }
        .map { it.toDomain() }
    return inventory.toDomain(containers = sortedContainers)
}

fun ContainerWithAirlineRow.toDomainPair(): Pair<Airline, ContainerItem> =
    Airline.fromNameOrDefault(airline) to container.toDomain()
