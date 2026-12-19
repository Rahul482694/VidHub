package com.rahul.vidhub.data

import android.net.Uri

data class VideoItem(
    val id: Long,
    val uri: Uri,
    val fileName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val folder: String,
    val path: String,
    val mime: String
) {
    /** Stable key used to store watch progress and subtitles. */
    val key: String get() = uri.toString()
    val title: String get() = fileName.substringBeforeLast('.', fileName)
    val extension: String get() = fileName.substringAfterLast('.', "").uppercase()
}
