package com.eillance.appclone.engine.guest

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Parcelable
import android.provider.MediaStore
import com.eillance.appclone.engine.stub.StubNames

/**
 * Other apps cannot reach a guest's providers: under their authority the system finds the original app. URIs that leave
 * the guest are addressed to the slot's stub provider instead, with the guest's authority as the first path segment.
 */
internal object UriBridge {

    fun outward(guest: Guest, uri: Uri): Uri {
        if (uri.scheme != "content" || uri.authority !in guest.authorities) return uri
        return uri.buildUpon()
            .authority(StubNames.authority(guest.host, guest.slot))
            .encodedPath("/${Uri.encode(uri.authority)}${uri.encodedPath.orEmpty()}")
            .build()
    }

    fun inward(guest: Guest, uri: Uri): Uri? {
        val authority = uri.pathSegments.firstOrNull()?.takeIf { it in guest.authorities } ?: return null
        return uri.buildUpon().authority(authority)
            .encodedPath(uri.encodedPath.orEmpty().removePrefix("/").substringAfter('/', "").let { "/$it" })
            .build()
    }

    /** Rewrites the places in which intents to other apps carry URIs. */
    @Suppress("DEPRECATION")
    fun outward(guest: Guest, intent: Intent): Intent {
        if (guest.authorities.isEmpty()) return intent
        val result = Intent(intent)
        intent.data?.let { data ->
            val bridged = outward(guest, data)
            if (bridged != data) result.setDataAndType(bridged, intent.type ?: guest.application.contentResolver.getType(data))
        }
        intent.clipData?.let { result.clipData = outward(guest, it) }
        for (key in URI_EXTRAS) {
            if (!intent.hasExtra(key)) continue
            (intent.extras?.get(key) as? Uri)?.let { result.putExtra(key, outward(guest, it) as Parcelable) }
            (intent.extras?.get(key) as? ArrayList<*>)?.let { uris ->
                result.putParcelableArrayListExtra(key, uris.filterIsInstance<Uri>().mapTo(ArrayList<Parcelable>()) { outward(guest, it) })
            }
        }
        return result
    }

    private fun outward(guest: Guest, clip: ClipData): ClipData {
        val items = (0 until clip.itemCount).map { index ->
            val item = clip.getItemAt(index)
            item.uri?.let { ClipData.Item(item.text, item.htmlText, item.intent, outward(guest, it)) } ?: item
        }
        return ClipData(clip.description, items.first()).apply { items.drop(1).forEach(::addItem) }
    }

    private val URI_EXTRAS = listOf(Intent.EXTRA_STREAM, MediaStore.EXTRA_OUTPUT)
}
