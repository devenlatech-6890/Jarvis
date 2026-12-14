package com.deven.jarvis.ui

/** Actions Shizuku transmises aux écrans (évite de faire passer le ViewModel partout). */
class ShizukuActions(
    val isProtected: (String) -> Boolean,
    val disable: (String) -> Unit,
    val uninstall: (String) -> Unit,
    val restore: (String) -> Unit,
    val clearCaches: () -> Unit,
    val requestPermission: () -> Unit
)
