package net.marios271.material_island

import android.app.Application
import net.marios271.material_island.core.IslandController
import net.marios271.material_island.core.SettingsRepository

class MaterialIslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        IslandController.start()
    }
}
