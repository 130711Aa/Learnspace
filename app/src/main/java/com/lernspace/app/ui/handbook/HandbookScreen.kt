package com.lernspace.app.ui.handbook

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.lernspace.app.ui.theme.LernspaceSurface

/**
 * Standalone full-screen Handbook Reference Hub hosted in the tablet Navigation Rail.
 */
@Composable
fun HandbookScreen(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LernspaceSurface)
    ) {
        HandbookBrowserContent(
            isCompact = false,
            modifier = Modifier.fillMaxSize()
        )
    }
}
