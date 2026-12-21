package com.dnledger.dnledger

import android.app.Application

class DNledgerApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
