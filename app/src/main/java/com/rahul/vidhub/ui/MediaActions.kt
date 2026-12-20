package com.rahul.vidhub.ui

import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import com.rahul.vidhub.data.VideoItem

sealed interface OpResult {
    data object Done : OpResult
    class NeedsConfirm(val sender: IntentSender) : OpResult
    class Failed(val message: String) : OpResult
}

sealed interface PendingOp {
    class Delete(val item: VideoItem) : PendingOp
    class Rename(val item: VideoItem, val newName: String) : PendingOp
}

/** Share, copy, rename and delete for videos from the device library. */
object MediaActions {

    fun share(context: Context, item: VideoItem) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = item.mime.ifBlank { "video/*" }
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share video").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun copyText(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun recoverable(e: SecurityException): IntentSender? =
        if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
            e.userAction.actionIntent.intentSender
        } else {
            null
        }

    /** Android 11+ always asks the user to confirm; older versions ask only when needed. */
    fun delete(context: Context, item: VideoItem): OpResult {
        val cr = context.contentResolver
        if (Build.VERSION.SDK_INT >= 30) {
            return OpResult.NeedsConfirm(
                MediaStore.createDeleteRequest(cr, listOf(item.uri)).intentSender
            )
        }
        return try {
            if (cr.delete(item.uri, null, null) > 0) OpResult.Done
            else OpResult.Failed("Couldn't delete this video.")
        } catch (e: SecurityException) {
            recoverable(e)?.let { OpResult.NeedsConfirm(it) }
                ?: OpResult.Failed("Android didn't allow deleting this video.")
        }
    }

    fun rename(context: Context, item: VideoItem, newName: String): OpResult {
        val cr = context.contentResolver
        if (Build.VERSION.SDK_INT >= 30) {
            return OpResult.NeedsConfirm(
                MediaStore.createWriteRequest(cr, listOf(item.uri)).intentSender
            )
        }
        return try {
            if (applyRename(context, item, newName)) OpResult.Done
            else OpResult.Failed("Couldn't rename this video.")
        } catch (e: SecurityException) {
            recoverable(e)?.let { OpResult.NeedsConfirm(it) }
                ?: OpResult.Failed("Android didn't allow renaming this video.")
        }
    }

    /** Performs the rename itself. Call after the user has granted write access. */
    fun applyRename(context: Context, item: VideoItem, newName: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, newName)
        }
        return context.contentResolver.update(item.uri, values, null, null) > 0
    }
}
