package ua.kpi.transformermonitoringsystem.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sensorDataStore: DataStore<Preferences> by preferencesDataStore(name = "sensor_settings_prefs")

// БД для зберігання стану та показників сенсорів
@Singleton
class SensorSettingsDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private val MAGNETIC_THRESHOLD_KEY = floatPreferencesKey("magnetic_threshold_ut")
        private val VIBRATION_THRESHOLD_KEY = floatPreferencesKey("vibration_threshold_ms2")
        private val IS_MAGNETIC_ENABLED_KEY = booleanPreferencesKey("is_magnetic_enabled")
        private val IS_ACCELEROMETER_ENABLED_KEY = booleanPreferencesKey("is_accelerometer_enabled")
    }

    val magneticThresholdFlow: Flow<Float> = context.sensorDataStore.data.map { preferences ->
        preferences[MAGNETIC_THRESHOLD_KEY] ?: 100f
    }

    val vibrationThresholdFlow: Flow<Float> = context.sensorDataStore.data.map { preferences ->
        preferences[VIBRATION_THRESHOLD_KEY] ?: 2.5f
    }

    val isMagneticEnabledFlow: Flow<Boolean> = context.sensorDataStore.data.map { preferences ->
        preferences[IS_MAGNETIC_ENABLED_KEY] ?: true
    }

    val isAccelerometerEnabledFlow: Flow<Boolean> = context.sensorDataStore.data.map { preferences ->
        preferences[IS_ACCELEROMETER_ENABLED_KEY] ?: true
    }

    suspend fun saveMagneticThreshold(value: Float) {
        context.sensorDataStore.edit { preferences ->
            preferences[MAGNETIC_THRESHOLD_KEY] = value
        }
    }

    suspend fun saveVibrationThreshold(value: Float) {
        context.sensorDataStore.edit { preferences ->
            preferences[VIBRATION_THRESHOLD_KEY] = value
        }
    }

    suspend fun saveMagneticEnabled(enabled: Boolean) {
        context.sensorDataStore.edit { preferences ->
            preferences[IS_MAGNETIC_ENABLED_KEY] = enabled
        }
    }

    suspend fun saveAccelerometerEnabled(enabled: Boolean) {
        context.sensorDataStore.edit { preferences ->
            preferences[IS_ACCELEROMETER_ENABLED_KEY] = enabled
        }
    }

    suspend fun setMagneticEnabled(enabled: Boolean) {
        saveMagneticEnabled(enabled)
    }

    suspend fun setAccelerometerEnabled(enabled: Boolean) {
        saveAccelerometerEnabled(enabled)
    }
}
