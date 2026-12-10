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
 * Supports two keypress sound profiles:
 * - {@link #SOUND_PROFILE_LEOBOG_HI8SE}: real Leobog HI8SE mechanical keyboard recordings loaded
 *   into a low-latency SoundPool (4 non-repeating letter variants + dedicated Space, Backspace, Enter).
 * - {@link #SOUND_PROFILE_UNIFIED_STANDARD}: unified {@link AudioManager#FX_KEYPRESS_STANDARD} for all keys.
 */
public final class AudioAndHapticFeedbackManager {
    public static final String SOUND_PROFILE_LEOBOG_HI8SE = "leobog_hi8se";
    public static final String SOUND_PROFILE_UNIFIED_STANDARD = "unified_standard";

    private static final int SOUND_POOL_MAX_STREAMS = 8;
    private static final float SOUND_POOL_DEFAULT_VOLUME = 0.72f;
    private static final float MODIFIER_VOLUME_SCALE = 0.85f;
    private static final long PREVIEW_SPACE_DELAY_MS = 150L;

    private Context mAppContext;
    private AudioManager mAudioManager;
    private Vibrator mVibrator;

    private SoundPool mSoundPool;
    private final int[] mKeySoundIds = new int[4];
    private final boolean[] mKeySoundLoaded = new boolean[4];
    private int mSpaceSoundId = 0;
    private int mBackspaceSoundId = 0;
    private int mEnterSoundId = 0;
    private volatile boolean mSpaceSoundLoaded = false;
    private volatile boolean mBackspaceSoundLoaded = false;
    private volatile boolean mEnterSoundLoaded = false;
    private int mLastKeyIndex = -1;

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

    /**
     * Normalizes any stored sound profile value (including removed legacy values such as
     * "ios_soft" or "system_default") into one of the two supported profiles.
     */
    public static String normalizeSoundProfile(final String profile) {
        return SOUND_PROFILE_UNIFIED_STANDARD.equals(profile)
                ? SOUND_PROFILE_UNIFIED_STANDARD
                : SOUND_PROFILE_LEOBOG_HI8SE;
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

    private static float randomRate(final boolean isLargeKey) {
        final ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (isLargeKey) {
            return 0.99f + rng.nextFloat() * 0.02f;
        }
        return 0.98f + rng.nextFloat() * 0.04f;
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
                for (int i = 0; i < mKeySoundIds.length; i++) {
                    if (sampleId == mKeySoundIds[i]) {
                        mKeySoundLoaded[i] = true;
                        final float pendingVol = mPendingPreviewVolume;
                        final boolean withSpace = mPendingPreviewWithSpace;
                        if (pendingVol > 0f) {
                            mPendingPreviewVolume = -1f;
                            mPendingPreviewWithSpace = false;
                            try {
                                soundPool.play(mKeySoundIds[i], pendingVol, pendingVol, 1, 0, randomRate(false));
                                if (withSpace) {
                                    schedulePreviewSpaceSound(SOUND_PROFILE_LEOBOG_HI8SE, pendingVol);
                                }
                            } catch (final Throwable ignored) {
                                // Ignore audio errors on preview
                            }
                        }
                        return;
                    }
                }
                if (sampleId == mSpaceSoundId) {
                    mSpaceSoundLoaded = true;
                } else if (sampleId == mBackspaceSoundId) {
                    mBackspaceSoundLoaded = true;
                } else if (sampleId == mEnterSoundId) {
                    mEnterSoundLoaded = true;
                }
            });
            mSoundPool = pool;
            for (int i = 0; i < mKeySoundLoaded.length; i++) {
                mKeySoundLoaded[i] = false;
            }
            mSpaceSoundLoaded = false;
            mBackspaceSoundLoaded = false;
            mEnterSoundLoaded = false;

            mKeySoundIds[0] = pool.load(context, R.raw.leobog_key_1, 1);
            mKeySoundIds[1] = pool.load(context, R.raw.leobog_key_2, 1);
            mKeySoundIds[2] = pool.load(context, R.raw.leobog_key_3, 1);
            mKeySoundIds[3] = pool.load(context, R.raw.leobog_key_4, 1);
            mSpaceSoundId = pool.load(context, R.raw.leobog_space, 1);
            mBackspaceSoundId = pool.load(context, R.raw.leobog_backspace, 1);
            mEnterSoundId = pool.load(context, R.raw.leobog_enter, 1);
        } catch (final Throwable ignored) {
            releaseSoundPool();
        }
    }

    public synchronized void releaseSoundPool() {
        mPreviewHandler.removeCallbacksAndMessages(null);
        mPendingPreviewVolume = -1f;
        mPendingPreviewWithSpace = false;
        for (int i = 0; i < mKeySoundIds.length; i++) {
            mKeySoundIds[i] = 0;
            mKeySoundLoaded[i] = false;
        }
        mSpaceSoundId = 0;
        mBackspaceSoundId = 0;
        mEnterSoundId = 0;
        mSpaceSoundLoaded = false;
        mBackspaceSoundLoaded = false;
        mEnterSoundLoaded = false;
        mLastKeyIndex = -1;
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

    private static boolean isOtherModifierKey(final int code) {
        return code == KeyCode.SHIFT
                || code == KeyCode.CAPS_LOCK
                || code == KeyCode.ALPHA
                || code == KeyCode.SYMBOL
                || code == KeyCode.SYMBOL_ALPHA
                || code == KeyCode.NUMPAD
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

    /** Picks a loaded key sound variant (0..3) while avoiding repeating the previous index twice in a row. */
    private int pickRandomLoadedKeySoundId() {
        int loadedCount = 0;
        for (int i = 0; i < mKeySoundIds.length; i++) {
            if (mKeySoundLoaded[i] && mKeySoundIds[i] != 0) {
                loadedCount++;
            }
        }
        if (loadedCount == 0) {
            return 0;
        }
        final int[] candidates = new int[loadedCount];
        int pos = 0;
        for (int i = 0; i < mKeySoundIds.length; i++) {
            if (mKeySoundLoaded[i] && mKeySoundIds[i] != 0) {
                candidates[pos++] = i;
            }
        }
        int chosenIdx = candidates[ThreadLocalRandom.current().nextInt(loadedCount)];
        if (loadedCount > 1 && chosenIdx == mLastKeyIndex) {
            // Advance to next loaded variant to avoid consecutive duplicates
            for (int k = 0; k < loadedCount; k++) {
                if (candidates[k] == chosenIdx) {
                    chosenIdx = candidates[(k + 1) % loadedCount];
                    break;
                }
            }
        }
        mLastKeyIndex = chosenIdx;
        return mKeySoundIds[chosenIdx];
    }

    private boolean playLeobogSound(final int code, final float keypressSoundVolume) {
        final float baseVolume = resolveSoundPoolVolume(keypressSoundVolume);
        if (baseVolume <= 0f) {
            return true;
        }
        if (mSoundPool == null && mAppContext != null) {
            initSoundPoolIfNeeded(mAppContext);
        }
        final SoundPool pool = mSoundPool;
        if (pool == null) {
            return false;
        }

        final int soundId;
        float volume = baseVolume;
        boolean isLargeKey = false;

        if (code == Constants.CODE_SPACE) {
            soundId = mSpaceSoundLoaded ? mSpaceSoundId : 0;
            isLargeKey = true;
        } else if (code == KeyCode.DELETE || code == KeyCode.DELETE_WORD) {
            soundId = mBackspaceSoundLoaded ? mBackspaceSoundId : 0;
            isLargeKey = true;
        } else if (code == Constants.CODE_ENTER || code == KeyCode.SHIFT_ENTER) {
            soundId = mEnterSoundLoaded ? mEnterSoundId : 0;
            isLargeKey = true;
        } else if (isOtherModifierKey(code)) {
            soundId = mBackspaceSoundLoaded ? mBackspaceSoundId : pickRandomLoadedKeySoundId();
            volume = baseVolume * MODIFIER_VOLUME_SCALE;
            isLargeKey = true;
        } else {
            soundId = pickRandomLoadedKeySoundId();
        }

        if (soundId == 0) {
            return false;
        }
        try {
            return pool.play(soundId, volume, volume, 1, 0, randomRate(isLargeKey)) != 0;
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
        final String profile = normalizeSoundProfile(mActiveSoundProfile);

        if (SOUND_PROFILE_UNIFIED_STANDARD.equals(profile)) {
            mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
        } else {
            if (!playLeobogSound(code, volume)) {
                mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
            }
        }
    }

    private void schedulePreviewSpaceSound(final String profile, final float volume) {
        mPreviewHandler.postDelayed(() -> {
            if (mAudioManager == null || mAudioManager.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
                return;
            }
            if (SOUND_PROFILE_LEOBOG_HI8SE.equals(profile)) {
                if (!playLeobogSound(Constants.CODE_SPACE, volume)) {
                    mAudioManager.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, volume);
                }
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
        mActiveSoundProfile = normalizeSoundProfile(profile);
        if (context != null && (mAudioManager == null || mAppContext == null)) {
            initInternal(context);
        }
        if (SOUND_PROFILE_LEOBOG_HI8SE.equals(mActiveSoundProfile) && context != null) {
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
        final String effectiveProfile = normalizeSoundProfile(profile);
        if (SOUND_PROFILE_LEOBOG_HI8SE.equals(effectiveProfile)) {
            final float spVol = resolveSoundPoolVolume(volume);
            if (spVol <= 0f) {
                return;
            }
            if (playLeobogSound('a', volume)) {
                if (followWithSpace) {
                    schedulePreviewSpaceSound(effectiveProfile, volume);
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
                schedulePreviewSpaceSound(effectiveProfile, volume);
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
        if (settingsValues != null) {
            mActiveSoundProfile = normalizeSoundProfile(settingsValues.mKeypressSoundProfile);
        }
        if (SOUND_PROFILE_LEOBOG_HI8SE.equals(mActiveSoundProfile) && mAppContext != null) {
            initSoundPoolIfNeeded(mAppContext);
        }
        mSoundOn = reevaluateIfSoundIsOn();
    }

    public void onRingerModeChanged(boolean doNotDisturb) {
        mDoNotDisturb = doNotDisturb;
        mSoundOn = reevaluateIfSoundIsOn();
    }
}
