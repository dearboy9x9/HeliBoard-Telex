/*
 * Copyright (C) 2012 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.latin;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.HapticFeedbackConstants;
import android.view.View;

import java.util.concurrent.ThreadLocalRandom;

import helium314.keyboard.event.HapticEvent;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.common.Constants;
import helium314.keyboard.latin.settings.Defaults;
import helium314.keyboard.latin.settings.SettingsValues;

/**
 * This class gathers audio feedback and haptic feedback functions.
 * <p>
 * It offers a consistent and simple interface that allows LatinIME to forget about the
 * complexity of settings and the like.
 */
public final class AudioAndHapticFeedbackManager {
    public static final String SOUND_PROFILE_IOS_SOFT = "ios_soft";
    public static final String SOUND_PROFILE_UNIFIED_STANDARD = "unified_standard";
    public static final String SOUND_PROFILE_SYSTEM_DEFAULT = "system_default";

    private static final int SOUND_POOL_MAX_STREAMS = 6;
    private static final float SOUND_POOL_DEFAULT_VOLUME = 0.65f;
    private static final long PREVIEW_SPACE_DELAY_MS = 150L;

    private Context mAppContext;
    private AudioManager mAudioManager;
    private Vibrator mVibrator;

    private SoundPool mSoundPool;
    private int mStandardSoundId = 0;
    private int mModifierSoundId = 0;
    private volatile boolean mStandardSoundLoaded = false;
    private volatile boolean mModifierSoundLoaded = false;
    private volatile float mPendingPreviewVolume = -1f;
    private volatile boolean mPendingPreviewWithSpace = false;
    private final Handler mPreviewHandler = new Handler(Looper.getMainLooper());

    private SettingsValues mSettingsValues;
    private volatile String mActiveSoundProfile = Defaults.PREF_KEYPRESS_SOUND_PROFILE;
    private boolean mSoundOn;
    private boolean mDoNotDisturb;

    private static final AudioAndHapticFeedbackManager sInstance =
            new AudioAndHapticFeedbackManager();

    public static AudioAndHapticFeedbackManager getInstance() {
        return sInstance;
    }

    private AudioAndHapticFeedbackManager() {
        // Intentional empty constructor for singleton.
    }

    public static void init(final Context context) {
        sInstance.initInternal(context);
    }

    private void initInternal(final Context context) {
        if (context == null) {
            return;
        }
        mAppContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        mAudioManager = (AudioManager) mAppContext.getSystemService(Context.AUDIO_SERVICE);
        mVibrator = (Vibrator) mAppContext.getSystemService(Context.VIBRATOR_SERVICE);
        initSoundPoolIfNeeded(mAppContext);
    }

    private static float randomRate(final boolean isModifier) {
        final ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (isModifier) {
            // Space / Backspace / Enter: subtle 0.98f..1.02f variation
            return 0.98f + rng.nextFloat() * 0.04f;
        }
        // Standard letter keys: natural 0.97f..1.03f variation
        return 0.97f + rng.nextFloat() * 0.06f;
    }

    private synchronized void initSoundPoolIfNeeded(final Context context) {
        if (mSoundPool != null || context == null) {
            return;
        }
        try {
            final AudioAttributes attributes = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            final SoundPool pool = new SoundPool.Builder()
                    .setMaxStreams(SOUND_POOL_MAX_STREAMS)
                    .setAudioAttributes(attributes)
                    .build();
            pool.setOnLoadCompleteListener((soundPool, sampleId, status) -> {
                if (status != 0) {
                    return;
                }
                if (sampleId == mStandardSoundId) {
                    mStandardSoundLoaded = true;
                    final float pendingVol = mPendingPreviewVolume;
                    final boolean withSpace = mPendingPreviewWithSpace;
                    if (pendingVol > 0f) {
                        mPendingPreviewVolume = -1f;
                        mPendingPreviewWithSpace = false;
                        try {
                            soundPool.play(mStandardSoundId, pendingVol, pendingVol, 1, 0, randomRate(false));
                            if (withSpace) {
                                schedulePreviewModifierSound(SOUND_PROFILE_IOS_SOFT, pendingVol);
                            }
                        } catch (final Throwable ignored) {
                            // Ignore audio errors on preview
                        }
                    }
                } else if (sampleId == mModifierSoundId) {
                    mModifierSoundLoaded = true;
                }
            });
            mSoundPool = pool;
            mStandardSoundLoaded = false;
            mModifierSoundLoaded = false;
            mStandardSoundId = pool.load(context, R.raw.ios_key_standard, 1);
            mModifierSoundId = pool.load(context, R.raw.ios_key_modifier, 1);
        } catch (final Throwable ignored) {
            releaseSoundPool();
        }
    }

    public synchronized void releaseSoundPool() {
        mPreviewHandler.removeCallbacksAndMessages(null);
        mPendingPreviewVolume = -1f;
        mPendingPreviewWithSpace = false;
        mStandardSoundLoaded = false;
        mModifierSoundLoaded = false;
        mStandardSoundId = 0;
        mModifierSoundId = 0;
        if (mSoundPool != null) {
            try {
                mSoundPool.release();
            } catch (final Throwable ignored) {
                // Ignore release errors
            }
            mSoundPool = null;
        }
    }

    public void onDestroy() {
        releaseSoundPool();
    }

    public void performHapticAndAudioFeedback(
        final int code,
        final View viewToPerformHapticFeedbackOn,
        final HapticEvent hapticEvent
    ) {
        performHapticFeedback(viewToPerformHapticFeedbackOn, hapticEvent);
        performAudioFeedback(code, hapticEvent);
    }

    public boolean hasVibrator() {
        return mVibrator != null && mVibrator.hasVibrator();
    }

    public void vibrate(final long milliseconds) {
        if (mVibrator == null || milliseconds <= 0) {
            return;
        }
        mVibrator.vibrate(milliseconds);
    }

    private boolean reevaluateIfSoundIsOn() {
        if (mSettingsValues == null || !mSettingsValues.mSoundOn || mAudioManager == null || mDoNotDisturb) {
            return false;
        }
        return mAudioManager.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    private static boolean isModifierOrSpecialKey(final int code) {
        return code == Constants.CODE_SPACE
                || code == Constants.CODE_ENTER
                || code == KeyCode.DELETE
                || code == KeyCode.DELETE_WORD
                || code == KeyCode.SHIFT
                || code == KeyCode.CAPS_LOCK
                || code == KeyCode.ALPHA
                || code == KeyCode.SYMBOL
                || code == KeyCode.SYMBOL_ALPHA
                || code == KeyCode.NUMPAD
                || code == KeyCode.SHIFT_ENTER
                || code == KeyCode.TAB
                || code == KeyCode.LANGUAGE_SWITCH
                || code == KeyCode.EMOJI
                || code == KeyCode.CLIPBOARD
                || code == KeyCode.CTRL
                || code == KeyCode.CTRL_LOCK
                || code == KeyCode.ALT
                || code == KeyCode.ALT_LOCK
                || code == KeyCode.META
                || code == KeyCode.META_LOCK
                || code == KeyCode.FN
                || code == KeyCode.FN_LOCK;
    }

    private static float resolveSoundPoolVolume(final float keypressSoundVolume) {
        if (keypressSoundVolume < 0f) {
            return SOUND_POOL_DEFAULT_VOLUME;
        }
        return Math.max(0f, Math.min(1f, keypressSoundVolume));
    }

    private boolean playIosSoftSound(final boolean isModifier, final float keypressSoundVolume) {
        final float volume = resolveSoundPoolVolume(keypressSoundVolume);
        if (volume <= 0f) {
            return true;
        }
        if (mSoundPool == null && mAppContext != null) {
            initSoundPoolIfNeeded(mAppContext);
        }
        final SoundPool pool = mSoundPool;
        if (pool == null) {
            return false;
        }
        final int soundId = isModifier ? mModifierSoundId : mStandardSoundId;
        final boolean loaded = isModifier ? mModifierSoundLoaded : mStandardSoundLoaded;
        if (!loaded || soundId == 0) {
            return false;
        }
        try {
            return pool.play(soundId, volume, volume, 1, 0, randomRate(isModifier)) != 0;
        } catch (final Throwable ignored) {
            return false;
        }
    }

    public void performAudioFeedback(final int code, final HapticEvent hapticEvent) {
        // if mAudioManager is null, we can't play a sound anyway, so return
        if (mAudioManager == null || mSettingsValues == null) {
            return;
        }
        if (!mSoundOn) {
            return;
        }
        if (hapticEvent != HapticEvent.KEY_PRESS) {
            return;
        }
        final float volume = mSettingsValues.mKeypressSoundVolume;
        final String profile = mActiveSoundProfile != null
                ? mActiveSoundProfile
                : Defaults.PREF_KEYPRESS_SOUND_PROFILE;

        switch (profile) {
            case SOUND_PROFILE_UNIFIED_STANDARD ->
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
            case SOUND_PROFILE_SYSTEM_DEFAULT -> {
                final int sound = switch (code) {
                    case KeyCode.DELETE -> AudioManager.FX_KEYPRESS_DELETE;
                    case Constants.CODE_ENTER -> AudioManager.FX_KEYPRESS_RETURN;
                    case Constants.CODE_SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR;
                    default -> AudioManager.FX_KEYPRESS_STANDARD;
                };
                mAudioManager.playSoundEffect(sound, volume);
            }
            case SOUND_PROFILE_IOS_SOFT -> {
                if (!playIosSoftSound(isModifierOrSpecialKey(code), volume)) {
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
                }
            }
            default -> {
                if (!playIosSoftSound(isModifierOrSpecialKey(code), volume)) {
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
                }
            }
        }
    }

    private void schedulePreviewModifierSound(final String profile, final float volume) {
        mPreviewHandler.postDelayed(() -> {
            if (mAudioManager == null || mAudioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                return;
            }
            if (SOUND_PROFILE_IOS_SOFT.equals(profile)) {
                if (!playIosSoftSound(true, volume)) {
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
                }
            } else if (SOUND_PROFILE_SYSTEM_DEFAULT.equals(profile)) {
                mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_SPACEBAR, volume);
            } else {
                mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
            }
        }, PREVIEW_SPACE_DELAY_MS);
    }

    /**
     * Applies a newly selected sound profile immediately (without requiring IME restart) and
     * plays a 2-tap preview (1 letter key followed 150ms later by 1 Space key) when keypress sound
     * is enabled and ringer mode is normal.
     */
    public void onSoundProfileChangedFromSettings(
            final Context context,
            final String profile,
            final boolean soundEnabled,
            final float volume
    ) {
        if (profile != null && !profile.isEmpty()) {
            mActiveSoundProfile = profile;
        }
        if (context != null && (mAudioManager == null || mAppContext == null)) {
            initInternal(context);
        }
        if (SOUND_PROFILE_IOS_SOFT.equals(mActiveSoundProfile) && context != null) {
            initSoundPoolIfNeeded(mAppContext != null ? mAppContext : context.getApplicationContext());
        }
        if (soundEnabled) {
            playPreviewSoundInternal(context, mActiveSoundProfile, volume, true);
        }
    }

    /**
     * Plays a single sample keypress sound for the given [profile] and [volume] in Settings UI
     * (e.g. while adjusting the volume slider).
     */
    public void playPreviewSound(final Context context, final String profile, final float volume) {
        playPreviewSoundInternal(context, profile, volume, false);
    }

    private void playPreviewSoundInternal(
            final Context context,
            final String profile,
            final float volume,
            final boolean followWithSpace
    ) {
        mPreviewHandler.removeCallbacksAndMessages(null);
        if (context != null && (mAudioManager == null || mAppContext == null)) {
            initInternal(context);
        }
        if (mAudioManager == null || mAudioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
            return;
        }
        final String effectiveProfile = (profile != null && !profile.isEmpty())
                ? profile
                : Defaults.PREF_KEYPRESS_SOUND_PROFILE;
        if (SOUND_PROFILE_IOS_SOFT.equals(effectiveProfile)) {
            final float spVol = resolveSoundPoolVolume(volume);
            if (spVol <= 0f) {
                return;
            }
            if (playIosSoftSound(false, volume)) {
                if (followWithSpace) {
                    schedulePreviewModifierSound(effectiveProfile, volume);
                }
            } else {
                mPendingPreviewVolume = spVol;
                mPendingPreviewWithSpace = followWithSpace;
                if (mSoundPool == null) {
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
                }
            }
        } else {
            mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
            if (followWithSpace) {
                schedulePreviewModifierSound(effectiveProfile, volume);
            }
        }
    }

    public void performHapticFeedback(final View viewToPerformHapticFeedbackOn, final HapticEvent hapticEvent) {
        if (!mSettingsValues.mVibrateOn || (mDoNotDisturb && !mSettingsValues.mVibrateInDndMode)) {
            return;
        }
        if (hapticEvent == HapticEvent.NO_HAPTICS) {
            // Avoid surprises with the handling of HapticFeedbackConstants.NO_HAPTICS
            return;
        }
        if (hapticEvent.allowCustomDuration && mSettingsValues.mKeypressVibrationDuration >= 0) {
            vibrate(mSettingsValues.mKeypressVibrationDuration);
            return;
        }
        // Go ahead with the system default
        if (viewToPerformHapticFeedbackOn != null) {
            viewToPerformHapticFeedbackOn.performHapticFeedback(
                    hapticEvent.feedbackConstant,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        }
    }

    public void onSettingsChanged(final SettingsValues settingsValues) {
        mSettingsValues = settingsValues;
        if (settingsValues != null && settingsValues.mKeypressSoundProfile != null) {
            mActiveSoundProfile = settingsValues.mKeypressSoundProfile;
        }
        if (SOUND_PROFILE_IOS_SOFT.equals(mActiveSoundProfile) && mAppContext != null) {
            initSoundPoolIfNeeded(mAppContext);
        }
        mSoundOn = reevaluateIfSoundIsOn();
    }

    public void onRingerModeChanged(boolean doNotDisturb) {
        mDoNotDisturb = doNotDisturb;
        mSoundOn = reevaluateIfSoundIsOn();
    }
}
