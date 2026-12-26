/*
 * Copyright (c) 2018 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.filelist

import android.app.Dialog
import android.os.Bundle
import androidx.appcompat.app.AppCompatDialogFragment
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.parcelize.Parcelize
import me.zhanghai.android.files.R
import me.zhanghai.android.files.util.ParcelableArgs
import me.zhanghai.android.files.util.args
import me.zhanghai.android.files.util.getQuantityString
import me.zhanghai.android.files.util.putArgs
import me.zhanghai.android.files.util.show

class ConfirmDeleteFilesDialogFragment : AppCompatDialogFragment() {
    private val args by args<Args>()

    private val listener: Listener
        get() = requireParentFragment() as Listener

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val files = args.files
        val message = if (files.size == 1) {
            val file = files.single()
            val messageRes = if (file.attributesNoFollowLinks.isDirectory) {
                R.string.file_delete_message_directory_format
            } else {
                R.string.file_delete_message_file_format
            }
            getString(messageRes, file.name)
        } else {
            val allDirectories = files.all { it.attributesNoFollowLinks.isDirectory }
            val allFiles = files.none { it.attributesNoFollowLinks.isDirectory }
            val messageRes = when {
                allDirectories -> R.plurals.file_delete_message_multiple_directories_format
                allFiles -> R.plurals.file_delete_message_multiple_files_format
                else -> R.plurals.file_delete_message_multiple_mixed_format
            }
            getQuantityString(messageRes, files.size, files.size)
        }
        return MaterialAlertDialogBuilder(requireContext(), theme)
            .apply {
                if (args.canTrash) {
                    setTitle(R.string.trash_move_title)
                    setMessage(
                        if (files.size == 1) {
                            files.single().name
                        } else {
                            getQuantityString(
                                R.plurals.trash_move_message_format, files.size, files.size
                            )
                        }
                    )
                    setPositiveButton(R.string.trash_move) { _, _ -> listener.trashFiles(files) }
                    setNeutralButton(R.string.trash_delete_permanently) { _, _ ->
                        listener.deleteFiles(files)
                    }
                } else {
                    setMessage(message)
                    setPositiveButton(R.string.trash_delete_permanently) { _, _ ->
                        listener.deleteFiles(files)
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
    }

    companion object {
        fun show(files: FileItemSet, canTrash: Boolean, fragment: Fragment) {
            ConfirmDeleteFilesDialogFragment().putArgs(Args(files, canTrash)).show(fragment)
        }
    }

    @Parcelize
    class Args(val files: FileItemSet, val canTrash: Boolean) : ParcelableArgs

    interface Listener {
        fun deleteFiles(files: FileItemSet)
        fun trashFiles(files: FileItemSet)
    }
}
