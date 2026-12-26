package com.talma.inventario.domain.model

data class Inventory(
    val id: String,
    val airline: Airline,
    val dateTimeMillis: Long,
    val notes: String = "",
    val containers: List<ContainerItem> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
) {
    val totalCount: Int get() = containers.size
    val goodCount: Int get() = containers.count { it.condition == ContainerCondition.BUEN_ESTADO }
    val damagedCount: Int get() = containers.count { it.condition == ContainerCondition.MAL_ESTADO }
    val photoCount: Int get() = containers.count { !it.photoPath.isNullOrBlank() }
}
