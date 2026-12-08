package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.NumberRadix
import com.example.model.SimulationSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sim8051_prefs")

data class SimulatorPrefs(
  val darkTheme: Boolean = true,
  val radix: NumberRadix = NumberRadix.HEX,
  val speed: SimulationSpeed = SimulationSpeed.MEDIUM,
  val lastCode: String? = null,
)

class PreferencesRepository(private val context: Context) {
  private object Keys {
    val DARK_THEME = booleanPreferencesKey("dark_theme")
    val RADIX = stringPreferencesKey("radix")
    val SPEED = stringPreferencesKey("speed")
    val LAST_CODE = stringPreferencesKey("last_code")
  }

  val prefsFlow: Flow<SimulatorPrefs> = context.dataStore.data.map { prefs ->
    val radix = prefs[Keys.RADIX]?.let { runCatching { NumberRadix.valueOf(it) }.getOrNull() }
      ?: NumberRadix.HEX
    val speed = prefs[Keys.SPEED]?.let { runCatching { SimulationSpeed.valueOf(it) }.getOrNull() }
      ?: SimulationSpeed.MEDIUM
    SimulatorPrefs(
      darkTheme = prefs[Keys.DARK_THEME] ?: true,
      radix = radix,
      speed = speed,
      lastCode = prefs[Keys.LAST_CODE],
    )
  }

  suspend fun setDarkTheme(dark: Boolean) {
    context.dataStore.edit { it[Keys.DARK_THEME] = dark }
  }

  suspend fun setRadix(radix: NumberRadix) {
    context.dataStore.edit { it[Keys.RADIX] = radix.name }
  }

  suspend fun setSpeed(speed: SimulationSpeed) {
    context.dataStore.edit { it[Keys.SPEED] = speed.name }
  }

  suspend fun saveLastCode(code: String) {
    context.dataStore.edit { it[Keys.LAST_CODE] = code }
  }
}
