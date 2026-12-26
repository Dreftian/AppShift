package com.talma.inventario

import android.app.Application
import com.talma.inventario.data.local.AppDatabase
import com.talma.inventario.data.repository.RoomInventoryRepository
import com.talma.inventario.data.storage.PhotoStorage
import com.talma.inventario.domain.repository.InventoryRepository
import com.talma.inventario.pdf.ReportExporter
import com.talma.inventario.ui.settings.AppPreferences
import com.talma.inventario.update.AppUpdater

class TalmaApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val photoStorage: PhotoStorage by lazy { PhotoStorage(this) }
    val repository: InventoryRepository by lazy { RoomInventoryRepository(database, photoStorage) }
    val reportExporter: ReportExporter by lazy { ReportExporter(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val updater: AppUpdater by lazy { AppUpdater(this) }
}
