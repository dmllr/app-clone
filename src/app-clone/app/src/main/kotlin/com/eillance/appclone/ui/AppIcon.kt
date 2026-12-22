package com.eillance.appclone.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import com.eillance.appclone.apk.Badge
import com.eillance.appclone.icon.IconRenderer

typealias IconSource = suspend (packageName: String, badge: Badge?) -> Bitmap

@Composable
fun AppIcon(packageName: String, badge: Badge?, size: Dp, icons: IconSource, modifier: Modifier = Modifier) {
    val bitmap by produceState<Bitmap?>(null, packageName, badge) { value = icons(packageName, badge) }
    Box(modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, Modifier.fillMaxSize().scale(1 / IconRenderer.VISIBLE)) }
    }
}
