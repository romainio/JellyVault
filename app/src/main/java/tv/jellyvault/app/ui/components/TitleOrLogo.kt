package tv.jellyvault.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ImageType
import tv.jellyvault.app.data.model.BaseItem
import tv.jellyvault.app.ui.LocalImageUrlService
import tv.jellyvault.app.ui.logCoilError

@Composable
fun TitleOrLogo(
    title: String?,
    logoImageUrl: String?,
    showLogo: Boolean,
    modifier: Modifier = Modifier,
) {
    var imageError by remember(logoImageUrl) { mutableStateOf(false) }
    var imageLoaded by remember(logoImageUrl) { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier.heightIn(max = HeaderUtils.logoHeight),
    ) {
        if (showLogo && logoImageUrl != null && !imageError) {
            // The text title holds the place until the logo arrives, so the header never shows an empty gap
            if (!imageLoaded) Title(title, Modifier)
            AsyncImage(
                model = logoImageUrl,
                contentDescription = title,
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
                onSuccess = { imageLoaded = true },
                onError = {
                    logCoilError(logoImageUrl, it.result)
                    imageError = true
                },
                modifier =
                    Modifier
                        .height(HeaderUtils.logoHeight)
                        .widthIn(max = 320.dp),
            )
        } else {
            Title(title, Modifier)
        }
    }
}

@Composable
private fun Title(
    title: String?,
    modifier: Modifier = Modifier,
) {
    // Long titles step down a size and wrap on two lines inside the logo's height
    val long = (title?.length ?: 0) > LONG_TITLE
    Text(
        text = title ?: "",
        color = MaterialTheme.colorScheme.onSurface,
        style =
            if (long) {
                MaterialTheme.typography.headlineMedium.copy(fontSize = 32.sp, lineHeight = 33.sp)
            } else {
                MaterialTheme.typography.headlineMedium
            },
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
fun TitleOrLogo(
    item: BaseItem?,
    showLogo: Boolean,
    modifier: Modifier = Modifier,
) {
    val logoImageUrl = rememberLogoUrl(item)
    TitleOrLogo(
        title = item?.title,
        logoImageUrl = logoImageUrl,
        showLogo = showLogo,
        modifier = modifier,
    )
}

@Composable
fun rememberLogoUrl(item: BaseItem?): String? {
    val imageUrlService = LocalImageUrlService.current
    return remember(item?.id) {
        if (item == null || item.isRemote) {
            // Remote (TMDB-only) items have no Jellyfin images
            null
        } else if (item.type == BaseItemKind.EPISODE && item.data.seriesId != null && item.data.parentLogoImageTag != null) {
            imageUrlService.getItemImageUrl(item.data.seriesId!!, ImageType.LOGO)
        } else if (ImageType.LOGO in item.data.imageTags.orEmpty()) {
            imageUrlService.getItemImageUrl(item, ImageType.LOGO)
        } else {
            null
        }
    }
}

@Composable
fun SimpleTitleOrLogo(
    item: BaseItem?,
    showLogo: Boolean,
    modifier: Modifier = Modifier,
) {
    val logoImageUrl = rememberLogoUrl(item)
    var imageError by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier,
    ) {
        if (showLogo && logoImageUrl != null && !imageError) {
            AsyncImage(
                model = logoImageUrl,
                contentDescription = item?.title,
                contentScale = ContentScale.Fit,
                onError = {
                    logCoilError(logoImageUrl, it.result)
                    imageError = true
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Title(item?.title, Modifier)
        }
    }
}

private const val LONG_TITLE = 22
