package com.stride.location

import android.app.Application
import com.baidu.location.LocationClient
import com.baidu.mapapi.CoordType
import com.baidu.mapapi.SDKInitializer
import com.stride.location.data.RouteStore
import com.stride.location.data.StridePrefs

class StrideApplication : Application() {

    lateinit var routeStore: RouteStore
        private set

    lateinit var prefs: StridePrefs
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        prefs = StridePrefs(this)
        routeStore = RouteStore(this)
        com.stride.location.util.StrideLogger.init(this)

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
