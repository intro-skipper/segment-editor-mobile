/*
 * Copyright (c) 2026 Intro-Skipper Devs <intro-skipper.org>
 * SPDX-License-Identifier: GPL-3.0-only
 */

package org.introskipper.segmenteditor.ui.util

import android.content.Context
import androidx.palette.graphics.Palette
import coil3.toBitmap
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun getDominantColor(context: Context, imageUrl: String): Int? {
    return withContext(Dispatchers.IO) {
        try {
            val loader = ImageLoader(context)
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .allowHardware(false) // Palette requires software bitmaps
                .build()

            val bitmap = (loader.execute(request) as SuccessResult).image?.toBitmap()
                ?: return@withContext null

            val palette = Palette.from(bitmap).generate()

            // Prefer vibrant colors for a more lively theme
            val vibrant = palette.vibrantSwatch?.rgb
            val darkVibrant = palette.darkVibrantSwatch?.rgb
            val lightVibrant = palette.lightVibrantSwatch?.rgb
            val dominant = palette.dominantSwatch?.rgb

            vibrant ?: darkVibrant ?: lightVibrant ?: dominant
        } catch (e: Exception) {
            null
        }
    }
}
