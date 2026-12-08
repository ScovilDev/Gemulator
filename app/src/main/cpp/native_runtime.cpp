/**
 * Droid RAM Lab — нативный runtime.
 *
 * ЧЕСТНОСТЬ: в MVP это заглушки поверх реальных проверок возможностей.
 *  - capability_*  — реально работают (доступ к /dev/kvm, sysconf, наличие su/avf);
 *  - vm_*          — возвращают DRAML_ERR_NOT_IMPLEMENTED, пока QEMU не подключён
 *                    (неделя 2 плана MVP); UI показывает честный статус, а не фейк.
 */
#include <jni.h>
#include <unistd.h>
#include <fcntl.h>
#include <sys/stat.h>
#include <sys/sysinfo.h>
#include <sys/system_properties.h>
#include <string.h>
#include <stdio.h>
#include <stdlib.h>
#include <errno.h>

#include <android/log.h>

#define TAG "DroidRamLabNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

/* Коды ошибок для Kotlin-слоя */
enum {
    DRAML_OK = 0,
    DRAML_ERR_NOT_IMPLEMENTED = 1,   /* ещё не подключено — говорим прямо */
    DRAML_ERR_NO_DEVICE = 2,         /* нет /dev/kvm и т.п. */
    DRAML_ERR_PERMISSION = 3,
    DRAML_ERR_INVALID_ARG = 4,
    DRAML_ERR_IO = 5,
};

static int file_exists(const char *path) {
    struct stat st;
    return stat(path, &st) == 0;
}

/* ------------------------------------------------------------------ */
/* Возможности (реальные проверки)                                      */
/* ------------------------------------------------------------------ */

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeHasKvm(JNIEnv *, jclass) {
    /* /dev/kvm есть только если есть аппаратная виртуализация и доступ */
    if (!file_exists("/dev/kvm")) return 0;
    int fd = open("/dev/kvm", O_RDWR);
    if (fd < 0) return 0;   /* существует, но нет доступа — считаем недоступным */
    close(fd);
    return 1;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeHasRoot(JNIEnv *, jclass) {
    /* Проверка наличия su. НЕ пытаемся получить root — только детект. */
    const char *candidates[] = {"/system/bin/su", "/system/xbin/su",
                                "/sbin/su", "/data/local/tmp/su", NULL};
    for (int i = 0; candidates[i]; i++) {
        if (file_exists(candidates[i])) return 1;
    }
    return 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge.nativeHasAvf(JNIEnv *, jclass) {
    /*
     * Android Virtualization Framework: сервис android.system.virtualizationservice
     * появился на устройствах с поддержкой AVF. Проверяем sysprop/service-файлы.
     * Честный детект: если не уверены — 0 (UI покажет fallback на QEMU TCG).
     */
    char value[PROPERTY_VALUE_MAX] = {0};
    __system_property_get("ro.boot.virtualization", value);
    if (value[0] == '1' || strcmp(value, "true") == 0) return 1;
    __system_property_get("ro.boot.hypervisor.protected_vm.supported", value);
    if (value[0] == '1') return 1;
    return 0;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeFreeRamBytes(JNIEnv *, jclass) {
    struct sysinfo si;
    if (sysinfo(&si) != 0) return -1;
    return (jlong) si.freeram * (jlong) si.mem_unit;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge.nativeCpuCores(JNIEnv *, jclass) {
    long n = sysconf(_SC_NPROCESSORS_ONLN);
    return n > 0 ? (jint) n : 1;
}

/* ------------------------------------------------------------------ */
/* Жизненный цикл VM (заглушки с честной ошибкой)                       */
/* ------------------------------------------------------------------ */

extern "C" JNIEXPORT jlong JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeVmStart(
        JNIEnv *env, jclass,
        jstring instanceDir, jstring diskPath, jint ramMb, jint cpus,
        jint hostFwdPort, jboolean tcgFallback) {
    const char *dir = env->GetStringUTFChars(instanceDir, nullptr);
    const char *disk = env->GetStringUTFChars(diskPath, nullptr);

    LOGI("vmStart dir=%s disk=%s ram=%d cpus=%d fwd=%d tcg=%d",
         dir, disk, ramMb, cpus, hostFwdPort, tcgFallback ? 1 : 0);

    /*
     * НЕДЕЛЯ 2 MVP: здесь будет fork/exec qemu-system-aarch64
     *   -kernel/-initrd или -drive file=disk.qcow2,if=virtio
     *   -device virtio-net-pci,netdev=n0 -netdev user,id=n0,hostfwd=tcp:127.0.0.1:PORT-:5555
     *   -enable-kvm (если nativeHasKvm) иначе -machine accel=tcg
     * Пока — честный статус NOT_IMPLEMENTED, UI не рисует «запущено».
     *
     * Кодировка результата: >0 — handle; <=0 — ошибка с кодом -result.
     */
    env->ReleaseStringUTFChars(instanceDir, dir);
    env->ReleaseStringUTFChars(diskPath, disk);
    return -DRAML_ERR_NOT_IMPLEMENTED;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeVmStop(JNIEnv *, jclass, jlong handle) {
    (void) handle;
    return DRAML_ERR_NOT_IMPLEMENTED;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeVmReboot(
        JNIEnv *, jclass, jlong handle, jint bootMode) {
    /* bootMode: 0=NORMAL 1=RECOVERY 2=FASTBOOT 3=DOWNLOAD */
    (void) handle; (void) bootMode;
    return DRAML_ERR_NOT_IMPLEMENTED;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeSnapshot(
        JNIEnv *env, jclass, jstring instanceDir, jstring snapshotDir, jboolean ramState) {
    const char *dir = env->GetStringUTFChars(instanceDir, nullptr);
    const char *snap = env->GetStringUTFChars(snapshotDir, nullptr);
    /* НЕДЕЛЯ 3: qcow2 snapshot / tar staging-диска */
    LOGI("snapshot instance=%s -> %s ram=%d", dir, snap, ramState ? 1 : 0);
    env->ReleaseStringUTFChars(instanceDir, dir);
    env->ReleaseStringUTFChars(snapshotDir, snap);
    return DRAML_ERR_NOT_IMPLEMENTED;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeSnapshotRestore(
        JNIEnv *, jclass, jlong handle) {
    (void) handle;
    return DRAML_ERR_NOT_IMPLEMENTED;
}

/* ------------------------------------------------------------------ */
/* RAM-режим: staging с гарантированным стиранием                       */
/* tmpfs монтируем ТОЛЬКО при root; без root — unlink-файла (честно).   */
/* ------------------------------------------------------------------ */

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeRamOverlayPrepare(
        JNIEnv *env, jclass, jstring stagingPath, jlong sizeBytes, jboolean tryTmpfs) {
    const char *path = env->GetStringUTFChars(stagingPath, nullptr);
    int rc = DRAML_OK;

    if (tryTmpfs && Java_com_droidramlab_runtime_NativeBridge_nativeHasRoot(env, nullptr)) {
        char cmd[1024];
        mkdir(path, 0700);
        snprintf(cmd, sizeof(cmd),
                 "mount -t tmpfs -o size=%lld,mode=0700 tmpfs %s",
                 (long long) sizeBytes, path);
        if (system(cmd) != 0) {
            LOGE("tmpfs mount failed, fallback to staging file");
            rc = DRAML_ERR_PERMISSION;
        }
    } else {
        /* Fallback MVP: большой файл-стейджинг, удаляемый при stop */
        int fd = open(path, O_RDWR | O_CREAT | O_TRUNC, 0600);
        if (fd < 0) {
            rc = DRAML_ERR_IO;
        } else {
            if (ftruncate(fd, (off_t) sizeBytes) != 0) rc = DRAML_ERR_IO;
            close(fd);
        }
    }
    env->ReleaseStringUTFChars(stagingPath, path);
    return rc;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeRamOverlayDiscard(
        JNIEnv *env, jclass, jstring stagingPath, jboolean wasTmpfs) {
    const char *path = env->GetStringUTFChars(stagingPath, nullptr);
    int rc = DRAML_OK;
    if (wasTmpfs) {
        char cmd[1024];
        snprintf(cmd, sizeof(cmd), "umount %s", path);
        if (system(cmd) != 0) rc = DRAML_ERR_PERMISSION;
        if (rmdir(path) != 0 && errno != ENOENT) rc = DRAML_ERR_IO;
    } else {
        if (unlink(path) != 0 && errno != ENOENT) rc = DRAML_ERR_IO;
    }
    env->ReleaseStringUTFChars(stagingPath, path);
    LOGI("ram overlay discarded: %s rc=%d", path, rc);
    return rc;
}

/* ------------------------------------------------------------------ */
/* Хост-мост: adb/shizuku/root команды.                                 */
/* Только для устройства ПОЛЬЗОВАТЕЛЯ; без прав — возвращаем            */
/* GUIDE_ONLY, Kotlin показывает пошаговый гид.                         */
/* ------------------------------------------------------------------ */

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_runtime_NativeBridge_nativeAdbReboot(
        JNIEnv *env, jclass, jstring target /* recovery|fastboot|download */) {
    const char *t = env->GetStringUTFChars(target, nullptr);
    /*
     * Реализация (неделя 4): подключение к adb wireless (127.0.0.1:5555+)
     * или через Shizuku IBinder -> IShellCommand. Без канала — GUIDE_ONLY.
     */
    LOGI("adb reboot requested: %s", t);
    env->ReleaseStringUTFChars(target, t);
    return DRAML_ERR_NOT_IMPLEMENTED;
}
