/*
 * LunarTune (2026)
 * © cognitiveshadows03 — github.com/cognitiveshadows03
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * A thin host that drives the JamesDSP engine (GPL-3.0, © James Fung —
 * github.com/james34602/JamesDSPManager, in-process adaptation by
 * github.com/timschneeb/RootlessJamesDSP) for three effects: stereo
 * enhancement, crossfeed, and the Progenitor 2 reverb.
 *
 * The engine runs the whole enabled chain on interleaved 16-bit PCM through
 * one call, so the host only has to own instances, hold a mutex between the
 * playback thread and the settings thread, and translate the three effects
 * into engine calls. Everything else — the limiter, the sample-rate
 * conversion, the block reallocation — is the engine's own work.
 */

#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include "jamesdsp/jdsp/jdsp_header.h"

#define LOG_TAG "LunarTuneDsp"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

typedef struct DspInstance {
    JamesDSPLib jdsp;
    pthread_mutex_t lock;
    int alive;
} DspInstance;

/* The convolvers ask the engine for one shared FFT workspace before any
 * instance is created, so it is handed out exactly once per process. */
static pthread_mutex_t gGlobalMemoryLock = PTHREAD_MUTEX_INITIALIZER;
static int gGlobalMemoryReady = 0;

static void ensureGlobalMemory(void)
{
    pthread_mutex_lock(&gGlobalMemoryLock);
    if (!gGlobalMemoryReady)
    {
        JamesDSPGlobalMemoryAllocation();
        gGlobalMemoryReady = 1;
    }
    pthread_mutex_unlock(&gGlobalMemoryLock);
}

JNIEXPORT jlong JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeAlloc(
        JNIEnv *env, jclass clazz, jfloat sampleRate, jint blockSize)
{
    ensureGlobalMemory();
    DspInstance *inst = (DspInstance *) calloc(1, sizeof(DspInstance));
    if (inst == NULL)
        return 0;
    if (pthread_mutex_init(&inst->lock, NULL) != 0)
    {
        free(inst);
        return 0;
    }
    pthread_mutex_lock(&inst->lock);
    memset(&inst->jdsp, 0, sizeof(JamesDSPLib));
    JamesDSPInit(&inst->jdsp, blockSize, sampleRate);
    /* The engine's stock limiter releases over 100 ms, long enough that a
     * run of hot peaks reads as pumping under the widener's make-up gain. A
     * ceiling just under full scale with a short release stays out of the
     * way and catches whatever the effects push past zero. */
    JLimiterSetCoefficients(&inst->jdsp, -0.5, 40.0);
    inst->alive = inst->jdsp.isMutexSuccess;
    pthread_mutex_unlock(&inst->lock);
    if (!inst->alive)
    {
        pthread_mutex_destroy(&inst->lock);
        free(inst);
        return 0;
    }
    return (jlong) (intptr_t) inst;
}

JNIEXPORT void JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeFree(
        JNIEnv *env, jclass clazz, jlong handle)
{
    DspInstance *inst = (DspInstance *) (intptr_t) handle;
    if (inst == NULL)
        return;
    pthread_mutex_lock(&inst->lock);
    if (inst->alive)
        JamesDSPFree(&inst->jdsp);
    inst->alive = 0;
    pthread_mutex_unlock(&inst->lock);
    pthread_mutex_destroy(&inst->lock);
    free(inst);
}

JNIEXPORT void JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeSetStereoWiden(
        JNIEnv *env, jclass clazz, jlong handle, jboolean enabled, jfloat width)
{
    DspInstance *inst = (DspInstance *) (intptr_t) handle;
    if (inst == NULL)
        return;
    pthread_mutex_lock(&inst->lock);
    if (!inst->alive)
    {
        pthread_mutex_unlock(&inst->lock);
        return;
    }
    StereoEnhancementSetParam(&inst->jdsp, width);
    if (enabled)
        StereoEnhancementEnable(&inst->jdsp);
    else
        StereoEnhancementDisable(&inst->jdsp);
    pthread_mutex_unlock(&inst->lock);
}

JNIEXPORT void JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeSetCrossfeed(
        JNIEnv *env, jclass clazz, jlong handle, jboolean enabled)
{
    DspInstance *inst = (DspInstance *) (intptr_t) handle;
    if (inst == NULL)
        return;
    pthread_mutex_lock(&inst->lock);
    if (!inst->alive)
    {
        pthread_mutex_unlock(&inst->lock);
        return;
    }
    if (enabled)
    {
        /* Mode 5 in the engine's own crossfeed preset list: Joe0Bloggs'
         * realistic surround, the long two-stage HRTF convolver fed from the
         * impulse responses the engine carries inside itself. The mode has
         * to be picked before the effect is switched on, because enabling
         * is what builds the convolvers. */
        CrossfeedChangeMode(&inst->jdsp, 5);
        CrossfeedEnable(&inst->jdsp, 1);
    }
    else
    {
        CrossfeedDisable(&inst->jdsp);
    }
    pthread_mutex_unlock(&inst->lock);
}

JNIEXPORT void JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeSetVirtualRoom(
        JNIEnv *env, jclass clazz, jlong handle, jboolean enabled,
        jfloat rt60, jfloat dampingLpf, jfloat dryDb, jfloat wetDb,
        jfloat erWetDb, jfloat erFactor, jfloat erToLate, jfloat width,
        jfloat inputLpf, jfloat bassLpf, jfloat outputLpf)
{
    DspInstance *inst = (DspInstance *) (intptr_t) handle;
    if (inst == NULL)
        return;
    pthread_mutex_lock(&inst->lock);
    if (!inst->alive)
    {
        pthread_mutex_unlock(&inst->lock);
        return;
    }
    if (enabled)
    {
        /* The room is built directly from numbers rather than from a preset,
         * so every slider on the page lands on a real part of the network:
         * the tail length, the damping filter, the dry/wet pair, and the
         * early reflections. The wander, the modulation depth, and the spin
         * stay at the values the presets use. */
        sf_advancereverb(&inst->jdsp.reverb, (int) inst->jdsp.fs, 1,
                         erToLate, erWetDb, dryDb, erFactor, 0.7f,
                         width, wetDb, 0.25f, 0.15f, 0.7f,
                         inputLpf, bassLpf, dampingLpf, outputLpf, rt60, 0.0f);
        ReverbEnable(&inst->jdsp);
    }
    else
    {
        ReverbDisable(&inst->jdsp);
    }
    pthread_mutex_unlock(&inst->lock);
}

JNIEXPORT jint JNICALL
Java_dev_citali_lunartune_playback_JamesDspAudioProcessor_nativeProcess(
        JNIEnv *env, jclass clazz, jlong handle,
        jshortArray inputObj, jshortArray outputObj, jint frames)
{
    DspInstance *inst = (DspInstance *) (intptr_t) handle;
    if (inst == NULL || frames <= 0)
        return -1;
    pthread_mutex_lock(&inst->lock);
    if (!inst->alive)
    {
        pthread_mutex_unlock(&inst->lock);
        return -1;
    }
    jshort *in = (*env)->GetShortArrayElements(env, inputObj, NULL);
    jshort *out = (*env)->GetShortArrayElements(env, outputObj, NULL);
    if (in == NULL || out == NULL)
    {
        if (in != NULL)
            (*env)->ReleaseShortArrayElements(env, inputObj, in, JNI_ABORT);
        pthread_mutex_unlock(&inst->lock);
        return -1;
    }
    inst->jdsp.processInt16Multiplexd(&inst->jdsp, (int16_t *) in, (int16_t *) out, (size_t) frames);
    (*env)->ReleaseShortArrayElements(env, inputObj, in, JNI_ABORT);
    (*env)->ReleaseShortArrayElements(env, outputObj, out, 0);
    pthread_mutex_unlock(&inst->lock);
    return frames;
}
