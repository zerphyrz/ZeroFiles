package me.zhanghai.android.files.filelist

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import me.zhanghai.android.files.R

/** A set of files that comes from the whole device storage instead of a single directory. */
enum class FileCollection(@StringRes val titleRes: Int, @DrawableRes val iconRes: Int) {
    RECENT(R.string.collection_recent, R.drawable.recent_icon_white_24dp),
    PHOTOS(R.string.collection_photos, R.drawable.image_icon_white_24dp),
    MUSIC(R.string.collection_music, R.drawable.audio_icon_white_24dp),
    VIDEOS(R.string.collection_videos, R.drawable.video_icon_white_24dp),
    DOCUMENTS(R.string.collection_documents, R.drawable.document_icon_white_24dp),
    HIDDEN(R.string.collection_hidden, R.drawable.hidden_icon_white_24dp)
}
