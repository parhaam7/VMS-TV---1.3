package com.example.vms.playback

data class VmsDate(
    val year: Int,
    val month: Int, // 0-indexed like JS Date (8 = September, 10 = November)
    val day: Int,
)

data class VmsTime(
    val hour: Int,
    val minute: Int,
)

data class TimeRange(
    val date: VmsDate,
    val from: VmsTime,
    val to: VmsTime,
)

data class QuickRangePreset(
    val id: String,
    val label: String,
    val from: VmsTime,
    val to: VmsTime,
)

data class PlaybackLayoutPreset(
    val index: Int,
    val name: String,
    val cameraCount: Int,
)

sealed interface CameraTreeNode {
    val name: String

    data class CameraNode(
        val id: Int,
        override val name: String,
        val path: String,
    ) : CameraTreeNode

    data class DirectoryNode(
        val id: String,
        override val name: String,
        val defaultOpen: Boolean,
        val isRoot: Boolean,
        val children: List<CameraTreeNode>,
    ) : CameraTreeNode
}

data class PlaybackTile(
    val id: Int,
    val name: String,
    val path: String,
    val seed: Int,
)

enum class PlaybackPanelTab {
    Layouts,
    Cameras,
}

enum class ExportPhase {
    Idle,
    Exporting,
    Done,
}
