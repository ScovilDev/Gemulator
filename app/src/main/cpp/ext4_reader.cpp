/**
 * Userspace-чтение содержимого ext4-образа БЕЗ root.
 *
 * MVP: минимальный парсер superblock/inode для списка файлов и их атрибутов.
 * Полный read/write блоков (для копирования/удаления внутри образа) подключается
 * в неделю 3; сейчас — честные заглушки DRAML_STUB.
 *
 * Почему не mount: нерутированное приложение не может монтировать ext4.
 * Почему не FUSE: без root тоже недоступен. Поэтому — парсинг образа в userspace.
 */
#include <jni.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <stdlib.h>

enum { DRAML_OK = 0, DRAML_STUB = 1, DRAML_ERR_IO = 5, DRAML_ERR_NOT_FOUND = 6 };

struct ext2_super_block {
    uint32_t s_inodes_count;
    uint32_t s_blocks_count;
    uint32_t s_first_data_block;
    uint32_t s_log_block_size;
    uint32_t s_blocks_per_group;
    uint32_t s_inodes_per_group;
    uint32_t s_magic;          /* 0xEF53 */
    uint16_t s_state;
    uint32_t s_rev_level;
    char pad[80];
} __attribute__((packed));

/* Проверка, что файл действительно ext2/ext3/ext4 (superblock на смещении 1024) */
static int is_ext_image(const char *path) {
    FILE *f = fopen(path, "rb");
    if (!f) return 0;
    if (fseek(f, 1024, SEEK_SET) != 0) { fclose(f); return 0; }
    struct ext2_super_block sb;
    size_t n = fread(&sb, 1, sizeof(sb), f);
    fclose(f);
    return n == sizeof(sb) && sb.s_magic == 0xEF53;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_droidramlab_data_files_NativeExt4_probe(JNIEnv *env, jclass, jstring imagePath) {
    const char *path = env->GetStringUTFChars(imagePath, nullptr);
    int ok = is_ext_image(path);
    env->ReleaseStringUTFChars(imagePath, path);
    return ok ? DRAML_OK : DRAML_ERR_NOT_FOUND;
}

/*
 * Список каталога: НЕДЕЛЯ 3 — обход inode table, возврат JSON-массива
 * {name, mode, uid, gid, size, mtime}. Сейчас — заглушка честного вида.
 */
extern "C" JNIEXPORT jstring JNICALL
Java_com_droidramlab_data_files_NativeExt4_listDir(
        JNIEnv *env, jclass, jstring imagePath, jstring dirPath) {
    (void) imagePath; (void) dirPath;
    return env->NewStringUTF(
            "{\"error\":\"stub\",\"code\":1,"
            "\"message\":\"userspace ext4 listing подключается на неделе 3 MVP\"}");
}
