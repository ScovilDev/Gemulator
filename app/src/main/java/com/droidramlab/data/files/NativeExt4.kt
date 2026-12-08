package com.droidramlab.data.files

/** Мост к userspace-чтению ext4 (ext4_reader.cpp). Без root, без mount. */
object NativeExt4 {
    init {
        System.loadLibrary("droidramlab_native")
    }

    /** 0 — образ читается как ext2/3/4. */
    external fun probe(imagePath: String): Int

    /** JSON-список каталога; в MVP — честная заглушка до недели 3. */
    external fun listDir(imagePath: String, dirPath: String): String
}
