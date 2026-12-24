package com.dnledger.dnledger.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object AppIcons {
    val Home: ImageVector = lucide(
        "lucide-house",
        "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
        "M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z",
    )
    val Users: ImageVector = lucide(
        "lucide-users",
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M16 3.128a4 4 0 0 1 0 7.744",
        "M22 21v-2a4 4 0 0 0-3-3.87",
        "M5 7a4 4 0 0 1 8 0a4 4 0 0 1-8 0z",
    )
    val HandCoins: ImageVector = lucide(
        "lucide-hand-coins",
        "M11 15h2a2 2 0 1 0 0-4h-3c-.6 0-1.1.2-1.4.6L3 17",
        "m7 21 1.6-1.4c.3-.4.8-.6 1.4-.6h4c1.1 0 2.1-.4 2.8-1.2l4.6-4.4a2 2 0 0 0-2.75-2.91l-4.2 3.9",
        "m2 16 6 6",
        "M13.1 9a2.9 2.9 0 0 1 5.8 0a2.9 2.9 0 0 1-5.8 0z",
        "M3 5a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
    )
    val Wallet: ImageVector = lucide(
        "lucide-wallet",
        "M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1",
        "M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4",
    )
    val Settings: ImageVector = lucide(
        "lucide-settings",
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M9 12a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
    )
    val CircleCheck: ImageVector = lucide(
        "lucide-circle-check",
        "M2 12a10 10 0 0 1 20 0a10 10 0 0 1-20 0z",
        "m9 12 2 2 4-4",
    )
    val Info: ImageVector = lucide(
        "lucide-info",
        "M2 12a10 10 0 0 1 20 0a10 10 0 0 1-20 0z",
        "M12 16v-4",
        "M12 8h.01",
    )
    val Search: ImageVector = lucide(
        "lucide-search",
        "m21 21-4.34-4.34",
        "M3 11a8 8 0 0 1 16 0a8 8 0 0 1-16 0z",
    )
    val X: ImageVector = lucide(
        "lucide-x",
        "M18 6 6 18",
        "m6 6 12 12",
    )
    val Plus: ImageVector = lucide(
        "lucide-plus",
        "M5 12h14",
        "M12 5v14",
    )
    val Check: ImageVector = lucide(
        "lucide-check",
        "M20 6 9 17l-5-5",
    )
    val TriangleAlert: ImageVector = lucide(
        "lucide-triangle-alert",
        "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3",
        "M12 9v4",
        "M12 17h.01",
    )
    val ArrowDownLeft: ImageVector = lucide(
        "lucide-arrow-down-left",
        "M17 7 7 17",
        "M17 17H7V7",
    )
    val ArrowUpRight: ImageVector = lucide(
        "lucide-arrow-up-right",
        "M7 7h10v10",
        "M7 17 17 7",
    )
    val UserPlus: ImageVector = lucide(
        "lucide-user-plus",
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M5 7a4 4 0 0 1 8 0a4 4 0 0 1-8 0z",
        "M19 8L19 14",
        "M22 11L16 11",
    )
    val ArrowUpDown: ImageVector = lucide(
        "lucide-arrow-up-down",
        "m21 16-4 4-4-4",
        "M17 20V4",
        "m3 8 4-4 4 4",
        "M7 4v16",
    )
    val Tags: ImageVector = lucide(
        "lucide-tags",
        "M13.172 2a2 2 0 0 1 1.414.586l6.71 6.71a2.4 2.4 0 0 1 0 3.408l-4.592 4.592a2.4 2.4 0 0 1-3.408 0l-6.71-6.71A2 2 0 0 1 6 9.172V3a1 1 0 0 1 1-1z",
        "M2 7v6.172a2 2 0 0 0 .586 1.414l6.71 6.71a2.4 2.4 0 0 0 3.191.193",
        filled = listOf("M10 6.5a0.5 0.5 0 0 1 1 0a0.5 0.5 0 0 1-1 0z"),
    )
    val Tag: ImageVector = lucide(
        "lucide-tag",
        "M12.586 2.586A2 2 0 0 0 11.172 2H4a2 2 0 0 0-2 2v7.172a2 2 0 0 0 .586 1.414l8.704 8.704a2.426 2.426 0 0 0 3.42 0l6.58-6.58a2.426 2.426 0 0 0 0-3.42z",
        filled = listOf("M7 7.5a0.5 0.5 0 0 1 1 0a0.5 0.5 0 0 1-1 0z"),
    )
    val Wifi: ImageVector = lucide(
        "lucide-wifi",
        "M12 20h.01",
        "M2 8.82a15 15 0 0 1 20 0",
        "M5 12.859a10 10 0 0 1 14 0",
        "M8.5 16.429a5 5 0 0 1 7 0",
    )
    val Banknote: ImageVector = lucide(
        "lucide-banknote",
        "M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z",
        "M10 12a2 2 0 0 1 4 0a2 2 0 0 1-4 0z",
        "M6 12h.01M18 12h.01",
    )
    val SlidersHorizontal: ImageVector = lucide(
        "lucide-sliders-horizontal",
        "M10 5H3",
        "M12 19H3",
        "M14 3v4",
        "M16 17v4",
        "M21 12h-9",
        "M21 19h-5",
        "M21 5h-7",
        "M8 10v4",
        "M8 12H3",
    )
    val FileText: ImageVector = lucide(
        "lucide-file-text",
        "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
        "M14 2v5a1 1 0 0 0 1 1h5",
        "M10 9H8",
        "M16 13H8",
        "M16 17H8",
    )
    val Share2: ImageVector = lucide(
        "lucide-share-2",
        "M15 5a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
        "M3 12a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
        "M15 19a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
        "M8.59 13.51L15.42 17.49",
        "M15.41 6.51L8.59 10.49",
    )
    val Archive: ImageVector = lucide(
        "lucide-archive",
        "M3 3h18a1 1 0 0 1 1 1v3a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1z",
        "M4 8v11a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8",
        "M10 12h4",
    )
    val Trash2: ImageVector = lucide(
        "lucide-trash-2",
        "M10 11v6",
        "M14 11v6",
        "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
        "M3 6h18",
        "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
    )
    val ChevronDown: ImageVector = lucide(
        "lucide-chevron-down",
        "m6 9 6 6 6-6",
    )
    val ChevronRight: ImageVector = lucide(
        "lucide-chevron-right",
        "m9 18 6-6-6-6",
    )
    val Phone: ImageVector = lucide(
        "lucide-phone",
        "M13.832 16.568a1 1 0 0 0 1.213-.303l.355-.465A2 2 0 0 1 17 15h3a2 2 0 0 1 2 2v3a2 2 0 0 1-2 2A18 18 0 0 1 2 4a2 2 0 0 1 2-2h3a2 2 0 0 1 2 2v3a2 2 0 0 1-.8 1.6l-.468.351a1 1 0 0 0-.292 1.233 14 14 0 0 0 6.392 6.384",
    )
    val MessageCircle: ImageVector = lucide(
        "lucide-message-circle",
        "M2.992 16.342a2 2 0 0 1 .094 1.167l-1.065 3.29a1 1 0 0 0 1.236 1.168l3.413-.998a2 2 0 0 1 1.099.092 10 10 0 1 0-4.777-4.719",
    )
    val MessageSquare: ImageVector = lucide(
        "lucide-message-square",
        "M22 17a2 2 0 0 1-2 2H6.828a2 2 0 0 0-1.414.586l-2.202 2.202A.71.71 0 0 1 2 21.286V5a2 2 0 0 1 2-2h16a2 2 0 0 1 2 2z",
    )
    val Copy: ImageVector = lucide(
        "lucide-copy",
        "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
    )
    val Share: ImageVector = lucide(
        "lucide-share",
        "M12 2v13",
        "m16 6-4-4-4 4",
        "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8",
    )
    val CircleAlert: ImageVector = lucide(
        "lucide-circle-alert",
        "M2 12a10 10 0 0 1 20 0a10 10 0 0 1-20 0z",
        "M12 8L12 12",
        "M12 16L12.01 16",
    )
    val Contact: ImageVector = lucide(
        "lucide-contact",
        "M16 2v2",
        "M7 22v-2a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v2",
        "M8 2v2",
        "M9 11a3 3 0 0 1 6 0a3 3 0 0 1-6 0z",
        "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
    )
    val Calendar: ImageVector = lucide(
        "lucide-calendar",
        "M8 2v4",
        "M16 2v4",
        "M5 4h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z",
        "M3 10h18",
    )
    val ArrowLeft: ImageVector = lucide(
        "lucide-arrow-left",
        "m12 19-7-7 7-7",
        "M19 12H5",
    )
    val Minus: ImageVector = lucide(
        "lucide-minus",
        "M5 12h14",
    )
    val ShieldCheck: ImageVector = lucide(
        "lucide-shield-check",
        "M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z",
        "m9 12 2 2 4-4",
    )
    val Lock: ImageVector = lucide(
        "lucide-lock",
        "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z",
        "M7 11V7a5 5 0 0 1 10 0v4",
    )
    val FileJson: ImageVector = lucide(
        "lucide-file-json",
        "M15 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7Z",
        "M14 2v4a2 2 0 0 0 2 2h4",
        "M10 12a1 1 0 0 0-1 1v1a1 1 0 0 1-1 1 1 1 0 0 1 1 1v1a1 1 0 0 0 1 1",
        "M14 18a1 1 0 0 0 1-1v-1a1 1 0 0 1 1-1 1 1 0 0 1-1-1v-1a1 1 0 0 0-1-1",
    )
    val Coins: ImageVector = lucide(
        "lucide-coins",
        "M2 8a6 6 0 0 1 12 0a6 6 0 0 1-12 0z",
        "M18.09 10.37A6 6 0 1 1 10.34 18",
        "M7 6h1v4",
        "m16.71 13.88.7.71-2.82 2.82",
    )
    val ArchiveRestore: ImageVector = lucide(
        "lucide-archive-restore",
        "M4 8v11a2 2 0 0 0 2 2h2",
        "M20 8v11a2 2 0 0 1-2 2h-2",
        "m9 15 3-3 3 3",
        "M12 12v9",
    )
    val Moon: ImageVector = lucide(
        "lucide-moon",
        "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z",
    )
    val Download: ImageVector = lucide(
        "lucide-download",
        "M12 15V3",
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        "m7 10 5 5 5-5",
    )
    val Upload: ImageVector = lucide(
        "lucide-upload",
        "M12 3v12",
        "m17 8-5-5-5 5",
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
    )
    val User: ImageVector = lucide(
        "lucide-user",
        "M8 7a4 4 0 0 1 8 0a4 4 0 0 1-8 0z",
        "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
    )
    val Receipt: ImageVector = lucide(
        "lucide-receipt",
        "M8 8h8",
        "M8 12h8",
        "M8 16h6",
        "M4 3a1 1 0 0 1 1-1 1.3 1.3 0 0 1 .7.2l.933.6a1.3 1.3 0 0 0 1.4 0l.934-.6a1.3 1.3 0 0 1 1.4 0l.933.6a1.3 1.3 0 0 0 1.4 0l.933-.6a1.3 1.3 0 0 1 1.4 0l.934.6a1.3 1.3 0 0 0 1.4 0l.933-.6A1.3 1.3 0 0 1 19 2a1 1 0 0 1 1 1v18a1 1 0 0 1-1 1 1.3 1.3 0 0 1-.7-.2l-.933-.6a1.3 1.3 0 0 0-1.4 0l-.934.6a1.3 1.3 0 0 1-1.4 0l-.933-.6a1.3 1.3 0 0 0-1.4 0l-.933.6a1.3 1.3 0 0 1-1.4 0l-.934-.6a1.3 1.3 0 0 0-1.4 0l-.933.6a1.3 1.3 0 0 1-.7.2 1 1 0 0 1-1-1z",
    )
    val RefreshCw: ImageVector = lucide(
        "lucide-refresh-cw",
        "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
        "M21 3v5h-5",
        "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
        "M8 16H3v5",
    )
    val ExternalLink: ImageVector = lucide(
        "lucide-external-link",
        "M15 3h6v6",
        "M10 14 21 3",
        "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
    )
    val MoreVertical: ImageVector = lucide(
        "lucide-ellipsis-vertical",
        filled = listOf(
            "M12 5m-1 0a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M12 12m-1 0a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M12 19m-1 0a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        ),
    )

    private fun lucide(
        name: String,
        vararg paths: String,
        filled: List<String> = emptyList(),
    ): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        val strokeColor = SolidColor(Color.Black)
        for (path in paths) {
            builder.addPath(
                pathData = addPathNodes(path),
                stroke = strokeColor,
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        val fillColor = SolidColor(Color.Black)
        for (path in filled) {
            builder.addPath(
                pathData = addPathNodes(path),
                fill = fillColor,
            )
        }
        return builder.build()
    }
}
