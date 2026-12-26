package app.lawnchair.widget

import android.graphics.Point
import android.graphics.Rect
import android.view.View
import com.android.launcher3.CellLayout
import com.android.launcher3.DeviceProfile
import com.android.launcher3.Utilities
import com.android.launcher3.Workspace
import com.android.launcher3.celllayout.CellLayoutLayoutParams
import com.android.launcher3.model.data.LauncherAppWidgetInfo
import kotlin.math.ceil

/**
 * Support for widgets that extend past the workspace grid up to the edges of the screen.
 *
 * Such a widget has no padding, and grows on every side on which it touches the border of the grid.
 * It ends at the navigation bar if that has buttons, and at the edge of the screen otherwise.
 * The grid itself, and with it all other items, isn't affected.
 */
object EdgeToEdgeWidget {

    private val NO_INSETS = Rect()

    @JvmStatic
    fun isEnabled(view: View): Boolean {
        val info = view.tag as? LauncherAppWidgetInfo ?: return false
        return info.hasOptionFlag(LauncherAppWidgetInfo.OPTION_EDGE_TO_EDGE)
    }

    /**
     * Computes the insets of an edge-to-edge widget relative to its cells. They are negative on the
     * sides on which the widget grows. The bottom one may be positive, as the grid itself can reach
     * behind the navigation bar if the dock is disabled.
     *
     * @param container the view containing the cells, already measured
     * @param invertHorizontally whether the columns are laid out from right to left
     */
    @JvmStatic
    fun getInsets(
        container: View,
        dp: DeviceProfile,
        lp: CellLayoutLayoutParams,
        cellWidth: Int,
        cellHeight: Int,
        countX: Int,
        countY: Int,
        borderSpace: Point,
        invertHorizontally: Boolean,
        outInsets: Rect,
    ) {
        var cellX = if (lp.useTmpCoords) lp.tmpCellX else lp.cellX
        val cellY = if (lp.useTmpCoords) lp.tmpCellY else lp.cellY
        if (invertHorizontally) cellX = countX - cellX - lp.cellHSpan

        // Extend behind the gesture handle, but not behind navigation buttons, which would cover the
        // widget and take its touches.
        val insets = if (dp.deviceProperties.isGestureMode) dp.insets else NO_INSETS
        val pagePadding = dp.workspacePadding
        val gridPadding = dp.cellLayoutPaddingPx

        // Cell sizes are rounded down. CellLayout centers the cells horizontally, and leaves the
        // remaining space at the bottom vertically.
        val unusedX = container.measuredWidth - countX * cellWidth - (countX - 1) * borderSpace.x
        val unusedY = container.measuredHeight - countY * cellHeight - (countY - 1) * borderSpace.y
        val unusedLeft = ceil(unusedX / 2f).toInt()

        var left = insets.left + pagePadding.left + gridPadding.left + unusedLeft
        var right = insets.right + pagePadding.right + gridPadding.right + unusedX - unusedLeft
        // Stay below the status bar
        val top = pagePadding.top + gridPadding.top
        var bottom = insets.bottom + pagePadding.bottom + gridPadding.bottom + unusedY

        // Don't cover the dock, which is empty if it is disabled
        if (dp.hotseatBarSizePx > 0) {
            when {
                !dp.isVerticalBarLayout -> bottom = 0
                dp.isSeascape -> left = 0
                else -> right = 0
            }
        }

        // Don't grow into the other panel if two pages are shown side by side
        val cellLayout = container.parent as? CellLayout
        val workspace = cellLayout?.parent as? Workspace<*>
        if (workspace != null && workspace.panelCount > 1) {
            val isFirstPanel = workspace.indexOfChild(cellLayout) % 2 == 0
            if (isFirstPanel != Utilities.isRtl(container.resources)) right = 0 else left = 0
        }

        outInsets.set(
            if (cellX <= 0) -left else 0,
            if (cellY <= 0) -top else 0,
            if (cellX + lp.cellHSpan >= countX) -right else 0,
            if (cellY + lp.cellVSpan >= countY) -bottom else 0,
        )
    }
}
