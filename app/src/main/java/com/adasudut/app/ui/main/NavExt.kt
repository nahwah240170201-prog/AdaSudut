package com.adasudut.app.ui.main

import androidx.navigation.NavController
import androidx.navigation.NavOptions

/** Pindah ke salah satu tab utama dari dalam layar (tanpa memulihkan keadaan lama tab itu). */
fun NavController.goToTab(destId: Int) {
    if (currentDestination?.id == destId) return
    val options = NavOptions.Builder()
        .setLaunchSingleTop(true)
        .setPopUpTo(graph.startDestinationId, false)
        .build()
    navigate(destId, null, options)
}