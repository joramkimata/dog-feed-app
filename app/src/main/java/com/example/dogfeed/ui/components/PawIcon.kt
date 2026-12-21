package com.example.dogfeed.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.example.dogfeed.R

/** The DogFeed paw mark. Pass a [contentDescription] wherever it carries meaning. */
@Composable
fun PawIcon(
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    Icon(
        painter = painterResource(R.drawable.ic_paw),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
