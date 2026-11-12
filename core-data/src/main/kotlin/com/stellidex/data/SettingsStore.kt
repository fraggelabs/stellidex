package com.stellidex.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

/** Appens inställningar på enheten (plats, lager). En enda fil för hela appen. */
internal val Context.settingsStore by preferencesDataStore(name = "settings")
