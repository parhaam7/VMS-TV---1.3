package com.example.vms.playback

object PlaybackData {
    val PLAYBACK_RATES = listOf(0.25, 0.5, 1.0, 2.0, 4.0, 8.0)

    // JS month is 0-indexed: 10 = November, 8 = September
    val REFERENCE_TODAY = VmsDate(year = 2026, month = 10, day = 11)
    val DEFAULT_SELECTED_DATE = VmsDate(year = 2026, month = 8, day = 19)
    val DEFAULT_FROM_TIME = VmsTime(hour = 8, minute = 12)
    val DEFAULT_TO_TIME = VmsTime(hour = 8, minute = 45)

    private val RAW_LAYOUT_PRESETS: List<Pair<String, Int>> = listOf(
        "Dide Negar Main" to 4,
        "Moderator Dide Negar" to 3,
        "Negin Pardazesh Yas" to 2,
        "Headquarters Perimeter" to 4,
        "Warehouse & Loading Docks" to 4,
        "Parking Complex Overview" to 5,
        "Production & Assembly" to 4,
        "Executive & Server Core" to 3,
    )

    val LAYOUT_PRESETS: List<PlaybackLayoutPreset> = RAW_LAYOUT_PRESETS.mapIndexed { index, (name, count) ->
        PlaybackLayoutPreset(
            index = index,
            name = name,
            cameraCount = count,
        )
    }

    val QUICK_RANGE_PRESETS: List<QuickRangePreset> = listOf(
        QuickRangePreset("morning", "Morning", VmsTime(6, 0), VmsTime(12, 0)),
        QuickRangePreset("afternoon", "Afternoon", VmsTime(12, 0), VmsTime(18, 0)),
        QuickRangePreset("evening", "Evening", VmsTime(18, 0), VmsTime(23, 59)),
        QuickRangePreset("fullday", "Full day", VmsTime(0, 0), VmsTime(23, 59)),
        QuickRangePreset("last30", "Last 30 min", VmsTime(8, 15), VmsTime(8, 45)),
    )

    private var nextCamId = 0
    private var nextDirId = 0

    private fun cam(name: String, path: String = ""): CameraTreeNode.CameraNode {
        val id = ++nextCamId
        return CameraTreeNode.CameraNode(
            id = id,
            name = name.ifEmpty { "Camera $id" },
            path = path,
        )
    }

    private fun dir(
        name: String,
        children: List<CameraTreeNode>,
        defaultOpen: Boolean = false,
        isRoot: Boolean = false,
    ): CameraTreeNode.DirectoryNode {
        return CameraTreeNode.DirectoryNode(
            id = "dir-${++nextDirId}",
            name = name,
            defaultOpen = defaultOpen,
            isRoot = isRoot,
            children = children,
        )
    }

    private val ENTERPRISE_DIRS: List<CameraTreeNode.DirectoryNode> = listOf(
        dir(
            "Headquarters",
            listOf(
                dir(
                    "Reception",
                    listOf(
                        cam("Reception Desk", "Headquarters / Reception"),
                        cam("Main Entrance Door", "Headquarters / Reception"),
                        cam("Visitor Waiting Area", "Headquarters / Reception"),
                    ),
                ),
                dir(
                    "Executive Floor",
                    listOf(
                        cam("CEO Corridor", "Headquarters / Executive Floor"),
                        cam("Boardroom North", "Headquarters / Executive Floor"),
                        cam("Boardroom South", "Headquarters / Executive Floor"),
                    ),
                ),
                dir(
                    "Server Room",
                    listOf(
                        cam("Rack Aisle A", "Headquarters / Server Room"),
                        cam("Rack Aisle B", "Headquarters / Server Room"),
                        cam("UPS Cabinet", "Headquarters / Server Room"),
                    ),
                ),
            ),
        ),
        dir(
            "Warehouse North",
            listOf(
                dir(
                    "Loading Docks",
                    listOf(
                        cam("Dock Bay 1", "Warehouse North / Loading Docks"),
                        cam("Dock Bay 2", "Warehouse North / Loading Docks"),
                        cam("Dock Bay 3", "Warehouse North / Loading Docks"),
                    ),
                ),
                dir(
                    "Cold Storage",
                    listOf(
                        cam("Freezer Entrance", "Warehouse North / Cold Storage"),
                        cam("Chiller Corridor", "Warehouse North / Cold Storage"),
                    ),
                ),
                dir(
                    "Packing Hall",
                    listOf(
                        cam("Packing Line East", "Warehouse North / Packing Hall"),
                        cam("Packing Line West", "Warehouse North / Packing Hall"),
                        cam("Pallet Wrapping Station", "Warehouse North / Packing Hall"),
                    ),
                ),
            ),
        ),
        dir(
            "Parking Complex",
            listOf(
                dir(
                    "Level B1",
                    listOf(
                        cam("B1 Ramp Entry", "Parking Complex / Level B1"),
                        cam("B1 Pay Station", "Parking Complex / Level B1"),
                        cam("B1 Stair Core", "Parking Complex / Level B1"),
                    ),
                ),
                dir(
                    "Level B2",
                    listOf(
                        cam("B2 Ramp Exit", "Parking Complex / Level B2"),
                        cam("B2 EV Charging Bay", "Parking Complex / Level B2"),
                    ),
                ),
                dir(
                    "Barrier Gates",
                    listOf(
                        cam("Gate In", "Parking Complex / Barrier Gates"),
                        cam("Gate Out", "Parking Complex / Barrier Gates"),
                    ),
                ),
            ),
        ),
        dir(
            "Retail Branch Valiasr",
            listOf(
                dir(
                    "Sales Floor",
                    listOf(
                        cam("Aisle 1 Electronics", "Retail Branch Valiasr / Sales Floor"),
                        cam("Aisle 2 Home Goods", "Retail Branch Valiasr / Sales Floor"),
                        cam("Checkout Lane 1", "Retail Branch Valiasr / Sales Floor"),
                        cam("Checkout Lane 2", "Retail Branch Valiasr / Sales Floor"),
                    ),
                ),
                dir(
                    "Back Office",
                    listOf(
                        cam("Stockroom Door", "Retail Branch Valiasr / Back Office"),
                        cam("Cash Office", "Retail Branch Valiasr / Back Office"),
                    ),
                ),
                dir(
                    "Storefront",
                    listOf(
                        cam("Window Display", "Retail Branch Valiasr / Storefront"),
                        cam("Street Frontage", "Retail Branch Valiasr / Storefront"),
                    ),
                ),
            ),
        ),
        dir(
            "Production Plant",
            listOf(
                dir(
                    "Assembly Hall A",
                    listOf(
                        cam("Robot Cell 1", "Production Plant / Assembly Hall A"),
                        cam("Robot Cell 2", "Production Plant / Assembly Hall A"),
                        cam("Quality Gate", "Production Plant / Assembly Hall A"),
                    ),
                ),
                dir(
                    "Assembly Hall B",
                    listOf(
                        cam("Welding Bay", "Production Plant / Assembly Hall B"),
                        cam("Paint Booth Entrance", "Production Plant / Assembly Hall B"),
                    ),
                ),
                dir(
                    "Utility Yard",
                    listOf(
                        cam("Boiler House", "Production Plant / Utility Yard"),
                        cam("Chemical Storage", "Production Plant / Utility Yard"),
                    ),
                ),
            ),
        ),
        dir(
            "Campus Perimeter",
            listOf(
                dir(
                    "North Fence",
                    listOf(
                        cam("Fence Segment N1", "Campus Perimeter / North Fence"),
                        cam("Fence Segment N2", "Campus Perimeter / North Fence"),
                    ),
                ),
                dir(
                    "East Gate",
                    listOf(
                        cam("East Guardhouse", "Campus Perimeter / East Gate"),
                        cam("East Barrier", "Campus Perimeter / East Gate"),
                    ),
                ),
                dir(
                    "Rooftop",
                    listOf(
                        cam("Rooftop PTZ West", "Campus Perimeter / Rooftop"),
                        cam("Rooftop PTZ East", "Campus Perimeter / Rooftop"),
                    ),
                ),
            ),
        ),
        dir(
            "Research Lab",
            listOf(
                dir(
                    "Clean Room",
                    listOf(
                        cam("Clean Room Airlock", "Research Lab / Clean Room"),
                        cam("Clean Room Bench", "Research Lab / Clean Room"),
                    ),
                ),
                dir(
                    "Cafeteria",
                    listOf(
                        cam("Cafeteria Hall", "Research Lab / Cafeteria"),
                        cam("Kitchen Pass", "Research Lab / Cafeteria"),
                    ),
                ),
            ),
        ),
    )

    val CAMERA_TREE: List<CameraTreeNode.DirectoryNode> = listOf(
        dir(
            name = "Directory",
            children = listOf(
                dir(
                    "Dide Negar Main",
                    listOf(
                        cam("Open Space North", "Directory / Dide Negar Main"),
                        cam("Dev-Hall 2", "Directory / Dide Negar Main"),
                        cam("Main Workspace", "Directory / Dide Negar Main"),
                    ),
                    defaultOpen = true,
                ),
                dir(
                    "Meeting Suites",
                    listOf(
                        dir(
                            "Meeting Room 1",
                            listOf(
                                cam("Meeting Room 1 · Front", "Meeting Suites / Meeting Room 1"),
                                cam("Meeting Room 1 · Rear", "Meeting Suites / Meeting Room 1"),
                            ),
                            defaultOpen = true,
                        ),
                        dir(
                            "Meeting Room 2",
                            listOf(
                                cam("Meeting Room 2 · Entry", "Meeting Suites / Meeting Room 2"),
                                cam("Meeting Room 2 · Table", "Meeting Suites / Meeting Room 2"),
                                cam("Conference Annex · East", "Meeting Suites / Meeting Room 2"),
                            ),
                            defaultOpen = true,
                        ),
                    ),
                    defaultOpen = true,
                ),
            ) + ENTERPRISE_DIRS,
            defaultOpen = true,
            isRoot = true,
        ),
    )

    fun collectDefaultOpenDirIds(nodes: List<CameraTreeNode> = CAMERA_TREE): Map<String, Boolean> {
        val map = mutableMapOf<String, Boolean>()
        fun walk(items: List<CameraTreeNode>) {
            for (item in items) {
                if (item is CameraTreeNode.DirectoryNode) {
                    map[item.id] = item.defaultOpen
                    walk(item.children)
                }
            }
        }
        walk(nodes)
        return map
    }

    fun countCamerasInNode(node: CameraTreeNode.DirectoryNode): Int {
        var total = 0
        for (child in node.children) {
            total += when (child) {
                is CameraTreeNode.CameraNode -> 1
                is CameraTreeNode.DirectoryNode -> countCamerasInNode(child)
            }
        }
        return total
    }

    val TOTAL_CAMERA_COUNT: Int = CAMERA_TREE.sumOf { countCamerasInNode(it) }
}
