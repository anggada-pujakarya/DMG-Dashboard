package net.pujakarya.dmgdashboard.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.pujakarya.dmgdashboard.R
import net.pujakarya.dmgdashboard.data.Creators
import net.pujakarya.dmgdashboard.ui.theme.Neutral

/** Round profile picture (same pictures as web/icons). The name always stands next to it, so it has no description of its own. */
@Composable
fun Avatar(creator: String, size: Dp) {
    Image(
        painterResource(if (creator == Creators.ANYA) R.drawable.avatar_anya else R.drawable.avatar_dedy),
        contentDescription = null,
        modifier = Modifier.size(size).border(2.dp, Neutral.Surface, CircleShape).clip(CircleShape),
    )
}
