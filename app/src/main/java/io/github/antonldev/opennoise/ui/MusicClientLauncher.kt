package io.github.antonldev.opennoise.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.antonldev.opennoise.model.MusicClient

@Composable
fun rememberAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        runCatching {
            context.packageManager
                .getApplicationIcon(packageName)
                .toBitmap(width = 72, height = 72)
                .asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun AppButtonIcon(icon: ImageBitmap?) {
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
    }
}

fun isPackageInstalled(context: Context, packageName: String): Boolean {
    return runCatching {
        context.packageManager.getPackageInfo(packageName, 0)
    }.isSuccess
}

fun resolveClientPackage(context: Context, client: MusicClient): String? {
    if (isPackageInstalled(context, client.packageName)) return client.packageName
    val pm = context.packageManager
    val browserPackages = pm.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
        PackageManager.MATCH_ALL,
    ).map { it.activityInfo.packageName }.toSet()

    val handlers = pm.queryIntentActivities(
        Intent(Intent.ACTION_VIEW, Uri.parse(client.webUrl("music"))),
        PackageManager.MATCH_ALL,
    )
    return handlers.firstOrNull { it.activityInfo.packageName !in browserPackages }
        ?.activityInfo
        ?.packageName
}

fun openMusicClient(
    context: Context,
    client: MusicClient,
    resolvedPkg: String?,
    query: String,
) {
    val appUri = client.appUri(query)
    if (appUri != null) {
        val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (appIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(appIntent)
            return
        }
    }
    val webUrl = client.webUrl(query)
    if (resolvedPkg != null) {
        val targeted = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            setPackage(resolvedPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (targeted.resolveActivity(context.packageManager) != null) {
            context.startActivity(targeted)
            return
        }
    }
    openExternalUrl(context, webUrl)
}

fun openExternalUrl(context: Context, webUrl: String) {
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(webIntent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser or music app available to open link", Toast.LENGTH_SHORT).show()
    }
}
