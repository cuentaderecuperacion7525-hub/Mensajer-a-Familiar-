package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object BatteryOptimizationHelper {

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return true
        return runCatching {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    fun buildRequestIgnoreBatteryOptimizationsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}")
        )
    }

    fun buildIgnoreBatterySettingsIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    }

    fun buildAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
    }

    fun buildBestBatteryIntent(context: Context): Intent {
        val pm = context.packageManager
        val directRequest = buildRequestIgnoreBatteryOptimizationsIntent(context)
        if (runCatching { directRequest.resolveActivity(pm) != null }.getOrDefault(false)) {
            return directRequest
        }
        val listSettings = buildIgnoreBatterySettingsIntent()
        if (runCatching { listSettings.resolveActivity(pm) != null }.getOrDefault(false)) {
            return listSettings
        }
        return buildAppDetailsSettingsIntent(context)
    }

    fun oemBatteryGuidance(manufacturer: String = Build.MANUFACTURER.orEmpty()): String {
        val normalized = manufacturer.trim().lowercase()
        return when {
            normalized.contains("xiaomi") ||
                normalized.contains("redmi") ||
                normalized.contains("poco") ->
                "En Xiaomi / Redmi / POCO: selecciona «Sin restricciones» en ahorro de batería y activa «Inicio automático»."

            normalized.contains("samsung") ->
                "En Samsung: entra a Batería de FamiChat y elige «No restringido» para recibir llamadas al instante."

            normalized.contains("huawei") || normalized.contains("honor") ->
                "En Huawei / Honor: en Inicio de aplicaciones desactiva la gestión automática para FamiChat."

            normalized.contains("motorola") ->
                "En Motorola: entra a Uso de batería de la app y selecciona «Sin restricciones»."

            normalized.contains("oppo") ||
                normalized.contains("realme") ||
                normalized.contains("oneplus") ->
                "En OPPO / Realme / OnePlus: permite la actividad en segundo plano y el inicio automático."

            else ->
                "Selecciona «Sin restricciones» (o «No optimizar») para evitar que Android cierre mensajes o llamadas con la pantalla apagada."
        }
    }
}
