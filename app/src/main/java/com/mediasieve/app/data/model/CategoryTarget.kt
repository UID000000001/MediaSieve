package com.mediasieve.app.data.model

enum class SwipeDirection(val label: String, val arrow: String) {
    LEFT("左滑", "←"),
    RIGHT("右滑", "→"),
    UP("上滑", "↑"),
    DOWN("下滑", "↓")
}

data class CategoryTarget(
    val id: Long = 0L,
    val name: String,
    val disguisedName: String = "系统备份",
    val targetPath: String,
    val iconKey: String = "folder",
    val colorHex: Long = 0xFF60A5FA,
    val createNoMedia: Boolean = false,
    val isPrivate: Boolean = false,
    val sortOrder: Int = 0,
    val gestureDirection: SwipeDirection? = null
) {
    fun effectiveName(discreetMode: Boolean, disguisePrivateNames: Boolean): String {
        return if (isPrivate && discreetMode && disguisePrivateNames) {
            disguisedName.ifBlank { "归档文件" }
        } else {
            name
        }
    }
}
