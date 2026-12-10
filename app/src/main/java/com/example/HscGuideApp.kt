package com.example

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.example.data.GuideRepository

class HscGuideApp : Application() {

    val repository: GuideRepository by lazy { GuideRepository(this) }

    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(repository.themeMode.value.nightMode)
    }
}
