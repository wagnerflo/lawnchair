package app.lawnchair.gestures.folder

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.util.FloatProperty
import android.widget.ImageView
import com.android.launcher3.folder.Folder
import com.android.launcher3.views.BaseDragLayer
import kotlin.math.min

/**
 * LC: morphs the custom icon of a folder into the open folder and back.
 *
 * The regular animation shows the folder growing out of its preview, or out of the cover app, which
 * isn't what a folder with a custom icon looks like. Therefore the icon is shown on top, following
 * the bounds of the folder, and is cross-faded with it.
 *
 * Has to be added as listener to the animator set that animates [PROGRESS].
 */
class FolderCustomIconMorph private constructor(
    private val folder: Folder,
    private val dragLayer: BaseDragLayer<*>,
    private val iconView: ImageView,
) : AnimatorListenerAdapter() {

    private val iconPosition = FloatArray(2)

    /** 0 if the folder is closed, 1 if it is open. A spring may exceed this range slightly. */
    private var progress = 0f
        set(value) {
            field = value
            update()
        }

    private fun update() {
        // The workspace is scaled while a folder is open, so the icon's position isn't constant.
        val folderIcon = folder.folderIcon
        val iconBounds = folderIcon.folderIconBounds
        iconPosition[0] = iconBounds.exactCenterX()
        iconPosition[1] = iconBounds.exactCenterY()
        val closedScale = dragLayer.getDescendantCoordRelativeToSelf(folderIcon, iconPosition)

        val lp = folder.layoutParams as BaseDragLayer.LayoutParams
        val size = iconView.width.toFloat()
        val openScale = min(lp.width, lp.height) / size
        val scale = lerp(closedScale, openScale, progress)
        iconView.scaleX = scale
        iconView.scaleY = scale
        iconView.translationX = lerp(iconPosition[0], lp.x + lp.width / 2f, progress) - size / 2
        iconView.translationY = lerp(iconPosition[1], lp.y + lp.height / 2f, progress) - size / 2

        // The folder is only faded while the icon is opaque, so that nothing shines through.
        iconView.alpha = 1 - ramp(ICON_OPAQUE, ICON_GONE, progress)
        folder.alpha = ramp(FOLDER_GONE, FOLDER_OPAQUE, progress)
    }

    override fun onAnimationStart(animation: Animator) {
        dragLayer.overlay.add(iconView)
    }

    override fun onAnimationEnd(animation: Animator) {
        dragLayer.overlay.remove(iconView)
        folder.alpha = 1f
    }

    companion object {
        private const val FOLDER_GONE = 0.2f
        private const val FOLDER_OPAQUE = 0.5f
        private const val ICON_OPAQUE = 0.5f
        private const val ICON_GONE = 0.85f

        @JvmField
        val PROGRESS = object : FloatProperty<FolderCustomIconMorph>("customIconProgress") {
            override fun get(morph: FolderCustomIconMorph): Float = morph.progress

            override fun setValue(morph: FolderCustomIconMorph, value: Float) {
                morph.progress = value
            }
        }

        /** Returns null if the folder doesn't show a custom icon. */
        @JvmStatic
        fun create(folder: Folder, isOpening: Boolean): FolderCustomIconMorph? {
            val folderIcon = folder.folderIcon ?: return null
            if (!folderIcon.customIconLoaded()) return null
            val dragLayer = folder.parent as? BaseDragLayer<*> ?: return null
            val icon = FolderCustomIcon.newDrawable(folder.context, folderIcon.mInfo) ?: return null
            val size = folderIcon.folderIconBounds.width()
            if (size <= 0) return null

            val iconView = ImageView(folder.context).apply {
                scaleType = ImageView.ScaleType.FIT_XY
                setImageDrawable(icon)
                // Views in an overlay aren't laid out by their parent
                layout(0, 0, size, size)
            }
            return FolderCustomIconMorph(folder, dragLayer, iconView).apply {
                progress = if (isOpening) 0f else 1f
            }
        }

        private fun lerp(start: Float, end: Float, progress: Float) = start + (end - start) * progress

        private fun ramp(start: Float, end: Float, value: Float) = ((value - start) / (end - start)).coerceIn(0f, 1f)
    }
}
