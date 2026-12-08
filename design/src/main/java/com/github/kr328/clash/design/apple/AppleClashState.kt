package com.github.kr328.clash.design.apple

import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.service.model.Profile

enum class AppleTab {
    Earth,
    Proxy,
    Profiles,
    Settings,
}

data class AppleUiState(
    val clashRunning: Boolean = false,
    val mode: TunnelState.Mode = TunnelState.Mode.Rule,
    val forwardedText: String = "0 B",
    val downSpeedBps: Long = 0L,
    val upSpeedBps: Long = 0L,
    val speedHistory: List<Float> = List(16) { 0f },
    val activeProfile: Profile? = null,
    val profiles: List<Profile> = emptyList(),
    val updatingProfiles: Boolean = false,
    val proxyGroupNames: List<String> = emptyList(),
    val selectedGroupIndex: Int = 0,
    val currentGroupName: String = "",
    val currentGroupProxies: List<Proxy> = emptyList(),
    val currentGroupNow: String = "",
    val currentGroupSelectable: Boolean = true,
    val testingDelay: Boolean = false,
    val proxySortByDelay: Boolean = false,
    val proxyColumns: Int = 2,
    val isDark: Boolean = true,
    val hasProviders: Boolean = false,
)

interface AppleUiCallbacks {
    fun onToggleStatus()
    fun onPatchMode(mode: TunnelState.Mode)
    fun onSelectGroup(index: Int)
    fun onSelectProxy(groupIndex: Int, proxyName: String)
    fun onUrlTestGroup(groupIndex: Int)
    fun onToggleProxySort()
    fun onToggleProxyColumns()
    fun onSelectProfile(profile: Profile)
    fun onUpdateProfile(profile: Profile)
    fun onUpdateAllProfiles()
    fun onEditProfile(profile: Profile)
    fun onDeleteProfile(profile: Profile)
    fun onDuplicateProfile(profile: Profile)
    fun onShareProfileQr(profile: Profile)
    fun onCreateProfile()
    fun onToggleDarkMode(dark: Boolean)
    fun onOpenLogs()
    fun onOpenProviders()
    fun onOpenAppSettings()
    fun onOpenNetworkSettings()
    fun onOpenOverrideSettings()
    fun onOpenMetaSettings()
    fun onOpenAccessControl()
    fun onOpenHelp()
    fun onOpenAbout()
}
