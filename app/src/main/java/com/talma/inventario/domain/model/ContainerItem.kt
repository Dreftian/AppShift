package com.talma.inventario.domain.model

data class ContainerItem(
    val id: String,
    val inventoryId: String,
    val flightType: FlightType = FlightType.LLEGADA,
    val code: String,
    val condition: ContainerCondition = ContainerCondition.BUEN_ESTADO,
    val photoPath: String? = null,
    val observation: String = "",
    val recordedAtMillis: Long = System.currentTimeMillis(),
)
