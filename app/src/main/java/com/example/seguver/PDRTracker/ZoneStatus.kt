package com.example.opencvtest.PDRZoneTracker

import android.content.Context

data class ZoneStatus(
    val xPos:Float = 0f,
    val yPos:Float = 0f,
    val distanceFromCenterMeters:Float = 0f,
    val altitudeChangeMeters:Float = 0f,
)

