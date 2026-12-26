package com.talma.inventario.data.local

import androidx.room.Embedded

data class ContainerWithAirlineRow(
    val airline: String,
    @Embedded val container: ContainerEntity,
)
