package com.github.kr328.clash.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.github.kr328.clash.core.model.Proxy
import com.github.kr328.clash.core.model.TunnelState
import com.github.kr328.clash.core.util.trafficTotal
import com.github.kr328.clash.design.apple.AppleClashApp
import com.github.kr328.clash.design.apple.AppleUiCallbacks
import com.github.kr328.clash.design.apple.AppleUiState
import com.github.kr328.clash.design.databinding.DesignAboutBinding
import com.github.kr328.clash.design.databinding.DialogProfileQrCodeBinding
import com.github.kr328.clash.design.ui.ToastDuration
import com.github.kr328.clash.design.util.layoutInflater
import com.github.kr328.clash.service.model.Profile
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class MainDesign(
    context: Context,
    initialDark: Boolean = true,
    initialProxySortByDelay: Boolean = false,
    initialProxyColumns: Int = 2,
) : Design<MainDesign.Request>(context) {

    sealed class Request {
        data object ToggleStatus : Request()
        data class PatchMode(val mode: TunnelState.Mode) : Request()
        data class SelectGroup(val index: Int) : Request()
        data class SelectProxy(val groupIndex: Int, val proxyName: String) : Request()
        data class UrlTestGroup(val groupIndex: Int) : Request()
        data object ToggleProxySort : Request()
        data object ToggleProxyColumns : Request()
        data class SelectProfile(val profile: Profile) : Request()
        data class UpdateProfile(val profile: Profile) : Request()
        data object UpdateAllProfiles : Request()
        data class EditProfile(val profile: Profile) : Request()
        data class DeleteProfile(val profile: Profile) : Request()
        data class DuplicateProfile(val profile: Profile) : Request()
        data class ShareProfileQr(val profile: Profile) : Request()
        data object CreateProfile : Request()
        data class ToggleDarkMode(val dark: Boolean) : Request()
        data object OpenLogs : Request()
        data object OpenProviders : Request()
        data object OpenAppSettings : Request()
        data object OpenNetworkSettings : Request()
        data object OpenOverrideSettings : Request()
        data object OpenMetaSettings : Request()
        data object OpenAccessControl : Request()
        data object OpenHelp : Request()
        data object OpenAbout : Request()
    }

    private val uiState = MutableStateFlow(
        AppleUiState(
            isDark = initialDark,
            proxySortByDelay = initialProxySortByDelay,
            proxyColumns = initialProxyColumns.coerceIn(1, 2),
        )
    )

    private val callbacks = object : AppleUiCallbacks {
        override fun onToggleStatus() { requests.trySend(Request.ToggleStatus) }
        override fun onPatchMode(mode: TunnelState.Mode) { requests.trySend(Request.PatchMode(mode)) }
        override fun onSelectGroup(index: Int) { requests.trySend(Request.SelectGroup(index)) }
        override fun onSelectProxy(groupIndex: Int, proxyName: String) { requests.trySend(Request.SelectProxy(groupIndex, proxyName)) }
        override fun onUrlTestGroup(groupIndex: Int) { requests.trySend(Request.UrlTestGroup(groupIndex)) }
        override fun onToggleProxySort() { requests.trySend(Request.ToggleProxySort) }
        override fun onToggleProxyColumns() { requests.trySend(Request.ToggleProxyColumns) }
        override fun onSelectProfile(profile: Profile) { requests.trySend(Request.SelectProfile(profile)) }
        override fun onUpdateProfile(profile: Profile) { requests.trySend(Request.UpdateProfile(profile)) }
        override fun onUpdateAllProfiles() { requests.trySend(Request.UpdateAllProfiles) }
        override fun onEditProfile(profile: Profile) { requests.trySend(Request.EditProfile(profile)) }
        override fun onDeleteProfile(profile: Profile) { requests.trySend(Request.DeleteProfile(profile)) }
        override fun onDuplicateProfile(profile: Profile) { requests.trySend(Request.DuplicateProfile(profile)) }
        override fun onShareProfileQr(profile: Profile) { requests.trySend(Request.ShareProfileQr(profile)) }
        override fun onCreateProfile() { requests.trySend(Request.CreateProfile) }
        override fun onToggleDarkMode(dark: Boolean) { requests.trySend(Request.ToggleDarkMode(dark)) }
        override fun onOpenLogs() { requests.trySend(Request.OpenLogs) }
        override fun onOpenProviders() { requests.trySend(Request.OpenProviders) }
        override fun onOpenAppSettings() { requests.trySend(Request.OpenAppSettings) }
        override fun onOpenNetworkSettings() { requests.trySend(Request.OpenNetworkSettings) }
        override fun onOpenOverrideSettings() { requests.trySend(Request.OpenOverrideSettings) }
        override fun onOpenMetaSettings() { requests.trySend(Request.OpenMetaSettings) }
        override fun onOpenAccessControl() { requests.trySend(Request.OpenAccessControl) }
        override fun onOpenHelp() { requests.trySend(Request.OpenHelp) }
        override fun onOpenAbout() { requests.trySend(Request.OpenAbout) }
    }

    private val composeView = ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent {
            val state by uiState.collectAsState()
            AppleClashApp(state = state, callbacks = callbacks)
        }
    }

    override val root: View
        get() = composeView

    fun updateState(transform: (AppleUiState) -> AppleUiState) {
        uiState.update(transform)
    }

    fun currentState(): AppleUiState = uiState.value

    suspend fun setClashRunning(running: Boolean) {
        uiState.update {
            if (!running) {
                it.copy(
                    clashRunning = false,
                    downSpeedBps = 0L,
                    upSpeedBps = 0L,
                    speedHistory = List(16) { 0f },
                )
            } else {
                it.copy(clashRunning = true)
            }
        }
    }

    suspend fun setTraffic(totalPacked: Long, downBps: Long, upBps: Long) {
        uiState.update { prev ->
            val nextSpeed = (downBps / 1024f).coerceAtLeast(0f)
            val nextHistory = (prev.speedHistory.drop(1) + nextSpeed)
            prev.copy(
                forwardedText = totalPacked.trafficTotal(),
                downSpeedBps = downBps,
                upSpeedBps = upBps,
                speedHistory = nextHistory,
            )
        }
    }

    suspend fun setMode(mode: TunnelState.Mode) {
        uiState.update { it.copy(mode = mode) }
    }

    suspend fun setHasProviders(has: Boolean) {
        uiState.update { it.copy(hasProviders = has) }
    }

    suspend fun setProfiles(profiles: List<Profile>, active: Profile?) {
        uiState.update { it.copy(profiles = profiles, activeProfile = active) }
    }

    suspend fun setProxyGroups(names: List<String>, selectedIndex: Int) {
        uiState.update {
            it.copy(
                proxyGroupNames = names,
                selectedGroupIndex = selectedIndex.coerceIn(0, (names.size - 1).coerceAtLeast(0))
            )
        }
    }

    suspend fun setCurrentGroupData(
        groupName: String,
        proxies: List<Proxy>,
        now: String,
        selectable: Boolean,
    ) {
        uiState.update {
            it.copy(
                currentGroupName = groupName,
                currentGroupProxies = proxies,
                currentGroupNow = now,
                currentGroupSelectable = selectable,
            )
        }
    }

    suspend fun showAbout(versionName: String) {
        withContext(Dispatchers.Main) {
            val binding = DesignAboutBinding.inflate(context.layoutInflater).apply {
                this.versionName = versionName
            }
            AlertDialog.Builder(context)
                .setView(binding.root)
                .show()
        }
    }

    suspend fun requestSaveProfile(profile: Profile) {
        showToast(R.string.active_unsaved_tips, ToastDuration.Long) {
            setAction(R.string.edit) {
                requests.trySend(Request.EditProfile(profile))
            }
        }
    }

    suspend fun showProfileQrCode(profile: Profile) {
        if (profile.type != Profile.Type.Url || profile.source.isBlank()) return

        val bitmap = try {
            withContext(Dispatchers.Default) {
                val matrix = QRCodeWriter().encode(
                    profile.source,
                    BarcodeFormat.QR_CODE,
                    768,
                    768,
                    mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
                )
                val pixels = IntArray(matrix.width * matrix.height) { idx ->
                    if (matrix[idx % matrix.width, idx / matrix.width]) Color.BLACK else Color.WHITE
                }
                Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            }
        } catch (_: WriterException) {
            showToast(R.string.qr_code_generation_failed, ToastDuration.Long)
            return
        }

        withContext(Dispatchers.Main) {
            val binding = DialogProfileQrCodeBinding.inflate(context.layoutInflater)
            binding.qrCode.setImageBitmap(bitmap)
            suspendCancellableCoroutine<Unit> { continuation ->
                val dialog = MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.share_qr_code)
                    .setView(binding.root)
                    .setPositiveButton(R.string.close) { _, _ -> }
                    .setOnDismissListener {
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                    .show()
                continuation.invokeOnCancellation { dialog.dismiss() }
            }
        }
    }
}
