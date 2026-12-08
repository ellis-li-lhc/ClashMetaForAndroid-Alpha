package com.github.kr328.clash

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.github.kr328.clash.common.compat.isLightNavigationBarCompat
import com.github.kr328.clash.common.compat.isLightStatusBarsCompat
import com.github.kr328.clash.common.constants.Intents
import com.github.kr328.clash.common.util.intent
import com.github.kr328.clash.common.util.setUUID
import com.github.kr328.clash.common.util.ticker
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.bridge.Bridge
import com.github.kr328.clash.core.model.ProxySort
import com.github.kr328.clash.design.MainDesign
import com.github.kr328.clash.design.model.DarkMode
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.service.model.Profile
import com.github.kr328.clash.util.startClashService
import com.github.kr328.clash.util.stopClashService
import com.github.kr328.clash.util.withClash
import com.github.kr328.clash.util.withProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.TimeUnit
import com.github.kr328.clash.design.R as DesignR

class MainActivity : BaseActivity<MainDesign>() {
    private var lastUploadBytes: Long = -1L
    private var lastDownloadBytes: Long = -1L

    override suspend fun main() {
        val initialDark = resolveIsDark()
        val design = MainDesign(
            context = this,
            initialDark = initialDark,
            initialProxySortByDelay = uiStore.proxySort == ProxySort.Delay,
            initialProxyColumns = uiStore.proxyLine.coerceIn(1, 2),
        )

        setContentDesign(design)
        applySystemBarLuminance(initialDark)

        design.fetchAll()

        val ticker = ticker(TimeUnit.SECONDS.toMillis(1))

        while (isActive) {
            select<Unit> {
                events.onReceive {
                    when (it) {
                        Event.ActivityStart,
                        Event.ServiceRecreated,
                        Event.ClashStop, Event.ClashStart,
                        Event.ProfileLoaded, Event.ProfileChanged,
                        Event.ProfileUpdateCompleted -> {
                            if (it == Event.ClashStop) {
                                lastUploadBytes = -1L
                                lastDownloadBytes = -1L
                            }
                            design.fetchAll()
                        }
                        else -> Unit
                    }
                }
                design.requests.onReceive { req ->
                    when (req) {
                        MainDesign.Request.ToggleStatus -> {
                            if (clashRunning) {
                                stopClashService()
                            } else {
                                design.startClash()
                            }
                        }
                        is MainDesign.Request.PatchMode -> {
                            withClash {
                                val override = queryOverride(Clash.OverrideSlot.Session)
                                override.mode = req.mode
                                patchOverride(Clash.OverrideSlot.Session, override)
                            }
                            design.setMode(req.mode)
                        }
                        is MainDesign.Request.SelectGroup -> {
                            design.loadGroup(req.index)
                        }
                        is MainDesign.Request.SelectProxy -> {
                            val names = design.currentState().proxyGroupNames
                            val groupName = names.getOrNull(req.groupIndex)
                            if (groupName != null && clashRunning) {
                                withClash {
                                    patchSelector(groupName, req.proxyName)
                                }
                                design.updateState { it.copy(currentGroupNow = req.proxyName) }
                            }
                        }
                        is MainDesign.Request.UrlTestGroup -> {
                            val names = design.currentState().proxyGroupNames
                            val groupName = names.getOrNull(req.groupIndex)
                            if (groupName != null && clashRunning) {
                                launch {
                                    design.updateState { it.copy(testingDelay = true) }
                                    try {
                                        withClash { healthCheck(groupName) }
                                        design.loadGroup(req.groupIndex)
                                    } finally {
                                        design.updateState { it.copy(testingDelay = false) }
                                    }
                                }
                            }
                        }
                        MainDesign.Request.ToggleProxySort -> {
                            val nextDelay = uiStore.proxySort != ProxySort.Delay
                            uiStore.proxySort = if (nextDelay) ProxySort.Delay else ProxySort.Default
                            design.updateState { it.copy(proxySortByDelay = nextDelay) }
                            if (clashRunning) {
                                design.loadGroup(design.currentState().selectedGroupIndex)
                            }
                        }
                        MainDesign.Request.ToggleProxyColumns -> {
                            val nextCols = if (design.currentState().proxyColumns == 2) 1 else 2
                            uiStore.proxyLine = nextCols
                            design.updateState { it.copy(proxyColumns = nextCols) }
                        }
                        is MainDesign.Request.SelectProfile -> {
                            withProfile {
                                if (req.profile.imported) {
                                    setActive(req.profile)
                                } else {
                                    design.requestSaveProfile(req.profile)
                                }
                            }
                            design.fetchProfiles()
                        }
                        is MainDesign.Request.UpdateProfile -> {
                            launch {
                                withProfile { update(req.profile.uuid) }
                            }
                        }
                        MainDesign.Request.UpdateAllProfiles -> {
                            launch {
                                design.updateState { it.copy(updatingProfiles = true) }
                                try {
                                    withProfile {
                                        queryAll().forEach { p ->
                                            if (p.imported && p.type != Profile.Type.File) {
                                                update(p.uuid)
                                            }
                                        }
                                    }
                                } finally {
                                    design.updateState { it.copy(updatingProfiles = false) }
                                    design.fetchProfiles()
                                }
                            }
                        }
                        is MainDesign.Request.EditProfile -> {
                            startActivity(PropertiesActivity::class.intent.setUUID(req.profile.uuid))
                        }
                        is MainDesign.Request.DeleteProfile -> {
                            withProfile { delete(req.profile.uuid) }
                            design.fetchProfiles()
                        }
                        is MainDesign.Request.DuplicateProfile -> {
                            val uuid = withProfile { clone(req.profile.uuid) }
                            startActivity(PropertiesActivity::class.intent.setUUID(uuid))
                        }
                        is MainDesign.Request.ShareProfileQr -> {
                            launch { design.showProfileQrCode(req.profile) }
                        }
                        MainDesign.Request.CreateProfile -> {
                            startActivity(NewProfileActivity::class.intent)
                        }
                        is MainDesign.Request.ToggleDarkMode -> {
                            uiStore.darkMode = if (req.dark) DarkMode.ForceDark else DarkMode.ForceLight
                            design.updateState { it.copy(isDark = req.dark) }
                            applySystemBarLuminance(req.dark)
                        }
                        MainDesign.Request.OpenLogs -> {
                            if (LogcatService.running) {
                                startActivity(LogcatActivity::class.intent)
                            } else {
                                startActivity(LogsActivity::class.intent)
                            }
                        }
                        MainDesign.Request.OpenProviders ->
                            startActivity(ProvidersActivity::class.intent)
                        MainDesign.Request.OpenAppSettings ->
                            startActivity(AppSettingsActivity::class.intent)
                        MainDesign.Request.OpenNetworkSettings ->
                            startActivity(NetworkSettingsActivity::class.intent)
                        MainDesign.Request.OpenOverrideSettings ->
                            startActivity(OverrideSettingsActivity::class.intent)
                        MainDesign.Request.OpenMetaSettings ->
                            startActivity(MetaFeatureSettingsActivity::class.intent)
                        MainDesign.Request.OpenAccessControl ->
                            startActivity(AccessControlActivity::class.intent)
                        MainDesign.Request.OpenHelp ->
                            startActivity(HelpActivity::class.intent)
                        MainDesign.Request.OpenAbout ->
                            design.showAbout(queryAppVersionName())
                    }
                }
                if (clashRunning) {
                    ticker.onReceive {
                        design.fetchTraffic()
                    }
                }
            }
        }
    }

    private fun resolveIsDark(): Boolean = when (uiStore.darkMode) {
        DarkMode.ForceDark -> true
        DarkMode.ForceLight -> false
        DarkMode.Auto -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun applySystemBarLuminance(isDark: Boolean) {
        if (Build.VERSION.SDK_INT >= 23) {
            window.isLightStatusBarsCompat = !isDark
        }
        if (Build.VERSION.SDK_INT >= 27) {
            window.isLightNavigationBarCompat = !isDark
        }
    }

    private suspend fun MainDesign.fetchAll() {
        setClashRunning(clashRunning)
        updateState { it.copy(isDark = resolveIsDark()) }
        fetchProfiles()

        val state = withClash { queryTunnelState() }
        val providers = withClash { queryProviders() }
        setMode(state.mode)
        setHasProviders(providers.isNotEmpty())

        if (clashRunning) {
            fetchProxyGroups()
            fetchTraffic()
        } else {
            setProxyGroups(emptyList(), 0)
            setCurrentGroupData("", emptyList(), "", false)
        }
    }

    private suspend fun MainDesign.fetchProfiles() {
        withProfile {
            val all = queryAll()
            val active = queryActive()
            setProfiles(all, active)
        }
    }

    private suspend fun MainDesign.fetchProxyGroups() {
        val names = withClash { queryProxyGroupNames(uiStore.proxyExcludeNotSelectable) }
        val prevIdx = currentState().selectedGroupIndex
        val lastSavedIdx = if (uiStore.proxyLastGroup.isNotEmpty()) {
            names.indexOf(uiStore.proxyLastGroup).takeIf { it >= 0 }
        } else null
        val targetIdx = (lastSavedIdx ?: prevIdx).coerceIn(0, (names.size - 1).coerceAtLeast(0))
        setProxyGroups(names, targetIdx)
        if (names.isNotEmpty()) {
            loadGroup(targetIdx)
        }
    }

    private suspend fun MainDesign.loadGroup(index: Int) {
        val names = currentState().proxyGroupNames
        val safeIdx = index.coerceIn(0, (names.size - 1).coerceAtLeast(0))
        val name = names.getOrNull(safeIdx) ?: return
        uiStore.proxyLastGroup = name
        setProxyGroups(names, safeIdx)
        val group = withClash { queryProxyGroup(name, uiStore.proxySort) }
        setCurrentGroupData(
            groupName = name,
            proxies = group.proxies,
            now = group.now,
            selectable = group.type == "Selector",
        )
    }

    private suspend fun MainDesign.fetchTraffic() {
        val packed = withClash { queryTrafficTotal() }
        val upBytes = decodeScaledTraffic(packed ushr 32)
        val downBytes = decodeScaledTraffic(packed and 0xFFFFFFFFL)
        val upSpeed = if (lastUploadBytes >= 0L) (upBytes - lastUploadBytes).coerceAtLeast(0L) else 0L
        val downSpeed = if (lastDownloadBytes >= 0L) (downBytes - lastDownloadBytes).coerceAtLeast(0L) else 0L
        lastUploadBytes = upBytes
        lastDownloadBytes = downBytes
        setTraffic(packed, downSpeed, upSpeed)
    }

    private fun decodeScaledTraffic(value: Long): Long {
        val type = (value ushr 30) and 0x3L
        val data = value and 0x3FFFFFFFL
        return when (type) {
            0L -> data
            1L -> data * 1024L
            2L -> data * 1024L * 1024L
            3L -> data * 1024L * 1024L * 1024L
            else -> data
        }
    }

    private suspend fun MainDesign.startClash() {
        val active = withProfile { queryActive() }

        if (active == null || !active.imported) {
            showToast(DesignR.string.no_profile_selected, ToastDuration.Long)
            return
        }

        val vpnRequest = startClashService()

        try {
            if (vpnRequest != null) {
                val result = startActivityForResult(
                    ActivityResultContracts.StartActivityForResult(),
                    vpnRequest
                )

                if (result.resultCode == RESULT_OK) {
                    startClashService()
                }
            }
        } catch (e: Exception) {
            design?.showToast(DesignR.string.unable_to_start_vpn, ToastDuration.Long)
        }
    }

    override fun onProfileUpdateCompleted(uuid: UUID?) {
        super.onProfileUpdateCompleted(uuid)
        if (uuid == null) return
        launch {
            val name = withProfile { queryByUUID(uuid)?.name }
            design?.showToast(
                getString(DesignR.string.toast_profile_updated_complete, name),
                ToastDuration.Short
            )
        }
    }

    override fun onProfileUpdateFailed(uuid: UUID?, reason: String?) {
        super.onProfileUpdateFailed(uuid, reason)
        if (uuid == null) return
        launch {
            val name = withProfile { queryByUUID(uuid)?.name }
            design?.showToast(
                getString(DesignR.string.toast_profile_updated_failed, name, reason),
                ToastDuration.Long
            )
        }
    }

    private suspend fun queryAppVersionName(): String {
        return withContext(Dispatchers.IO) {
            packageManager.getPackageInfo(packageName, 0).versionName + "\n" + Bridge.nativeCoreVersion().replace("_", "-")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val requestPermissionLauncher =
                registerForActivityResult(RequestPermission()) { }
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        setupShortcuts()
    }

    private fun setupShortcuts() {
        if (uiStore.hideAppIcon) return

        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or
            Intent.FLAG_ACTIVITY_NO_ANIMATION

        val toggle = ShortcutInfoCompat.Builder(this, "toggle_clash")
            .setShortLabel(getString(DesignR.string.shortcut_toggle_short))
            .setLongLabel(getString(DesignR.string.shortcut_toggle_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_all))
            .setIntent(
                Intent(Intents.ACTION_TOGGLE_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(0)
            .build()

        val start = ShortcutInfoCompat.Builder(this, "start_clash")
            .setShortLabel(getString(DesignR.string.shortcut_start_short))
            .setLongLabel(getString(DesignR.string.shortcut_start_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_on))
            .setIntent(
                Intent(Intents.ACTION_START_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(1)
            .build()

        val stop = ShortcutInfoCompat.Builder(this, "stop_clash")
            .setShortLabel(getString(DesignR.string.shortcut_stop_short))
            .setLongLabel(getString(DesignR.string.shortcut_stop_long))
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_toggle_off))
            .setIntent(
                Intent(Intents.ACTION_STOP_CLASH)
                    .setClassName(this, ExternalControlActivity::class.java.name)
                    .addFlags(flags)
            )
            .setRank(2)
            .build()

        ShortcutManagerCompat.setDynamicShortcuts(this, listOf(toggle, start, stop))
    }
}
