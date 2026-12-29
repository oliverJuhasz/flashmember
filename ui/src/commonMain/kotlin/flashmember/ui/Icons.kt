package flashmember.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's few icons, all drawn with the same line on a 24 by 24 grid. */
internal object Icons {
    val Back = line("Back", "M20 12H5M11 5l-7 7 7 7")
    val Undo = line("Undo", "M9 5L4 10l5 5M4 10h10a5.5 5.5 0 0 1 0 11h-3")
    val Check = line("Check", "M4 12.5l5.5 5.5L20 7")
    val Close = line("Close", "M6 6l12 12M18 6L6 18")
    val Plus = line("Plus", "M12 5v14M5 12h14")
    val Minus = line("Minus", "M5 12h14")
    val Edit = line("Edit", "M4 20l1-4.5L16.5 4a2.1 2.1 0 0 1 3 3L8.5 19z")
    val Bin = line("Bin", "M4 7h16M9 7V4h6v3M6.5 7l1 13h9l1-13")
    val More = line("More", "M12 5v.01M12 12v.01M12 19v.01", width = 3f)
    val Drag = line("Drag", "M5 9h14M5 15h14")
    val Settings = line("Settings", "M4 7h9M19 7h1M4 17h1M11 17h9M16 4.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5M8 14.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5")
    val Bolt = line("Bolt", "M13 3L5 14h6l-1 7 8-11h-6z")

    private fun line(name: String, path: String, width: Float = 2f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = addPathNodes(path),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
