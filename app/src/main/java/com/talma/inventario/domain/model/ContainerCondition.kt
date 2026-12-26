package com.talma.inventario.domain.model

enum class ContainerCondition(val label: String) {
    BUEN_ESTADO("Buen estado"),
    MAL_ESTADO("Mal estado");

    val isDamaged: Boolean get() = this == MAL_ESTADO

    companion object {
        fun fromStored(value: String?): ContainerCondition =
            entries.firstOrNull { it.name == value || it.label.equals(value, ignoreCase = true) } ?: BUEN_ESTADO
    }
}
