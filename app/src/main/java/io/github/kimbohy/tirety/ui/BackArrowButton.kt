package io.github.kimbohy.tirety.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.kimbohy.tirety.R

/** Flèche de retour sobre, partagée par les écrans Réglages et Mapping. */
@Composable
fun BackArrowButton(onClick: () -> Unit, testTag: String, modifier: Modifier = Modifier, description: Int = R.string.back) {
    IconButton(onClick = onClick, modifier = modifier.testTag(testTag)) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_back),
            contentDescription = stringResource(description),
        )
    }
}
