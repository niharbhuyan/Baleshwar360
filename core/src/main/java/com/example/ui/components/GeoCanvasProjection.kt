package com.example.ui.components

import androidx.compose.ui.geometry.Offset

/**
 * Coordinate-to-screen projector function for Balasore District geographical canvas.
 */
fun geoToCanvasOffset(
    lat: Double,
    lng: Double,
    minLat: Double,
    maxLat: Double,
    minLng: Double,
    maxLng: Double,
    canvasWidth: Float,
    canvasHeight: Float,
    zoom: Float,
    pan: Offset
): Offset {
    val normX = ((lng - minLng) / (maxLng - minLng)).toFloat()
    val normY = 1f - ((lat - minLat) / (maxLat - minLat)).toFloat()

    val screenX = (normX * canvasWidth * zoom) + pan.x
    val screenY = (normY * canvasHeight * zoom) + pan.y
    return Offset(screenX, screenY)
}
