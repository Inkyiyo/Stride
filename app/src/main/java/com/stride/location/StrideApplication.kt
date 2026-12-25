package com.stride.location

import android.app.Application
import com.baidu.location.LocationClient
import com.baidu.mapapi.CoordType
import com.baidu.mapapi.SDKInitializer
import com.stride.location.data.StrideDatabase
import com.stride.location.data.StridePrefs

class StrideApplication : Application() {

    lateinit var database: StrideDatabase
        private set

    lateinit var prefs: StridePrefs
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        prefs = StridePrefs(this)
        database = StrideDatabase.getInstance(this)

        // Baidu Map & Location SDK privacy agreement must be set before initialization
        SDKInitializer.setAgreePrivacy(this, true)
        LocationClient.setAgreePrivacy(true)
        SDKInitializer.initialize(this)
        SDKInitializer.setCoordType(CoordType.BD09LL)
    }

    companion object {
        @Volatile
        lateinit var instance: StrideApplication
            private set
    }
}
