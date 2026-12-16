/*
 * Copyright (C) 2026 GraphiumOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.graphium

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.UserInfo
import android.ext.settings.ExtSettings
import android.hardware.fingerprint.Fingerprint
import android.hardware.fingerprint.FingerprintManager
import android.net.Uri
import android.os.Environment
import android.os.UserHandle
import android.os.UserManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Log
import com.android.internal.widget.LockPatternUtils
import com.android.internal.widget.LockscreenCredential

/** Backend controller for GraphiumOS System Cloner (create, switch, clone apps, migrate files, delete). */
object SystemClonerHelper {
    private const val TAG = "SystemClonerHelper"
    const val ACTION_SYSTEM_CLONER = "com.android.settings.action.SYSTEM_CLONER"

    data class CloneableApp(
        val packageName: String,
        val label: String,
        val cloned: Boolean,
    )

    /** Returns the valid clone user ID, or [UserHandle.USER_NULL] if none exists. */
    @JvmStatic
    fun getCloneUserId(context: Context): Int {
        val id = ExtSettings.SYSTEM_CLONE_USER_ID.get(context)
        if (id <= UserHandle.USER_SYSTEM) return UserHandle.USER_NULL
        val um = context.getSystemService(UserManager::class.java) ?: return UserHandle.USER_NULL
        val info = um.getUserInfo(id)
        if (info == null || info.partial || !info.isEnabled) {
            ExtSettings.SYSTEM_CLONE_USER_ID.put(context, UserHandle.USER_NULL)
            return UserHandle.USER_NULL
        }
        return id
    }

    /** The clone is only shown by System Cloner, and to itself. */
    @JvmStatic
    fun isHiddenFromUserLists(info: UserInfo): Boolean =
        info.isSystemClone && info.id != UserHandle.myUserId()

    @JvmStatic
    fun hasCloneSpace(context: Context): Boolean = getCloneUserId(context) > UserHandle.USER_SYSTEM

    @JvmStatic
    fun isInCloneSpace(context: Context): Boolean {
        val cloneId = getCloneUserId(context)
        return cloneId > UserHandle.USER_SYSTEM && UserHandle.myUserId() == cloneId
    }

    @JvmStatic
    fun isMainSpace(): Boolean = UserHandle.myUserId() == UserHandle.USER_SYSTEM

    /** Returns true if [candidate] already matches the other space's lock screen credential. */
    fun matchesOtherSpaceCredential(
        context: Context,
        candidate: LockscreenCredential,
        targetUserId: Int,
    ): Boolean {
        val otherUserId =
            if (targetUserId == UserHandle.USER_SYSTEM) getCloneUserId(context)
            else UserHandle.USER_SYSTEM
        if (otherUserId < 0) return false
        val lpu = LockPatternUtils(context)
        if (!lpu.isSecure(otherUserId)) return false
        val dup = candidate.duplicate()
        return try {
            lpu.verifyCredential(dup, otherUserId, 0).isMatched
        } catch (e: Exception) {
            Log.w(TAG, "Unable to compare credential against user $otherUserId", e)
            false
        } finally {
            dup.zeroize()
        }
    }

    /** Creates the isolated System Clone user with [credential] as its initial lock credential. */
    fun createCloneSpace(
        context: Context,
        name: String,
        credential: LockscreenCredential,
    ): Int {
        val um = context.getSystemService(UserManager::class.java) ?: return UserHandle.USER_NULL
        val existing = getCloneUserId(context)
        if (existing > UserHandle.USER_SYSTEM) return existing

        val userInfo =
            um.createUser(name, UserManager.USER_TYPE_FULL_SECONDARY, UserInfo.FLAG_SYSTEM_CLONE)
                ?: return UserHandle.USER_NULL

        val cloneId = userInfo.id
        ExtSettings.SYSTEM_CLONE_USER_ID.put(context, cloneId)
        ExtSettings.SYSTEM_CLONE_FINGER_ID.put(context, 0)
        ExtSettings.SYSTEM_CLONE_RETURN_FINGER_ID.put(context, 0)
        applyCallsSmsPolicy(context, ExtSettings.SYSTEM_CLONE_ALLOW_CALLS_SMS.get(context))

        val lpu = LockPatternUtils(context)
        val ok = lpu.setLockCredential(credential, LockscreenCredential.createNone(), cloneId)
        if (!ok) {
            Log.e(TAG, "Failed to set initial credential on clone user $cloneId; rolling back")
            um.removeUser(cloneId)
            ExtSettings.SYSTEM_CLONE_USER_ID.put(context, UserHandle.USER_NULL)
            return UserHandle.USER_NULL
        }
        // Skip first-boot SetupWizard inside Clone (we already configured its lock credential)
        // and pre-unlock its CE storage so entering Clone goes straight to its home screen.
        try {
            Settings.Secure.putIntForUser(
                context.contentResolver,
                Settings.Secure.USER_SETUP_COMPLETE,
                1,
                cloneId,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not mark USER_SETUP_COMPLETE for clone user $cloneId", e)
        }
        val dup = credential.duplicate()
        try {
            ActivityManager.getService().startUserInBackground(cloneId)
            lpu.verifyCredential(dup, cloneId, 0)
        } catch (e: Exception) {
            Log.w(TAG, "Could not pre-unlock newly created clone user $cloneId", e)
        } finally {
            dup.zeroize()
        }
        return cloneId
    }

    /** Updates the Clone space's lock-screen credential. */
    fun updateCloneCredential(
        context: Context,
        currentCredential: LockscreenCredential,
        newCredential: LockscreenCredential,
    ): Boolean {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return false
        val lpu = LockPatternUtils(context)
        return lpu.setLockCredential(newCredential, currentCredential, cloneId)
    }

    /** Switches between Main (user 0) and Clone space. */
    fun switchSpace(context: Context): Boolean {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return false
        val targetId = if (UserHandle.myUserId() == cloneId) UserHandle.USER_SYSTEM else cloneId
        return try {
            ActivityManager.getService().switchUser(targetId)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to user $targetId", e)
            false
        }
    }

    /** Applies the Calls & SMS policy to the Clone user. */
    fun applyCallsSmsPolicy(context: Context, allow: Boolean) {
        ExtSettings.SYSTEM_CLONE_ALLOW_CALLS_SMS.put(context, allow)
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return
        val um = context.getSystemService(UserManager::class.java) ?: return
        val handle = UserHandle.of(cloneId)
        um.setUserRestriction(UserManager.DISALLOW_OUTGOING_CALLS, !allow, handle)
        um.setUserRestriction(UserManager.DISALLOW_SMS, !allow, handle)
    }

    /** Deletes the System Clone space completely and cleans up any tagged switch fingerprint. */
    fun deleteCloneSpace(context: Context): Boolean {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return false

        // Remove the tagged switch finger from Main if present (user opted into a dedicated finger).
        val taggedMainFp = ExtSettings.SYSTEM_CLONE_FINGER_ID.get(context)
        if (taggedMainFp != 0) {
            try {
                val fpm = context.getSystemService(FingerprintManager::class.java)
                val match = fpm?.getEnrolledFingerprints(UserHandle.USER_SYSTEM)
                    ?.firstOrNull { it.biometricId == taggedMainFp }
                if (match != null) {
                    fpm.remove(match, UserHandle.USER_SYSTEM, null)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to remove tagged clone fingerprint", e)
            }
        }

        ExtSettings.SYSTEM_CLONE_FINGER_ID.put(context, 0)
        ExtSettings.SYSTEM_CLONE_RETURN_FINGER_ID.put(context, 0)
        ExtSettings.SYSTEM_CLONE_HIDE_ENTRY.put(context, false)
        ExtSettings.SYSTEM_CLONE_SHOW_QS_TILE.put(context, false)
        ExtSettings.SYSTEM_CLONE_USER_ID.put(context, UserHandle.USER_NULL)

        // If invoked from inside Clone, switch back to Main first before removing Clone.
        if (UserHandle.myUserId() == cloneId) {
            try {
                ActivityManager.getService().switchUser(UserHandle.USER_SYSTEM)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to switch to Main before deleting Clone", e)
            }
        }
        val um = context.getSystemService(UserManager::class.java) ?: return false
        return um.removeUser(cloneId)
    }

    /** Lists enrolled fingerprints for the current user so one can be tagged as the switch finger. */
    fun getCurrentUserFingerprints(context: Context): List<Fingerprint> {
        val fpm = context.getSystemService(FingerprintManager::class.java) ?: return emptyList()
        return try {
            if (!fpm.isHardwareDetected) emptyList()
            else fpm.getEnrolledFingerprints(UserHandle.myUserId()).orEmpty()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list fingerprints", e)
            emptyList()
        }
    }

    fun getCurrentSpaceSwitchFingerId(context: Context): Int =
        if (isInCloneSpace(context)) ExtSettings.SYSTEM_CLONE_RETURN_FINGER_ID.get(context)
        else ExtSettings.SYSTEM_CLONE_FINGER_ID.get(context)

    fun setCurrentSpaceSwitchFingerId(context: Context, fingerId: Int) {
        if (isInCloneSpace(context)) {
            ExtSettings.SYSTEM_CLONE_RETURN_FINGER_ID.put(context, fingerId)
        } else {
            ExtSettings.SYSTEM_CLONE_FINGER_ID.put(context, fingerId)
        }
    }

    /** Lists launchable apps from Main space along with whether each is installed in Clone. */
    fun getCloneableApps(context: Context): List<CloneableApp> {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return emptyList()
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved =
            pm.queryIntentActivitiesAsUser(mainIntent, 0, UserHandle.USER_SYSTEM)
                .map { it.activityInfo.packageName }
                .distinct()
                .filterNot { it == context.packageName || it == "com.android.systemui" }

        val clonePackages =
            pm.getInstalledApplicationsAsUser(0, cloneId).map { it.packageName }.toSet()

        return resolved.mapNotNull { pkg ->
            try {
                val appInfo = pm.getApplicationInfoAsUser(pkg, 0, UserHandle.USER_SYSTEM)
                // Show user-installed apps and updated system apps.
                val isUserFacing =
                    (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                if (!isUserFacing) return@mapNotNull null
                CloneableApp(
                    packageName = pkg,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    cloned = pkg in clonePackages,
                )
            } catch (e: Exception) {
                null
            }
        }.sortedBy { it.label.lowercase() }
    }

    /** Zero-copy installs or removes [packageName] in the Clone space. */
    fun setAppCloned(context: Context, packageName: String, clone: Boolean): Boolean {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM) return false
        val pm = context.packageManager
        return try {
            if (clone) {
                pm.installExistingPackageAsUser(packageName, cloneId) ==
                    PackageManager.INSTALL_SUCCEEDED
            } else {
                pm.deletePackageAsUser(packageName, null, 0, cloneId)
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update clone state ($clone) for $packageName", e)
            false
        }
    }

    /**
     * Copies (or moves) selected files from the current space into the opposite space's
     * Downloads/SystemCloner folder via MediaStore. Returns the number of transferred files.
     */
    fun transferUrisToOtherSpace(
        context: Context,
        uris: List<Uri>,
        moveOriginal: Boolean,
    ): Int {
        val cloneId = getCloneUserId(context)
        if (cloneId <= UserHandle.USER_SYSTEM || uris.isEmpty()) return 0
        val targetUserId =
            if (UserHandle.myUserId() == cloneId) UserHandle.USER_SYSTEM else cloneId
        val targetContext =
            try {
                context.createContextAsUser(UserHandle.of(targetUserId), 0)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to create target user context for $targetUserId", e)
                return 0
            }
        val targetCr = targetContext.contentResolver
        val srcCr = context.contentResolver
        var transferred = 0
        for (uri in uris) {
            try {
                val mime = srcCr.getType(uri) ?: "application/octet-stream"
                val displayName = resolveDisplayName(context, uri)
                val values =
                    ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                        put(MediaStore.Downloads.MIME_TYPE, mime)
                        put(
                            MediaStore.Downloads.RELATIVE_PATH,
                            "${Environment.DIRECTORY_DOWNLOADS}/SystemCloner",
                        )
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                val destUri =
                    targetCr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: continue
                var copied = false
                srcCr.openInputStream(uri)?.use { input ->
                    targetCr.openOutputStream(destUri)?.use { output ->
                        input.copyTo(output)
                        copied = true
                    }
                }
                if (copied) {
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    targetCr.update(destUri, done, null, null)
                    transferred++
                    if (moveOriginal) {
                        try {
                            DocumentsContract.deleteDocument(srcCr, uri)
                        } catch (e: Exception) {
                            Log.w(TAG, "Copied file but could not delete source $uri", e)
                        }
                    }
                } else {
                    targetCr.delete(destUri, null, null)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to transfer $uri to user $targetUserId", e)
            }
        }
        return transferred
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
        return "cloned_${System.currentTimeMillis()}"
    }
}
