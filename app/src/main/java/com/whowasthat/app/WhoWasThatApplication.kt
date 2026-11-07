package com.whowasthat.app

import android.app.Application
import androidx.room.Room

class WhoWasThatApplication : Application() {
    internal val database by lazy {
        Room.databaseBuilder(this, NumberDatabase::class.java, "whowasthat.db").build()
    }
}
