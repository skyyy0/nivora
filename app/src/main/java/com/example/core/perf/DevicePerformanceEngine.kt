package com.example.core.perf

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Tingkatan profil performa adaptif berdasarkan hardware nyata perangkat. */
enum class PerformanceTier(val label: String, val description: String) {
    LOW(
        label = "Ringan",
        description = "Blur dimatikan, 1 tab aktif di RAM, animasi ringkas untuk perangkat hemat."
    ),
    BALANCED(
        label = "Seimbang",
        description = "Pre-raster scroll aktif, 2 tab di RAM, transisi halus 60–90Hz tanpa beban GPU berlebih."
    ),
    HIGH(
        label = "Tinggi",
        description = "Pre-raster penuh, 3 tab di RAM, efek kaca & transisi ekspresif 90–120Hz+."
    )
}

/** Preferensi pengguna: otomatis mengikuti hardware atau paksa profil tertentu. */
enum class PerformanceModePref(val label: String) {
    AUTO("Otomatis"),
    LOW("Ringan"),
    BALANCED("Seimbang"),
    HIGH("Tinggi")
}

/** Merek chipset utama untuk menampilkan logo & penyesuaian label hardware. */
enum class ChipsetBrand(val displayName: String) {
    SNAPDRAGON("Snapdragon"),
    MEDIATEK("MediaTek"),
    EXYNOS("Exynos"),
    TENSOR("Tensor"),
    UNISOC("Unisoc"),
    GENERIC("Android SoC")
}

/** Ringkasan spesifikasi nyata perangkat yang dideteksi tanpa izin tambahan. */
data class DeviceHardwareSpecs(
    val chipsetLabel: String = "Mendeteksi...",
    val brand: ChipsetBrand = ChipsetBrand.GENERIC,
    val totalRamGb: Double = 0.0,
    val isLowRamDevice: Boolean = false,
    val cpuCores: Int = 4,
    val refreshRateHz: Int = 60,
    val maxRefreshRateHz: Int = 60,
    val glEsVersion: String = "3.0",
    val primaryAbi: String = "arm64-v8a",
    val powerSaveActive: Boolean = false,
    val thermalThrottled: Boolean = false,
    val detectedTier: PerformanceTier = PerformanceTier.BALANCED
)

/** Profil aktif yang mengendalikan WebView, animasi Compose, blur, dan batas RAM. */
data class DevicePerformanceProfile(
    val specs: DeviceHardwareSpecs = DeviceHardwareSpecs(),
    val effectiveTier: PerformanceTier = PerformanceTier.BALANCED,
    val modePref: PerformanceModePref = PerformanceModePref.AUTO,
    val enableGlassBlur: Boolean = false,
    val useHeavyShadows: Boolean = false,
    val useScaleTransitions: Boolean = true,
    val compactCardDraw: Boolean = false,
    val maxLiveWebViews: Int = 2,
    val offscreenPreRaster: Boolean = true,
    val transitionDurationMs: Int = 200,
    val scrollDeltaThresholdPx: Int = 6
)

/**
 * Engine adaptif yang membaca RAM, SoC/chipset, CPU core, OpenGL ES, refresh rate layar,
 * serta status hemat daya/termal di background saat startup tanpa menahan frame pertama UI.
 */
object DevicePerformanceEngine {

    /** Estimasi sinkron ultra-cepat (<1ms) untuk frame pertama sebelum probe penuh selesai. */
    fun quickEstimate(
        context: Context,
        modePref: PerformanceModePref = PerformanceModePref.AUTO
    ): DevicePerformanceProfile {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024.0 * 1024.0 * 1024.0) else 4.0
        val isLowRam = am?.isLowRamDevice == true
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val detected = classifyTier(
            totalRamGb = totalRamGb,
            isLowRam = isLowRam,
            cpuCores = cores,
            refreshRateHz = 60,
            powerSaveActive = false,
            thermalThrottled = false
        )
        val chipsetLabel = resolveChipsetName()
        return buildProfile(
            specs = DeviceHardwareSpecs(
                chipsetLabel = chipsetLabel,
                brand = detectChipsetBrand(chipsetLabel, Build.HARDWARE.orEmpty()),
                totalRamGb = totalRamGb,
                isLowRamDevice = isLowRam,
                cpuCores = cores,
                refreshRateHz = 60,
                maxRefreshRateHz = 60,
                glEsVersion = am?.deviceConfigurationInfo?.glEsVersion ?: "3.0",
                primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" },
                detectedTier = detected
            ),
            modePref = modePref
        )
    }

    /** Deteksi penuh di background thread (aman untuk SELinux Android 16). */
    suspend fun detectProfile(
        context: Context,
        modePref: PerformanceModePref = PerformanceModePref.AUTO
    ): DevicePerformanceProfile = withContext(Dispatchers.Default) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(memInfo) }

        val totalRamGb = if (memInfo.totalMem > 0L) {
            memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        } else {
            4.0
        }
        val isLowRam = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
        val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        val displayManager = appCtx.getSystemService(DisplayManager::class.java)
        val display = runCatching { displayManager?.getDisplay(Display.DEFAULT_DISPLAY) }.getOrNull()
        val refreshRateHz = runCatching {
            (display?.refreshRate ?: 60f).roundToInt().coerceIn(30, 240)
        }.getOrDefault(60)
        val maxRefreshRateHz = runCatching {
            val activeMode = display?.mode
            val candidates = display?.supportedModes.orEmpty()
                .filter { activeMode == null || (it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight) }
            val peak = candidates.maxOfOrNull { it.refreshRate } ?: refreshRateHz.toFloat()
            peak.roundToInt().coerceIn(refreshRateHz, 240)
        }.getOrDefault(refreshRateHz)

        val powerManager = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val powerSaveActive = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalThrottled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                (powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) >=
                    PowerManager.THERMAL_STATUS_SEVERE
            }.getOrDefault(false)
        } else {
            false
        }

        val glEsVersion = runCatching {
            am?.deviceConfigurationInfo?.glEsVersion?.takeIf { it.isNotBlank() } ?: "3.0"
        }.getOrDefault("3.0")

        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().ifBlank { "unknown" }
        val chipsetLabel = resolveChipsetName()
        val brand = detectChipsetBrand(chipsetLabel, Build.HARDWARE.orEmpty())

        val detectedTier = classifyTier(
            totalRamGb = totalRamGb,
            isLowRam = isLowRam,
            cpuCores = cpuCores,
            refreshRateHz = maxRefreshRateHz,
            powerSaveActive = powerSaveActive,
            thermalThrottled = thermalThrottled
        )

        val specs = DeviceHardwareSpecs(
            chipsetLabel = chipsetLabel,
            brand = brand,
            totalRamGb = totalRamGb,
            isLowRamDevice = isLowRam,
            cpuCores = cpuCores,
            refreshRateHz = refreshRateHz,
            maxRefreshRateHz = maxRefreshRateHz,
            glEsVersion = glEsVersion,
            primaryAbi = primaryAbi,
            powerSaveActive = powerSaveActive,
            thermalThrottled = thermalThrottled,
            detectedTier = detectedTier
        )
        buildProfile(specs = specs, modePref = modePref)
    }

    fun buildProfile(
        specs: DeviceHardwareSpecs,
        modePref: PerformanceModePref
    ): DevicePerformanceProfile {
        val baseTier = when (modePref) {
            PerformanceModePref.AUTO -> specs.detectedTier
            PerformanceModePref.LOW -> PerformanceTier.LOW
            PerformanceModePref.BALANCED -> PerformanceTier.BALANCED
            PerformanceModePref.HIGH -> PerformanceTier.HIGH
        }

        // Lindungi pengalaman tetap mulus saat baterai saver/termal tinggi kecuali user memaksa HIGH
        val effectiveTier = if (
            modePref == PerformanceModePref.AUTO &&
            (specs.powerSaveActive || specs.thermalThrottled) &&
            baseTier == PerformanceTier.HIGH
        ) {
            PerformanceTier.BALANCED
        } else {
            baseTier
        }

        val isHighRefresh = specs.maxRefreshRateHz >= 90 || specs.refreshRateHz >= 90
        return when (effectiveTier) {
            PerformanceTier.LOW -> DevicePerformanceProfile(
                specs = specs,
                effectiveTier = PerformanceTier.LOW,
                modePref = modePref,
                enableGlassBlur = false,
                useHeavyShadows = false,
                useScaleTransitions = false,
                compactCardDraw = true,
                maxLiveWebViews = 1,
                offscreenPreRaster = false,
                transitionDurationMs = 155,
                scrollDeltaThresholdPx = 10
            )
            PerformanceTier.BALANCED -> DevicePerformanceProfile(
                specs = specs,
                effectiveTier = PerformanceTier.BALANCED,
                modePref = modePref,
                enableGlassBlur = false,
                useHeavyShadows = false,
                useScaleTransitions = true,
                compactCardDraw = false,
                maxLiveWebViews = 2,
                offscreenPreRaster = true,
                transitionDurationMs = if (isHighRefresh) 185 else 210,
                scrollDeltaThresholdPx = 8
            )
            PerformanceTier.HIGH -> DevicePerformanceProfile(
                specs = specs,
                effectiveTier = PerformanceTier.HIGH,
                modePref = modePref,
                enableGlassBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !specs.powerSaveActive,
                useHeavyShadows = true,
                useScaleTransitions = true,
                compactCardDraw = false,
                maxLiveWebViews = 3,
                offscreenPreRaster = true,
                transitionDurationMs = if (isHighRefresh) 210 else 235,
                scrollDeltaThresholdPx = 5
            )
        }
    }

    fun detectChipsetBrand(chipsetLabel: String, hardware: String = ""): ChipsetBrand {
        val combined = "$chipsetLabel $hardware ${Build.BOARD.orEmpty()}".lowercase()
        return when {
            combined.contains("qualcomm") ||
                combined.contains("snapdragon") ||
                combined.contains("qcom") ||
                combined.contains("adreno") ||
                combined.contains("kryo") ||
                Regex("\\bsm\\d{4}").containsMatchIn(combined) -> ChipsetBrand.SNAPDRAGON

            combined.contains("mediatek") ||
                combined.contains("dimensity") ||
                combined.contains("helio") ||
                Regex("\\bmt\\d{4}").containsMatchIn(combined) -> ChipsetBrand.MEDIATEK

            combined.contains("exynos") ||
                combined.contains("s5e") ||
                (combined.contains("samsung") && !combined.contains("sm")) -> ChipsetBrand.EXYNOS

            combined.contains("tensor") ||
                combined.contains("zuma") ||
                combined.contains("gs101") ||
                combined.contains("gs201") ||
                combined.contains("google") -> ChipsetBrand.TENSOR

            combined.contains("unisoc") ||
                combined.contains("spreadtrum") ||
                combined.contains("ums") ||
                Regex("\\bt\\d{3,4}\\b").containsMatchIn(combined) -> ChipsetBrand.UNISOC

            else -> ChipsetBrand.GENERIC
        }
    }

    private fun classifyTier(
        totalRamGb: Double,
        isLowRam: Boolean,
        cpuCores: Int,
        refreshRateHz: Int,
        powerSaveActive: Boolean,
        thermalThrottled: Boolean
    ): PerformanceTier {
        if (isLowRam || totalRamGb < 3.6 || cpuCores <= 4) {
            return PerformanceTier.LOW
        }
        if (powerSaveActive || thermalThrottled) {
            return PerformanceTier.BALANCED
        }
        return if (totalRamGb >= 6.8 && cpuCores >= 8 && refreshRateHz >= 90) {
            PerformanceTier.HIGH
        } else if (totalRamGb >= 7.2 && cpuCores >= 8) {
            PerformanceTier.HIGH
        } else {
            PerformanceTier.BALANCED
        }
    }

    private fun resolveChipsetName(): String {
        val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mfg = Build.SOC_MANUFACTURER.orEmpty().takeIf { it != Build.UNKNOWN }.orEmpty()
            val model = Build.SOC_MODEL.orEmpty().takeIf { it != Build.UNKNOWN }.orEmpty()
            listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ")
        } else {
            ""
        }
        return soc.ifBlank { Build.HARDWARE.orEmpty() }
            .ifBlank { Build.BOARD.orEmpty() }
            .ifBlank { "Android SoC" }
    }
}
