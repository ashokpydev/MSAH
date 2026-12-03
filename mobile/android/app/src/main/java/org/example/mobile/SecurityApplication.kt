package org.example.mobile

import android.app.Application
import org.example.mobile.di.AppContainer

class SecurityApplication : Application() {
    val container: AppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        AppContainer(this)
    }
}
