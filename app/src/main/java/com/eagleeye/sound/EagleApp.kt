package com.eagleeye.sound

import android.app.Application
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.data.Store
import com.eagleeye.sound.system.ConnectionService
import com.eagleeye.sound.system.ControlWidget

class EagleApp : Application() {
    lateinit var store: Store
        private set
    lateinit var ble: BleManager
        private set

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        ble = BleManager(this, store)
        ControlWidget.update(this, ble.state.value) // replace stale buttons after a restart
        ble.onChanged = { state ->
            ControlWidget.update(this, state)
            ConnectionService.sync(this, state)
        }
    }
}
