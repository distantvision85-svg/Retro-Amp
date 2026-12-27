package com.retroamp.player.data

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Wraps Google Play In-App Updates (FLEXIBLE flow) for Play Store distribution builds.
 * Downloads updates in the background and invokes [onUpdateDownloaded] once ready to install.
 */
class PlayUpdateHelper(
    context: Context,
    private val onUpdateDownloaded: () -> Unit
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            onUpdateDownloaded()
        }
    }

    init {
        appUpdateManager.registerListener(installStateListener)
    }

    /**
     * Checks Google Play for an available update and starts the FLEXIBLE background download flow.
     */
    fun checkForUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    onUpdateDownloaded()
                } else if (
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
                ) {
                    try {
                        appUpdateManager.startUpdateFlowForResult(
                            info,
                            launcher,
                            AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to launch Play in-app update flow", e)
                    }
                }
            }
            .addOnFailureListener { e ->
                Log.d(TAG, "Play in-app update check skipped/unavailable: ${e.message}")
            }
    }

    /**
     * Re-checks on Activity resume in case a Play update finished downloading while backgrounded.
     */
    fun checkDownloadedOnResume() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) {
                    onUpdateDownloaded()
                }
            }
            .addOnFailureListener { }
    }

    /**
     * Triggers Play Store to install the downloaded update and restart Retro-Amp.
     */
    fun completeUpdate() {
        try {
            appUpdateManager.completeUpdate()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to complete Play update", e)
        }
    }

    fun release() {
        try {
            appUpdateManager.unregisterListener(installStateListener)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "PlayUpdateHelper"
    }
}
