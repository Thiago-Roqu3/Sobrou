package com.sobrou.app

import android.app.Application
import com.sobrou.app.data.local.SobrouDatabase
import com.sobrou.app.data.preferences.UserPreferences

open class SobrouApplication : Application() {
    open val database by lazy { SobrouDatabase.open(this) }
    val preferences by lazy { UserPreferences(this) }
}
