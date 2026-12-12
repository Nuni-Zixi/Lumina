package com.lumina.downloader.data

enum class FileCategory(val label: String) {
    ALL("All"),
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGE("Image"),
    ARCHIVE("Archive"),
    DOCUMENT("Document"),
    PROGRAM("Program"),
    OTHER("Other");

    companion object {
        private val videoExt = setOf("mp4", "mkv", "webm", "mov", "avi", "flv", "m4v", "ts", "m3u8")
        private val audioExt = setOf("mp3", "flac", "wav", "aac", "ogg", "m4a", "opus", "wma")
        private val imageExt = setOf("jpg", "jpeg", "png", "gif", "webp", "svg", "bmp", "avif", "heic")
        private val archiveExt = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst", "iso")
        private val docExt = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub")
        private val programExt = setOf("apk", "exe", "msi", "dmg", "deb", "rpm", "appimage", "bin", "sh")

        fun fromFileName(fileName: String): FileCategory {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (ext) {
                in videoExt -> VIDEO
                in audioExt -> AUDIO
                in imageExt -> IMAGE
                in archiveExt -> ARCHIVE
                in docExt -> DOCUMENT
                in programExt -> PROGRAM
                else -> OTHER
            }
        }
    }
}
