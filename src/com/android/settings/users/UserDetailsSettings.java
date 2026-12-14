/*
 * Copyright (C) 2014 The Android Open Source Project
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

package com.android.settings.users;

import static android.app.admin.DevicePolicyResources.Strings.Settings.WORK_PROFILE_CONFIRM_REMOVE_MESSAGE;
import static android.app.admin.DevicePolicyResources.Strings.Settings.WORK_PROFILE_CONFIRM_REMOVE_TITLE;
import static android.os.UserHandle.USER_NULL;

import static com.android.settings.flags.Flags.showUserDetailsSettingsForSelf;
import static com.android.settings.flags.Flags.showSelectedUserInfoUserDetailsSettings;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.admin.DevicePolicyIdentifiers;
import android.app.admin.DevicePolicyManager;
import android.app.admin.EnforcingAdmin;
import android.app.admin.PolicyEnforcementInfo;
import android.app.admin.flags.Flags;
import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.UserInfo;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.Trace;
import android.os.UserHandle;
import android.os.UserManager;
import android.text.InputType;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import com.android.internal.util.UserIcons;
import com.android.internal.widget.LockPatternUtils;
import com.android.internal.widget.LockscreenCredential;
import com.android.settingslib.drawable.CircleFramedDrawable;
import com.android.settingslib.widget.LayoutPreference;
import com.google.android.material.button.MaterialButton;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;
import androidx.preference.TwoStatePreference;

import com.android.internal.util.UserIcons;
import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.Utils;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.password.ChooseLockSettingsHelper;
import com.android.settings.restriction.UserRestrictions;
import com.android.settingslib.RestrictedLockUtils;
import com.android.settingslib.RestrictedLockUtilsInternal;
import com.android.settingslib.RestrictedPreference;
import com.android.settingslib.datastore.HandlerExecutor;
import com.android.settingslib.datastore.KeyedObserver;
import com.android.settingslib.utils.CustomDialogHelper;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Settings screen for configuring, deleting or switching to a specific user.
 * It is shown when you tap on a user in the user management (UserSettings) screen.
 *
 * Arguments to this fragment must include the userId of the user (in EXTRA_USER_ID) for whom
 * to display controls.
 */
// LINT.IfChange
public class UserDetailsSettings extends SettingsPreferenceFragment
        implements Preference.OnPreferenceClickListener, Preference.OnPreferenceChangeListener {

    private static final String TAG = UserDetailsSettings.class.getSimpleName();

    private static final String KEY_SWITCH_USER = "switch_user";
    private static final String KEY_ENABLE_TELEPHONY_CALLING = "enable_calling";
    private static final String KEY_REMOVE_USER = "remove_user";
    private static final String KEY_SELECTED_USER = "selected_user";
    private static final String KEY_SELECTED_USER_CATEGORY = "selected_user_category";
    private static final String KEY_GRANT_ADMIN = "user_grant_admin";
    private static final String KEY_APP_AND_CONTENT_ACCESS = "app_and_content_access";
    private static final String KEY_APP_COPYING = "app_copying";
    private static final String KEY_USER_DETAILS_SETTINGS_SCREEN = "user_details_settings_screen";
    private static final String KEY_USER_HEADER = "user_details_header";

    private static final String KEY_APP_INSTALLS = "app_installs";
    private static final String KEY_RUN_IN_BACKGROUND = "allow_run_in_background";
    private static final String KEY_DURESS_DELETE_CREDENTIAL = "user_duress_delete_credential";

    /** Integer extra containing the userId to manage */
    static final String EXTRA_USER_ID = "user_id";

    private static final int DIALOG_CONFIRM_REMOVE = 1;
    private static final int DIALOG_CONFIRM_ENABLE_CALLING_AND_SMS = 2;
    private static final int DIALOG_SETUP_USER = 3;
    private static final int DIALOG_CONFIRM_RESET_GUEST = 4;
    private static final int DIALOG_CONFIRM_RESET_GUEST_AND_SWITCH_USER = 5;
    private static final int DIALOG_CONFIRM_REVOKE_ADMIN = 6;
    private static final int DIALOG_CONFIRM_GRANT_ADMIN = 7;
    private static final int DIALOG_DELETE_LAST_ADMIN = 8;
    private static final int DIALOG_REVOKE_LAST_ADMIN = 9;

    /** Whether to enable the app_copying fragment. */
    private static final boolean SHOW_APP_COPYING_PREF = true;
    private static final int MESSAGE_PADDING = 20;
    @VisibleForTesting
    static final int REQUEST_CONFIRM_REMOVE = 1;
    private static final int REQUEST_CONFIRM_DURESS_DELETE = 2;

    private UserManager mUserManager;
    private UserCapabilities mUserCaps;
    private ActivityResultLauncher mUserRemovalCredentialConfirmationActivityResultLauncher;
    private ActivityResultLauncher mDuressDeleteAuthLauncher;
    private boolean mGuestUserAutoCreated;
    private final AtomicBoolean mGuestCreationScheduled = new AtomicBoolean();

    @VisibleForTesting
    RestrictedPreference mSwitchUserPref;
    private TwoStatePreference mPhonePref;
    @VisibleForTesting
    Preference mAppAndContentAccessPref;
    @VisibleForTesting
    Preference mAppCopyingPref;
    @VisibleForTesting
    Preference mRemoveUserPref;
    @VisibleForTesting
    TwoStatePreference mGrantAdminPref;
    Preference mAppsInstallsPref;
    private SwitchPreferenceCompat mRunInBackgroundPref;
    private LayoutPreference mHeaderPref;
    private ImageView mHeaderAvatar;
    private ImageView mHeaderColorBadge;
    private View mReorderRow;
    private MaterialButton mBtnMoveUp;
    private MaterialButton mBtnMoveDown;
    private Preference mDuressDeletePref;

    @VisibleForTesting
    UserPreference mSelectedUserPref;

    @VisibleForTesting
    /** The user being studied (not the user doing the studying). */
    UserInfo mUserInfo;
    private com.android.settings.users.UserRestrictions userRestrictions;

    @Nullable
    private KeyedObserver<String> mUserRestrictionsObserver;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.USER_DETAILS;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);

        final Context context = getActivity();
        mUserManager = (UserManager) context.getSystemService(Context.USER_SERVICE);
        mUserCaps = UserCapabilities.create(context);
        addPreferencesFromResource(R.xml.user_details_settings);

        mGuestUserAutoCreated = getPrefContext().getResources().getBoolean(
                com.android.internal.R.bool.config_guestUserAutoCreated);

        initialize(context, getArguments());
        mUserRemovalCredentialConfirmationActivityResultLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> onRemoveUserConfirmationActivityLauncherResult(result));
        mDuressDeleteAuthLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        showUserDuressDeleteDialog();
                    }
                });

        mUserRestrictionsObserver = (key, reason) -> {
            if (mRemoveUserPref instanceof RestrictedPreference) {
                ((RestrictedPreference) mRemoveUserPref).checkRestrictionAndSetDisabled(
                        UserManager.DISALLOW_REMOVE_USER);
            }
        };

        UserRestrictions.Companion.get(context).addObserver(
                UserManager.DISALLOW_REMOVE_USER,
                mUserRestrictionsObserver,
                HandlerExecutor.Companion.getMain()
        );
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mUserRestrictionsObserver != null) {
            Context context = getContext();
            if (context != null) {
                UserRestrictions.Companion.get(context).removeObserver(
                        UserManager.DISALLOW_REMOVE_USER,
                        mUserRestrictionsObserver
                );
            }
            mUserRestrictionsObserver = null;
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        mSwitchUserPref.setEnabled(canSwitchUserNow() && mUserCaps.mUserSwitcherEnabled);
        if (mUserInfo.isGuest() && mGuestUserAutoCreated) {
            mRemoveUserPref.setEnabled((mUserInfo.flags & UserInfo.FLAG_INITIALIZED) != 0);
        }
        mAppsInstallsPref.setSummary(UserAppsInstallSettings.getDescription(
                requireContext(), userRestrictions));
        mAppCopyingPref.setEnabled(!userRestrictions.isSet(UserManager.DISALLOW_INSTALL_APPS));
        refreshHeaderAvatar();
        setUpReorderButtons();
        updateDuressDeleteSummary();
    }

    @Override
    public boolean onPreferenceClick(Preference preference) {
        if (preference != null && preference.getKey() != null) {
            mMetricsFeatureProvider.logSettingsTileClick(preference.getKey(), getMetricsCategory());
        }
        if (preference == mRemoveUserPref) {
            mMetricsFeatureProvider.action(getActivity(),
                    UserMetricsUtils.getRemoveUserMetricCategory(mUserInfo));
            if (canDeleteUser()) {
                if (mUserInfo.isGuest()) {
                    showDialog(DIALOG_CONFIRM_RESET_GUEST);
                } else if (isLastAdminUser()) {
                    showDialog(DIALOG_DELETE_LAST_ADMIN);
                } else {
                    showDialog(DIALOG_CONFIRM_REMOVE);
                }
                return true;
            }
        } else if (preference == mSwitchUserPref) {
            mMetricsFeatureProvider.action(getActivity(),
                    UserMetricsUtils.getSwitchUserMetricCategory(mUserInfo));
            if (canSwitchUserNow()) {
                if (shouldShowSetupPromptDialog()) {
                    showDialog(DIALOG_SETUP_USER);
                } else if (mUserCaps.mIsGuest && mUserCaps.mIsEphemeral) {
                    // if we are switching away from a ephemeral guest then,
                    // show a dialog that guest user will be reset and then switch
                    // the user
                    showDialog(DIALOG_CONFIRM_RESET_GUEST_AND_SWITCH_USER);
                } else {
                    switchUser();
                }
                return true;
            }
        } else if (preference == mAppAndContentAccessPref) {
            openAppAndContentAccessScreen(false);
            return true;
        } else if (preference == mAppCopyingPref) {
            openAppCopyingScreen();
            return true;
        } else if (preference == mAppsInstallsPref) {
            UserAppsInstallSettings.launch(preference, mUserInfo.id);
            return true;
        } else if (preference == mDuressDeletePref) {
            if (!runDuressDeleteKeyguardConfirmation()) {
                showUserDuressDeleteDialog();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mPhonePref) {
            if (Boolean.TRUE.equals(newValue)) {
                mMetricsFeatureProvider.action(getActivity(),
                        SettingsEnums.ACTION_ENABLE_USER_CALL);
                showDialog(DIALOG_CONFIRM_ENABLE_CALLING_AND_SMS);
                return false;
            }
            mMetricsFeatureProvider.action(getActivity(),
                    SettingsEnums.ACTION_DISABLE_USER_CALL);
            enableCallsAndSms(false);
        } else if (preference == mGrantAdminPref) {
            if (Boolean.FALSE.equals(newValue)) {
                mMetricsFeatureProvider.action(getActivity(),
                        SettingsEnums.ACTION_REVOKE_ADMIN_FROM_SETTINGS);
                if (isLastAdminUser()) {
                    showDialog(DIALOG_REVOKE_LAST_ADMIN);
                } else {
                    showDialog(DIALOG_CONFIRM_REVOKE_ADMIN);
                }
            } else {
                mMetricsFeatureProvider.action(getActivity(),
                        SettingsEnums.ACTION_GRANT_ADMIN_FROM_SETTINGS);
                showDialog(DIALOG_CONFIRM_GRANT_ADMIN);
            }
            return false;
        } else if (preference == mRunInBackgroundPref) {
            userRestrictions.set(UserManager.DISALLOW_RUN_IN_BACKGROUND, !((boolean) newValue));
            return true;
        }

        return true;
    }

    @Override
    public int getDialogMetricsCategory(int dialogId) {
        switch (dialogId) {
            case DIALOG_CONFIRM_REMOVE:
            case DIALOG_CONFIRM_RESET_GUEST:
            case DIALOG_CONFIRM_RESET_GUEST_AND_SWITCH_USER:
                return SettingsEnums.DIALOG_USER_REMOVE;
            case DIALOG_CONFIRM_ENABLE_CALLING_AND_SMS:
                return SettingsEnums.DIALOG_USER_ENABLE_CALLING_AND_SMS;
            case DIALOG_CONFIRM_REVOKE_ADMIN:
                return SettingsEnums.DIALOG_REVOKE_USER_ADMIN;
            case DIALOG_CONFIRM_GRANT_ADMIN:
                return SettingsEnums.DIALOG_GRANT_USER_ADMIN;
            case DIALOG_SETUP_USER:
                return SettingsEnums.DIALOG_USER_SETUP;
            case DIALOG_DELETE_LAST_ADMIN:
            case DIALOG_REVOKE_LAST_ADMIN:
                return SettingsEnums.DIALOG_CANNOT_REMOVE_LAST_ADMIN_USER;
            default:
                return 0;
        }
    }

    @Override
    public Dialog onCreateDialog(int dialogId) {
        Context context = getActivity();
        if (context == null) {
            return null;
        }
        switch (dialogId) {
            case DIALOG_CONFIRM_REMOVE:
                return createRemoveUserDialog(context);
            case DIALOG_CONFIRM_ENABLE_CALLING_AND_SMS:
                return UserDialogs.createEnablePhoneCallsAndSmsDialog(getActivity(),
                        (dialog, which) -> enableCallsAndSms(true));
            case DIALOG_SETUP_USER:
                return UserDialogs.createSetupUserDialog(getActivity(),
                        (dialog, which) -> {
                            if (canSwitchUserNow()) {
                                switchUser();
                            }
                        });
            case DIALOG_CONFIRM_RESET_GUEST:
                if (mGuestUserAutoCreated) {
                    return UserDialogs.createResetGuestDialog(getActivity(),
                            (dialog, which) -> resetGuest());
                } else {
                    return UserDialogs.createRemoveGuestDialog(getActivity(),
                            (dialog, which) -> resetGuest());
                }
            case DIALOG_CONFIRM_RESET_GUEST_AND_SWITCH_USER:
                if (mGuestUserAutoCreated) {
                    return UserDialogs.createResetGuestDialog(getActivity(),
                            (dialog, which) -> switchUser());
                } else {
                    return UserDialogs.createRemoveGuestDialog(getActivity(),
                            (dialog, which) -> switchUser());
                }
            case DIALOG_CONFIRM_REVOKE_ADMIN:
                return createRevokeAdminDialog(getContext());
            case DIALOG_CONFIRM_GRANT_ADMIN:
                return createGrantAdminDialog(getContext());
            case DIALOG_DELETE_LAST_ADMIN:
                return createDeleteLastAdminDialog(getContext());
            case DIALOG_REVOKE_LAST_ADMIN:
                return createRevokeLastAdminDialog(getContext());
        }
        throw new IllegalArgumentException("Unsupported dialogId " + dialogId);
    }

    private Dialog createRemoveUserDialog(Context context) {
        CustomDialogHelper dialogHelper = new CustomDialogHelper(context);
        dialogHelper.setIcon(context.getDrawable(R.drawable.ic_person_remove));
        dialogHelper.setMessagePadding(MESSAGE_PADDING);
        dialogHelper.setPositiveButton(
                R.string.user_delete_button,
                view -> {
                    removeUserWithAuthCheck();
                    dialogHelper.getDialog().dismiss();
                });
        dialogHelper.setBackButton(
                R.string.cancel,
                view -> {
                    dialogHelper.getDialog().dismiss();
                });

        if (mUserInfo.isManagedProfile()) {
            DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
            dialogHelper.setTitle(
                    dpm.getResources()
                            .getString(
                                    WORK_PROFILE_CONFIRM_REMOVE_TITLE,
                                    () ->
                                            context.getString(
                                                    R.string.work_profile_confirm_remove_title)));
            View view = UserDialogs.createRemoveManagedUserDialogView(context, mUserInfo.id);
            if (view != null) {
                dialogHelper.addCustomView(view);
                dialogHelper.setCustomLayoutPadding(0, 0, 0, MESSAGE_PADDING);
                dialogHelper.setVisibility(CustomDialogHelper.MESSAGE, false);
            } else {
                final int defaultWorkProfileConfirmRemoveMessageResourceId =
                        Flags.removeManagedEsimOnWorkProfileDeletion()
                                ? R.string.work_profile_confirm_remove_message_with_esim
                                : R.string.work_profile_confirm_remove_message;
                dialogHelper.setMessage(
                        dpm.getResources().getString(
                                WORK_PROFILE_CONFIRM_REMOVE_MESSAGE,
                                () -> context.getString(
                                        defaultWorkProfileConfirmRemoveMessageResourceId)));
            }
        } else if (UserHandle.myUserId() == mUserInfo.id) {
            dialogHelper.setTitle(R.string.user_confirm_remove_self_title);
            dialogHelper.setMessage(R.string.user_confirm_remove_self_message);
        } else if (mUserInfo.isRestricted()) {
            dialogHelper.setTitle(R.string.user_profile_confirm_remove_title);
            dialogHelper.setMessage(R.string.user_profile_confirm_remove_message);
        } else {
            dialogHelper.setTitle(R.string.user_confirm_remove_title);
            dialogHelper.setMessage(R.string.user_confirm_remove_message);
        }
        return dialogHelper.getDialog();
    }

    /**
     * Creates dialog to confirm revoking admin rights.
     * @return created confirmation dialog
     */
    private Dialog createRevokeAdminDialog(Context context) {
        CustomDialogHelper dialogHelper = new CustomDialogHelper(context);
        dialogHelper.setIcon(
                context.getDrawable(com.android.settingslib.R.drawable.ic_admin_panel_settings));
        if (mUserInfo.id == UserHandle.myUserId()) {
            dialogHelper.setTitle(R.string.user_revoke_admin_for_self_confirm_title);
            dialogHelper.setMessage(R.string.user_revoke_admin_for_self_confirm_message);
        } else {
            dialogHelper.setTitle(R.string.user_revoke_admin_confirm_title);
            dialogHelper.setMessage(R.string.user_revoke_admin_confirm_message);
        }
        dialogHelper.setMessagePadding(MESSAGE_PADDING);
        dialogHelper.setPositiveButton(R.string.remove, view -> {
            updateUserAdminStatus(false);
            dialogHelper.getDialog().dismiss();
        });
        dialogHelper.setBackButton(R.string.cancel, view -> {
            dialogHelper.getDialog().dismiss();
        });
        return dialogHelper.getDialog();
    }

    /**
     * Creates dialog to confirm granting admin rights.
     *
     * @return created confirmation dialog
     */
    private Dialog createGrantAdminDialog(Context context) {
        CustomDialogHelper dialogHelper = new CustomDialogHelper(context);
        dialogHelper.setIcon(
                context.getDrawable(com.android.settingslib.R.drawable.ic_admin_panel_settings));
        dialogHelper.setTitle(com.android.settingslib.R.string.user_grant_admin_title);
        dialogHelper.setMessage(com.android.settingslib.R.string.user_grant_admin_message);
        dialogHelper.setMessagePadding(MESSAGE_PADDING);
        dialogHelper.setPositiveButton(com.android.settingslib.R.string.user_grant_admin_button,
                view -> {
                    updateUserAdminStatus(true);
                    dialogHelper.getDialog().dismiss();
                });
        dialogHelper.setBackButton(R.string.cancel, view -> {
            dialogHelper.getDialog().dismiss();
        });
        return dialogHelper.getDialog();
    }

    private Dialog createDeleteLastAdminDialog(Context context) {
        CustomDialogHelper dialogHelper = new CustomDialogHelper(context);
        dialogHelper.setIcon(context.getDrawable(R.drawable.ic_person_remove));
        dialogHelper.setTitle(R.string.user_remove_last_admin_title);
        dialogHelper.setMessage(R.string.user_remove_last_admin_message);
        dialogHelper.setMessagePadding(MESSAGE_PADDING);
        dialogHelper.setPositiveButton(R.string.okay,
                view -> {
                    dialogHelper.getDialog().dismiss();
                });
        return dialogHelper.getDialog();
    }

    private Dialog createRevokeLastAdminDialog(Context context) {
        CustomDialogHelper dialogHelper = new CustomDialogHelper(context);
        dialogHelper.setIcon(context.getDrawable(R.drawable.ic_remove_moderator));
        dialogHelper.setTitle(R.string.user_revoke_last_admin_title);
        dialogHelper.setMessage(R.string.user_revoke_last_admin_message);
        dialogHelper.setMessagePadding(MESSAGE_PADDING);
        dialogHelper.setPositiveButton(R.string.okay,
                view -> {
                    dialogHelper.getDialog().dismiss();
                });
        return dialogHelper.getDialog();
    }

    /**
     * Erase the current guest user and create a new one in the background. UserSettings will
     * handle guest creation after receiving the {@link UserSettings.RESULT_GUEST_REMOVED} result.
     */
    private void resetGuest() {
        // Just to be safe, check that the selected user is a guest
        if (!mUserInfo.isGuest()) {
            return;
        }
        mMetricsFeatureProvider.action(getActivity(),
                SettingsEnums.ACTION_USER_GUEST_EXIT_CONFIRMED);

        mUserManager.removeUser(mUserInfo.id);
        setResult(UserSettings.RESULT_GUEST_REMOVED);
        finishFragment();
    }

    @VisibleForTesting
    @Override
    protected void showDialog(int dialogId) {
        super.showDialog(dialogId);
    }

    private void setSelectedUserAdminSummary(boolean isAdmin) {
        if (isAdmin) {
            mSelectedUserPref.setSummary(R.string.user_admin);
        } else {
            mSelectedUserPref.setSummary(null);
        }
    }

    private void finishLoadProfile(String profileName) {
        if (getActivity() == null) {
            return;
        }

        if (mUserInfo.id == UserHandle.myUserId()) {
            mSelectedUserPref.setTitle(getString(R.string.user_you, profileName));
        } else {
            mSelectedUserPref.setTitle(profileName);
        }

        setSelectedUserAdminSummary(mUserInfo.isAdmin());

        Bitmap b = mUserManager.getUserIcon(mUserInfo.id);
        if (b != null) {
            mSelectedUserPref.setIcon(UserIconUtils.encircleUserIcon(getActivity(), b));
        }
    }

    @VisibleForTesting
    void initializeSelectedUserPreference() {
        mSelectedUserPref = findPreference(KEY_SELECTED_USER);
        UserInfo user = mUserInfo;

        new AsyncTask<Void, Void, String>() {
            @Override
            protected void onPostExecute(String result) {
                finishLoadProfile(result);
            }

            @Override
            protected String doInBackground(Void... values) {
                if (user.iconPath == null || user.iconPath.equals("")) {
                    // Assign profile photo.
                    UserIconUtils.copyMeProfilePhoto(getActivity(), user);
                }
                return user.name;
            }
        }.execute();
    }

    @VisibleForTesting
    void initialize(Context context, Bundle arguments) {
        int userId = arguments != null ? arguments.getInt(EXTRA_USER_ID, USER_NULL) : USER_NULL;
        if (userId == USER_NULL) {
            throw new IllegalStateException("Arguments to this fragment must contain the user id");
        }
        boolean isNewUser =
                arguments.getBoolean(AppRestrictionsFragment.EXTRA_NEW_USER, false);
        mUserInfo = mUserManager.getUserInfo(userId);
        userRestrictions = com.android.settings.users.UserRestrictions.createInstance(mUserManager, mUserInfo);

        mSwitchUserPref = findPreference(KEY_SWITCH_USER);
        mPhonePref = findPreference(KEY_ENABLE_TELEPHONY_CALLING);
        mRemoveUserPref = findPreference(KEY_REMOVE_USER);
        mAppAndContentAccessPref = findPreference(KEY_APP_AND_CONTENT_ACCESS);
        mAppCopyingPref = findPreference(KEY_APP_COPYING);
        mGrantAdminPref = findPreference(KEY_GRANT_ADMIN);

        removePreference(KEY_SELECTED_USER_CATEGORY);
        if (!showSelectedUserInfoUserDetailsSettings()) {
            // Until showSelectedUserInfoUserDetailsSettings is launched, we need to set the
            // title of the user details settings screen to the user's name.
            findPreference(KEY_USER_DETAILS_SETTINGS_SCREEN).setTitle(mUserInfo.name);
        }
        mGrantAdminPref.setChecked(mUserInfo.isAdmin());
        mAppsInstallsPref = findPreference(KEY_APP_INSTALLS);
        mRunInBackgroundPref = findPreference(KEY_RUN_IN_BACKGROUND);
        mDuressDeletePref = findPreference(KEY_DURESS_DELETE_CREDENTIAL);
        mHeaderPref = findPreference(KEY_USER_HEADER);
        setUpHeader(context);

        mSwitchUserPref.setVisible(mUserCaps.mUserSwitchingUiEnabled
                && UserHandle.myUserId() != mUserInfo.id);

        mSwitchUserPref.setTitle(
                context.getString(com.android.settingslib.R.string.user_switch_to_user,
                        mUserInfo.name));

        if (mUserCaps.mDisallowSwitchUser) {
            if (Flags.policyTransparencyRefactorEnabled()) {
                mSwitchUserPref.setDisabledByAdmin(
                        mUserCaps.mDisallowSwitchUserRestrictionEnforcementInfo
                                .getMostImportantEnforcingAdmin());
            } else {
                mSwitchUserPref.setDisabledByAdmin(
                        RestrictedLockUtilsInternal.getDeviceOwner(context));
            }
        } else {
            mSwitchUserPref.setDisabledByAdmin((EnforcingAdmin) null);
            mSwitchUserPref.setEnabled(mUserCaps.mUserSwitcherEnabled);
            mSwitchUserPref.setSelectable(mUserCaps.mUserSwitcherEnabled);
            mSwitchUserPref.setOnPreferenceClickListener(this);
        }
        if (isChangingAdminStatusRestricted()) {
            removePreference(KEY_GRANT_ADMIN);
        }

        if (mUserManager.isAdminUser() || canRemoveSelf()) {
            if (mUserInfo.isGuest()) {
                mRemoveUserPref.setTitle(
                        mGuestUserAutoCreated
                                ? com.android.settingslib.R.string.guest_reset_guest
                                : com.android.settingslib.R.string.guest_exit_guest);
                if (mGuestUserAutoCreated) {
                    mRemoveUserPref.setEnabled((mUserInfo.flags & UserInfo.FLAG_INITIALIZED) != 0);
                }
            } else {
                mRemoveUserPref.setTitle(R.string.user_remove_user);
            }
            mRemoveUserPref.setOnPreferenceClickListener(this);
        } else {
            removePreference(KEY_REMOVE_USER);
        }

        if (!mUserManager.isAdminUser()) { // not allow calls for non admin users.
            removePreference(KEY_ENABLE_TELEPHONY_CALLING);
            removePreference(KEY_APP_AND_CONTENT_ACCESS);
            removePreference(KEY_APP_COPYING);
            removePreference(KEY_APP_INSTALLS);
            removePreference(KEY_RUN_IN_BACKGROUND);
            removePreference(KEY_DURESS_DELETE_CREDENTIAL);
            mDuressDeletePref = null;
        } else {
            if (!Utils.isVoiceCapable(context)) { // no telephony
                removePreference(KEY_ENABLE_TELEPHONY_CALLING);
            }
            if (mUserInfo.isMain()) {
                removePreference(KEY_ENABLE_TELEPHONY_CALLING);
            }
            if (mUserInfo.isRestricted()) {
                removePreference(KEY_ENABLE_TELEPHONY_CALLING);
                if (isNewUser) {
                    // for newly created restricted users we should open the apps and content access
                    // screen to initialize the default restrictions
                    openAppAndContentAccessScreen(true);
                }
            } else {
                removePreference(KEY_APP_AND_CONTENT_ACCESS);
            }

            if (mUserInfo.isGuest()) {
                removePreference(KEY_ENABLE_TELEPHONY_CALLING);
                if (!SHOW_APP_COPYING_PREF) {
                    removePreference(KEY_APP_COPYING);
                }
                removePreference(KEY_RUN_IN_BACKGROUND);
            } else {
                mPhonePref.setChecked(!mUserManager.hasUserRestriction(
                        UserManager.DISALLOW_OUTGOING_CALLS, new UserHandle(userId)));
                mRunInBackgroundPref.setChecked(!userRestrictions.isSet(
                        UserManager.DISALLOW_RUN_IN_BACKGROUND));
            }

            // Remove preference KEY_REMOVE_USER if DISALLOW_REMOVE_USER restriction is set
            // on the current user or the user selected in user details settings is a main user.
            if (isRemoveUserDisallowed(context) || mUserInfo.isMain()) {
                removePreference(KEY_REMOVE_USER);
            }
            if (isRemoveUserDisallowed(context) || mUserInfo.isMain() || mUserInfo.isGuest()) {
                removePreference(KEY_DURESS_DELETE_CREDENTIAL);
                mDuressDeletePref = null;
            } else if (mDuressDeletePref != null) {
                mDuressDeletePref.setOnPreferenceClickListener(this);
                updateDuressDeleteSummary();
            }

            mAppsInstallsPref.setOnPreferenceClickListener(this);
            mPhonePref.setOnPreferenceChangeListener(this);
            mGrantAdminPref.setOnPreferenceChangeListener(this);
            mAppAndContentAccessPref.setOnPreferenceClickListener(this);
            mAppCopyingPref.setOnPreferenceClickListener(this);
            mRunInBackgroundPref.setOnPreferenceChangeListener(this);
        }
    }

    @VisibleForTesting
    boolean canDeleteUser() {
        if ((!mUserManager.isAdminUser() && !canRemoveSelf()) || mUserInfo.isMain()) {
            return false;
        }

        Context context = getActivity();
        if (context == null) {
            return false;
        }

        return !isRemoveUserDisabledByAdmin(context);
    }

    private boolean isRemoveUserDisabledByAdmin(Context context) {
        if (Flags.policyTransparencyRefactorEnabled()) {
            PolicyEnforcementInfo info = getEnforcingAdminInfoForRestriction(context,
                    UserManager.DISALLOW_REMOVE_USER);
            if (info.shouldShowEnforcingAdminDetails()) {
                RestrictedLockUtils.sendShowAdminSupportDetailsIntent(
                        context,
                        info.getMostImportantEnforcingAdmin(),
                        UserManager.DISALLOW_REMOVE_USER);
            }
            return info.isEnforced();
        } else {
            final RestrictedLockUtils.EnforcedAdmin removeDisallowedAdmin =
                    RestrictedLockUtilsInternal.checkIfRestrictionEnforced(context,
                            UserManager.DISALLOW_REMOVE_USER, UserHandle.myUserId());
            if (removeDisallowedAdmin != null) {
                RestrictedLockUtils.sendShowAdminSupportDetailsIntent(context,
                        removeDisallowedAdmin);
                return true;
            }
            return false;
        }
    }

    /** The profiles as Multiple users lists them: the chosen order, then by serial number. */
    private java.util.List<Integer> displayedUserIds() {
        final java.util.List<Integer> order =
                android.ext.settings.UserDisplayOrder.get(requireContext());
        return mUserManager.getAliveUsers().stream()
                .filter(UserInfo::isUiSwitchableHumanUser)
                .filter(u -> !u.isGuest())
                .sorted((a, b) -> {
                    final int byOrder = Integer.compare(
                            android.ext.settings.UserDisplayOrder.rank(order, a.id),
                            android.ext.settings.UserDisplayOrder.rank(order, b.id));
                    return byOrder != 0 ? byOrder
                            : Integer.compare(a.serialNumber, b.serialNumber);
                })
                .map(u -> u.id)
                .collect(java.util.stream.Collectors.toList());
    }

    /** Sets up the top user avatar header with color badge and inline move up/down buttons. */
    private void setUpHeader(Context context) {
        if (mHeaderPref == null) return;
        mHeaderAvatar = mHeaderPref.findViewById(R.id.user_details_avatar);
        mHeaderColorBadge = mHeaderPref.findViewById(R.id.user_details_color_badge);
        final TextView tvName = mHeaderPref.findViewById(R.id.user_details_name);
        final TextView tvRole = mHeaderPref.findViewById(R.id.user_details_role);
        mReorderRow = mHeaderPref.findViewById(R.id.user_details_reorder_row);
        mBtnMoveUp = mHeaderPref.findViewById(R.id.btn_user_move_up);
        mBtnMoveDown = mHeaderPref.findViewById(R.id.btn_user_move_down);

        if (tvName != null) {
            tvName.setText(mUserInfo.name);
        }
        if (tvRole != null) {
            if (mUserInfo.isGuest()) {
                tvRole.setText(com.android.internal.R.string.guest_name);
                tvRole.setVisibility(View.VISIBLE);
            } else if (mUserInfo.isAdmin()) {
                tvRole.setText(R.string.user_admin);
                tvRole.setVisibility(View.VISIBLE);
            } else {
                tvRole.setVisibility(View.GONE);
            }
        }

        final boolean canChangeColor = !mUserInfo.isGuest()
                && (mUserManager.isAdminUser() || mUserInfo.id == UserHandle.myUserId());
        if (mHeaderColorBadge != null) {
            if (canChangeColor) {
                final GradientDrawable bg = new GradientDrawable();
                bg.setShape(GradientDrawable.OVAL);
                bg.setColor(context.getColor(
                        com.android.settingslib.widget.theme.R.color.settingslib_materialColorPrimary));
                mHeaderColorBadge.setBackground(bg);
                mHeaderColorBadge.setVisibility(View.VISIBLE);
                final View.OnClickListener openColor = v -> UserAvatarColorPicker.show(
                        requireActivity(), mUserManager, mUserInfo.id, this::refreshHeaderAvatar);
                mHeaderColorBadge.setOnClickListener(openColor);
                if (mHeaderAvatar != null) mHeaderAvatar.setOnClickListener(openColor);
            } else {
                mHeaderColorBadge.setVisibility(View.GONE);
            }
        }

        if (mBtnMoveUp != null) {
            mBtnMoveUp.setOnClickListener(v -> {
                android.ext.settings.UserDisplayOrder.move(
                        requireContext(), displayedUserIds(), mUserInfo.id, -1);
                setUpReorderButtons();
            });
        }
        if (mBtnMoveDown != null) {
            mBtnMoveDown.setOnClickListener(v -> {
                android.ext.settings.UserDisplayOrder.move(
                        requireContext(), displayedUserIds(), mUserInfo.id, 1);
                setUpReorderButtons();
            });
        }

        refreshHeaderAvatar();
        setUpReorderButtons();
    }

    private void refreshHeaderAvatar() {
        if (mHeaderAvatar == null || mUserInfo == null) return;
        final Context ctx = getContext();
        if (ctx == null) return;
        final Bitmap icon = mUserManager.getUserIcon(mUserInfo.id);
        if (icon != null) {
            mHeaderAvatar.setImageDrawable(CircleFramedDrawable.getInstance(ctx, icon));
        } else {
            mHeaderAvatar.setImageDrawable(
                    UserIcons.getDefaultUserIcon(ctx.getResources(), mUserInfo.id, false));
        }
    }

    /** Inline "Move up" and "Move down" buttons below the avatar, before main settings. */
    private void setUpReorderButtons() {
        if (mReorderRow == null) return;
        final java.util.List<Integer> ids = displayedUserIds();
        final int index = ids.indexOf(mUserInfo.id);
        final boolean show = mUserManager.isAdminUser() && index >= 0 && ids.size() > 1;
        mReorderRow.setVisibility(show ? View.VISIBLE : View.GONE);
        if (mBtnMoveUp != null) {
            mBtnMoveUp.setEnabled(index > 0);
        }
        if (mBtnMoveDown != null) {
            mBtnMoveDown.setEnabled(index >= 0 && index < ids.size() - 1);
        }
    }

    @VisibleForTesting
    boolean canSwitchUserNow() {
        return mUserManager.getUserSwitchability() == UserManager.SWITCHABILITY_STATUS_OK;
    }

    @VisibleForTesting
    void switchUser() {
        Trace.beginSection("UserDetailSettings.switchUser");
        try {
            if (mUserCaps.mIsGuest && mUserCaps.mIsEphemeral) {
                int guestUserId = UserHandle.myUserId();
                // Using markGuestForDeletion allows us to create a new guest before this one is
                // fully removed.
                boolean marked = mUserManager.markGuestForDeletion(guestUserId);
                if (!marked) {
                    Log.w(TAG, "Couldn't mark the guest for deletion for user " + guestUserId);
                    return;
                }
            }
            ActivityManager.getService().switchUser(mUserInfo.id);
        } catch (RemoteException re) {
            Log.e(TAG, "Error while switching to other user.");
        } finally {
            Trace.endSection();
            finishFragment();
        }
    }

    private void enableCallsAndSms(boolean enabled) {
        mPhonePref.setChecked(enabled);
        int[] userProfiles = mUserManager.getProfileIdsWithDisabled(mUserInfo.id);
        for (int userId : userProfiles) {
            UserHandle user = UserHandle.of(userId);
            mUserManager.setUserRestriction(UserManager.DISALLOW_OUTGOING_CALLS, !enabled, user);
            mUserManager.setUserRestriction(UserManager.DISALLOW_SMS, !enabled, user);
        }
    }

    /**
     * Sets admin status of selected user. Method is called when toggle in
     * user details settings is switched.
     *
     * @param isSetAdmin indicates if user admin status needs to be set to true.
     */
    private void updateUserAdminStatus(boolean isSetAdmin) {
        mGrantAdminPref.setChecked(isSetAdmin);
        if (!isSetAdmin) {
            mUserManager.revokeUserAdmin(mUserInfo.id);
            if (mUserInfo.id == UserHandle.myUserId()) {
                // Hides the toggle after an admin self-revokes their admin status, as they can no
                // longer modify it.
                mGrantAdminPref.setVisible(false);
            }
        } else if ((mUserInfo.flags & UserInfo.FLAG_ADMIN) == 0) {
            mUserManager.setUserAdmin(mUserInfo.id);
        }
        if (showSelectedUserInfoUserDetailsSettings()) {
            setSelectedUserAdminSummary(isSetAdmin);
        }
    }

    private void removeUserWithAuthCheck() {
        if (runUserRemovalKeyguardConfirmation()) {
            // User deletion will be handled when the credential authentication result is successful
            return;
        }
        removeUser();
    }

    private void removeUser() {
        Toast.makeText(getPrefContext(), R.string.user_deleted_confirmation_toast,
                Toast.LENGTH_LONG).show();
        if (mUserInfo.id == UserHandle.myUserId()) {
            removeThisUser();
        } else {
            mUserManager.removeUser(mUserInfo.id);
            finishFragment();
        }
    }

    private void removeThisUser() {
        if (!canSwitchUserNow()) {
            Log.w(TAG, "Cannot remove current user when switching is disabled");
            return;
        }
        try {
            mUserManager.removeUserWhenPossible(
                    UserHandle.of(UserHandle.myUserId()), /* overrideDevicePolicy= */ false);
            ActivityManager.getService().switchUser(
                    mUserManager.getPreviousForegroundUser().getIdentifier());
        } catch (RemoteException re) {
            Log.e(TAG, "Unable to remove self user");
        }
    }

    /**
     * Shows keyguard validation activity if screen lock is set for the current user. If screen lock
     * is not set up, no activity is launched.
     *
     * @return true if the authentication activity has been launched.
     */
    @VisibleForTesting
    boolean runUserRemovalKeyguardConfirmation() {
        final ChooseLockSettingsHelper.Builder builder =
                new ChooseLockSettingsHelper.Builder(getActivity(), this);
        return builder
                .setActivityResultLauncher(mUserRemovalCredentialConfirmationActivityResultLauncher)
                .setRequestCode(REQUEST_CONFIRM_REMOVE)
                .setUserId(UserHandle.myUserId())
                .show();
    }

    private void onRemoveUserConfirmationActivityLauncherResult(ActivityResult result) {
        if (result.getResultCode() == Activity.RESULT_OK) {
            removeUser();
        }
    }

    private boolean runDuressDeleteKeyguardConfirmation() {
        final ChooseLockSettingsHelper.Builder builder =
                new ChooseLockSettingsHelper.Builder(getActivity(), this);
        return builder
                .setActivityResultLauncher(mDuressDeleteAuthLauncher)
                .setRequestCode(REQUEST_CONFIRM_DURESS_DELETE)
                .setUserId(UserHandle.myUserId())
                .show();
    }

    private void updateDuressDeleteSummary() {
        if (mDuressDeletePref == null || mUserInfo == null
                || mUserInfo.id <= UserHandle.USER_SYSTEM) {
            return;
        }
        final Context ctx = getContext();
        if (ctx == null) return;
        boolean has = false;
        try {
            has = new LockPatternUtils(ctx).hasUserDeleteCredential(mUserInfo.id);
        } catch (Exception e) {
            Log.w(TAG, "Failed to query user delete credential", e);
        }
        mDuressDeletePref.setSummary(has
                ? R.string.user_duress_delete_summary_on
                : R.string.user_duress_delete_summary_off);
    }

    private void showUserDuressDeleteDialog() {
        final Context ctx = getContext();
        if (ctx == null || mUserInfo == null) return;
        final LockPatternUtils lpu = new LockPatternUtils(ctx);
        final boolean alreadySet;
        boolean tmpSet = false;
        try {
            tmpSet = lpu.hasUserDeleteCredential(mUserInfo.id);
        } catch (Exception ignored) {
        }
        alreadySet = tmpSet;

        final int pad = (int) (20 * ctx.getResources().getDisplayMetrics().density);
        final LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, 0);

        final TextView msg = new TextView(ctx);
        msg.setText(getString(R.string.user_duress_delete_dialog_message, mUserInfo.name));
        container.addView(msg);

        final RadioGroup typeGroup = new RadioGroup(ctx);
        typeGroup.setOrientation(LinearLayout.HORIZONTAL);
        typeGroup.setPadding(0, pad / 2, 0, pad / 3);
        final RadioButton rbPin = new RadioButton(ctx);
        rbPin.setId(1);
        rbPin.setText(R.string.user_duress_delete_type_pin);
        final RadioButton rbPass = new RadioButton(ctx);
        rbPass.setId(2);
        rbPass.setText(R.string.user_duress_delete_type_password);
        typeGroup.addView(rbPin);
        typeGroup.addView(rbPass);
        typeGroup.check(rbPin.getId());
        container.addView(typeGroup);

        final EditText etFirst = new EditText(ctx);
        final EditText etConfirm = new EditText(ctx);
        etFirst.setSingleLine(true);
        etConfirm.setSingleLine(true);

        final Runnable applyInputMode = () -> {
            boolean isPin = typeGroup.getCheckedRadioButtonId() == rbPin.getId();
            int inputType = isPin
                    ? (InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            etFirst.setInputType(inputType);
            etConfirm.setInputType(inputType);
            etFirst.setHint(isPin ? R.string.user_duress_delete_hint_pin
                    : R.string.user_duress_delete_hint_password);
            etConfirm.setHint(isPin ? R.string.user_duress_delete_hint_confirm_pin
                    : R.string.user_duress_delete_hint_confirm_password);
            etFirst.setText("");
            etConfirm.setText("");
            etFirst.setError(null);
            etConfirm.setError(null);
        };
        applyInputMode.run();
        typeGroup.setOnCheckedChangeListener((g, id) -> applyInputMode.run());

        container.addView(etFirst);
        container.addView(etConfirm);

        final AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(R.string.user_duress_delete_dialog_title)
                .setView(container)
                .setPositiveButton(R.string.user_duress_delete_save, null)
                .setNegativeButton(android.R.string.cancel, null);

        if (alreadySet) {
            builder.setNeutralButton(R.string.user_duress_delete_remove, (d, w) -> {
                try {
                    lpu.setUserDeleteCredential(mUserInfo.id, LockscreenCredential.createNone());
                    Toast.makeText(ctx, R.string.user_duress_delete_removed_toast,
                            Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Log.w(TAG, "Failed to remove user delete credential", e);
                    Toast.makeText(ctx, R.string.user_duress_delete_failed_toast,
                            Toast.LENGTH_SHORT).show();
                }
                updateDuressDeleteSummary();
            });
        }

        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    final boolean isPin = typeGroup.getCheckedRadioButtonId() == rbPin.getId();
                    final String s1 = etFirst.getText().toString();
                    final String s2 = etConfirm.getText().toString();
                    if (s1.length() < 4) {
                        etFirst.setError(getString(R.string.user_duress_delete_error_short));
                        return;
                    }
                    if (isPin && !s1.matches("\\d+")) {
                        etFirst.setError(getString(R.string.user_duress_delete_error_digits));
                        return;
                    }
                    if (!s1.equals(s2)) {
                        etConfirm.setError(getString(R.string.user_duress_delete_error_mismatch));
                        return;
                    }
                    LockscreenCredential cred = null;
                    try {
                        cred = isPin
                                ? LockscreenCredential.createPin(s1)
                                : LockscreenCredential.createPassword(s1);
                        lpu.setUserDeleteCredential(mUserInfo.id, cred);
                        Toast.makeText(ctx, R.string.user_duress_delete_saved_toast,
                                Toast.LENGTH_SHORT).show();
                        updateDuressDeleteSummary();
                        dialog.dismiss();
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to save user delete credential", e);
                        Toast.makeText(ctx, R.string.user_duress_delete_failed_toast,
                                Toast.LENGTH_SHORT).show();
                    } finally {
                        if (cred != null) cred.zeroize();
                    }
                }));
        dialog.show();
    }

    /**
     * @param isNewUser indicates if a user was created recently, for new users
     *                  AppRestrictionsFragment should set the default restrictions
     */
    private void openAppAndContentAccessScreen(boolean isNewUser) {
        Bundle extras = new Bundle();
        extras.putInt(AppRestrictionsFragment.EXTRA_USER_ID, mUserInfo.id);
        extras.putBoolean(AppRestrictionsFragment.EXTRA_NEW_USER, isNewUser);
        new SubSettingLauncher(getContext())
                .setDestination(AppRestrictionsFragment.class.getName())
                .setArguments(extras)
                .setTitleRes(R.string.user_restrictions_title)
                .setSourceMetricsCategory(getMetricsCategory())
                .launch();
    }

    private void openAppCopyingScreen() {
        if (!SHOW_APP_COPYING_PREF) {
            return;
        }
        final Bundle extras = new Bundle();
        extras.putInt(AppRestrictionsFragment.EXTRA_USER_ID, mUserInfo.id);
        new SubSettingLauncher(getContext())
                .setDestination(AppCopyFragment.class.getName())
                .setArguments(extras)
                .setTitleRes(R.string.user_copy_apps_menu_title)
                .setSourceMetricsCategory(getMetricsCategory())
                .launch();
    }

    private boolean isSecondaryUser(UserInfo user) {
        return UserManager.USER_TYPE_FULL_SECONDARY.equals(user.userType);
    }

    private boolean shouldShowSetupPromptDialog() {
        // TODO: FLAG_INITIALIZED is set when a user is switched to for the first time,
        //  but what we would really need here is a flag that shows if the setup process was
        //  completed. After the user cancels the setup process, mUserInfo.isInitialized() will
        //  return true so there will be no setup prompt dialog shown to the user anymore.
        return isSecondaryUser(mUserInfo) && !mUserInfo.isInitialized();
    }

    /**
     * Determines if changing admin status is restricted.
     *
     * <p>Admin status change is restricted under the following conditions of current & target user.
     *
     * <ul>
     *   <li>The <b>current</b> user is NOT an admin user.</li>
     *   <li>OR multiple admin support is NOT enabled.</li>
     *   <li>OR the <b>current</b> user has DISALLOW_GRANT_ADMIN restriction applied</li>
     *
     *   <li>OR the <b>target</b> user ('mUserInfo') is a main user</li>
     *   <li>OR the <b>target</b> user ('mUserInfo') is not of type
     *   {@link UserManager#USER_TYPE_FULL_SECONDARY}</li>
     *   <li>OR the <b>target</b> user ('mUserInfo') has DISALLOW_GRANT_ADMIN restriction.</li>
     * </ul>
     *
     * @return true if changing admin status is restricted, false otherwise
     */
    private boolean isChangingAdminStatusRestricted() {
        boolean currentUserRestricted = !mUserManager.isAdminUser()
                || !UserManager.isMultipleAdminEnabled()
                || mUserManager.hasUserRestriction(UserManager.DISALLOW_GRANT_ADMIN);

        boolean targetUserRestricted = mUserInfo.isMain()
                || !(UserManager.USER_TYPE_FULL_SECONDARY.equals(mUserInfo.userType))
                || mUserManager.hasUserRestrictionForUser(UserManager.DISALLOW_GRANT_ADMIN,
                mUserInfo.getUserHandle());

        return currentUserRestricted || targetUserRestricted;
    }

    private boolean canRemoveSelf() {
        boolean isCurrentUser = (UserHandle.myUserId() == mUserInfo.id);
        return showUserDetailsSettingsForSelf() && isCurrentUser;
    }

    private boolean isRemoveUserDisallowed(Context context) {
        if (Flags.policyTransparencyRefactorEnabled()) {
            PolicyEnforcementInfo info = getEnforcingAdminInfoForRestriction(context,
                    UserManager.DISALLOW_REMOVE_USER);
            return info.isEnforced() && !info.shouldShowEnforcingAdminDetails();
        } else {
            return RestrictedLockUtilsInternal.hasBaseUserRestriction(context,
                    UserManager.DISALLOW_REMOVE_USER, UserHandle.myUserId());
        }
    }

    /**
     * Gets the policy enforcement info for a user restriction on the current user. This
     * information also contains the system restrictions for the current user.
     */
    private PolicyEnforcementInfo getEnforcingAdminInfoForRestriction(Context context,
            String userRestriction) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        if (dpm == null) {
            return new PolicyEnforcementInfo(Collections.emptyList());
        }
        return dpm.getEnforcingAdminsForPolicy(
                DevicePolicyIdentifiers.getIdentifierForUserRestriction(
                        userRestriction), UserHandle.myUserId());
    }

    private boolean isLastAdminUser() {
        return mUserManager.getUserRemovability(mUserInfo.id)
                == UserManager.REMOVE_RESULT_ERROR_LAST_ADMIN_USER;
    }
}
// LINT.ThenChange(UserDetailsSettingsScreenApi.kt)
