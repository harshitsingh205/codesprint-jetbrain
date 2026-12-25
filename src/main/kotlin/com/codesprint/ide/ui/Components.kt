package com.codesprint.ide.ui

import com.codesprint.ide.core.TimeUtil
import com.codesprint.ide.core.WeekDay
import com.intellij.icons.AllIcons
import com.intellij.openapi.ui.VerticalFlowLayout
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.BorderLayout
import java.awt.Color
import java.awt.Cursor
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Font
import java.awt.FontMetrics
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GridLayout
import java.awt.LinearGradientPaint
import java.awt.Rectangle
import java.awt.RenderingHints
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.geom.Arc2D
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import javax.accessibility.AccessibleContext
import javax.accessibility.AccessibleRole
import javax.swing.BorderFactory
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.JTextArea
import javax.swing.SwingConstants
import javax.swing.Timer

/** Shared colours. Every colour is a [JBColor], so light and dark IDE themes are handled by the platform. */
object Palette {
    val accent = JBColor(Color(0x2563EB), Color(0x4C8DFF))
    val accentSoft = JBColor(Color(0xBFD3FA), Color(0x2F4A7D))
    val track = JBColor(Color(0xE2E8F0), Color(0x3C4150))
    val cardFill = JBColor(Color(0xF6F8FB), Color(0x2B2D33))
    val cardLine = JBColor(Color(0xD8DEE8), Color(0x3E424C))
    val success = JBColor(Color(0x15803D), Color(0x57B77B))
    val pillTrack = JBColor(Color(0xE8EDF5), Color(0x222429))
    val pillActive = JBColor(Color(0xFFFFFF), Color(0x393D47))
    val pillLine = JBColor(Color(0xD0D7E2), Color(0x4A4F5B))
    val skeletonBase = JBColor(Color(0xE4E9F1), Color(0x34373F))
    val skeletonHighlight = JBColor(Color(0xF3F6FA), Color(0x454954))
    val muted: Color get() = UIUtil.getContextHelpForeground()
}

private fun Graphics.antialiased(): Graphics2D = (create() as Graphics2D).apply {
    setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
    setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
}

/** Rounded surface used for the dashboard sections. */
open class RoundedCard(layout: java.awt.LayoutManager = BorderLayout()) : JPanel(layout) {
    init {
        isOpaque = false
        border = JBUI.Borders.empty(10)
    }

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val arc = JBUI.scale(12).toDouble()
            val shape = RoundRectangle2D.Double(0.5, 0.5, width - 1.0, height - 1.0, arc, arc)
            g2.color = Palette.cardFill
            g2.fill(shape)
            g2.color = Palette.cardLine
            g2.draw(shape)
        } finally {
            g2.dispose()
        }
    }
}

/** Circular countdown with the remaining time in the middle. */
class RingComponent : JComponent() {
    var progress: Double = 0.0
        set(value) {
            val v = value.coerceIn(0.0, 1.0)
            if (v != field) { field = v; repaint() }
        }
    var timeText: String = "25:00"
        set(value) { if (value != field) { field = value; repaint() } }
    var subText: String = "Focus session"
        set(value) { if (value != field) { field = value; repaint() } }

    init {
        isOpaque = false
        accessibleContext.accessibleName = "Timer"
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(168), JBUI.scale(168))
    override fun getMinimumSize(): Dimension = Dimension(JBUI.scale(120), JBUI.scale(120))

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val stroke = JBUI.scale(8).toFloat()
            val size = (minOf(width, height) - stroke - 2).toDouble()
            val x = (width - size) / 2.0
            val y = (height - size) / 2.0
            g2.stroke = java.awt.BasicStroke(stroke, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
            g2.color = Palette.track
            g2.draw(Ellipse2D.Double(x, y, size, size))
            if (progress > 0.0) {
                g2.color = Palette.accent
                g2.draw(Arc2D.Double(x, y, size, size, 90.0, -360.0 * progress, Arc2D.OPEN))
            }

            val fontSize = if (timeText.length > 5) JBUI.scale(24).toFloat() else JBUI.scale(30).toFloat()
            val timeFont = JBUI.Fonts.label().deriveFont(Font.BOLD, fontSize)
            g2.font = timeFont
            g2.color = UIUtil.getLabelForeground()
            val tm: FontMetrics = g2.fontMetrics
            val timeX = (width - tm.stringWidth(timeText)) / 2
            val timeY = height / 2 + tm.ascent / 2 - JBUI.scale(6)
            g2.drawString(timeText, timeX, timeY)

            g2.font = JBUI.Fonts.smallFont()
            g2.color = Palette.muted
            val sm = g2.fontMetrics
            g2.drawString(subText, (width - sm.stringWidth(subText)) / 2, timeY + sm.height + JBUI.scale(4))
        } finally {
            g2.dispose()
        }
    }
}

/** Row of dots showing how many focus sessions of the current cycle are done. */
class DotsComponent : JComponent() {
    private var done = 0
    private var total = 4

    init {
        isOpaque = false
    }

    fun update(done: Int, total: Int) {
        if (done == this.done && total == this.total) return
        this.done = done
        this.total = total
        accessibleContext.accessibleName = "$done of $total focus sessions completed in this cycle"
        toolTipText = accessibleContext.accessibleName
        revalidate()
        repaint()
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(16) * total, JBUI.scale(14))

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val d = JBUI.scale(9).toDouble()
            val gap = JBUI.scale(7).toDouble()
            val totalWidth = total * d + (total - 1) * gap
            var x = (width - totalWidth) / 2
            val y = (height - d) / 2
            for (i in 0 until total) {
                val dot = Ellipse2D.Double(x, y, d, d)
                if (i < done) {
                    g2.color = Palette.accent
                    g2.fill(dot)
                } else {
                    g2.color = Palette.track
                    g2.fill(dot)
                }
                x += d + gap
            }
        } finally {
            g2.dispose()
        }
    }
}

/** Slim horizontal progress bar. */
class BarComponent : JComponent() {
    var fraction: Double = 0.0
        set(value) {
            val v = value.coerceIn(0.0, 1.0)
            if (v != field) { field = v; repaint() }
        }
    var complete: Boolean = false
        set(value) { if (value != field) { field = value; repaint() } }

    init {
        isOpaque = false
        accessibleContext.accessibleName = "Daily goal progress"
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(120), JBUI.scale(8))
    override fun getMinimumSize(): Dimension = Dimension(JBUI.scale(40), JBUI.scale(8))
    override fun getMaximumSize(): Dimension = Dimension(Int.MAX_VALUE, JBUI.scale(8))

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val h = height.toDouble()
            g2.color = Palette.track
            g2.fill(RoundRectangle2D.Double(0.0, 0.0, width.toDouble(), h, h, h))
            val fillWidth = width * fraction
            if (fillWidth > 0) {
                g2.color = if (complete) Palette.success else Palette.accent
                g2.fill(RoundRectangle2D.Double(0.0, 0.0, maxOf(fillWidth, h), h, h, h))
            }
        } finally {
            g2.dispose()
        }
    }
}

/** Seven day bar chart. Hover a bar to see the exact focus time. */
class WeekChart : JComponent() {
    private var days: List<WeekDay> = emptyList()
    private var maxMs: Long = 1

    init {
        isOpaque = false
        toolTipText = ""
        accessibleContext.accessibleName = "Focus time for the last seven days"
    }

    fun update(days: List<WeekDay>, maxMs: Long) {
        if (days == this.days && maxMs == this.maxMs) return
        this.days = days
        this.maxMs = maxOf(1L, maxMs)
        accessibleContext.accessibleDescription = days.joinToString("; ") { describe(it) }
        repaint()
    }

    private fun describe(day: WeekDay) =
        day.fullLabel + (if (day.isToday) " (today)" else "") + ": " + TimeUtil.formatDuration(day.focusMs)

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(160), JBUI.scale(96))
    override fun getMinimumSize(): Dimension = Dimension(JBUI.scale(100), JBUI.scale(80))

    private fun columnWidth(): Double = if (days.isEmpty()) 0.0 else width.toDouble() / days.size

    override fun getToolTipText(event: MouseEvent): String? {
        if (days.isEmpty()) return null
        val index = (event.x / columnWidth()).toInt().coerceIn(0, days.size - 1)
        return describe(days[index])
    }

    override fun paintComponent(g: Graphics) {
        if (days.isEmpty()) return
        val g2 = g.antialiased()
        try {
            g2.font = JBUI.Fonts.smallFont()
            val fm = g2.fontMetrics
            val labelHeight = fm.height + JBUI.scale(2)
            val chartHeight = height - labelHeight - JBUI.scale(4)
            val col = columnWidth()
            val barWidth = minOf(col * 0.55, JBUI.scale(18).toDouble())

            days.forEachIndexed { i, day ->
                val cx = col * i + col / 2
                val fraction = day.focusMs.toDouble() / maxMs
                var barHeight = chartHeight * fraction
                if (day.active) barHeight = maxOf(barHeight, JBUI.scale(3).toDouble())
                val top = chartHeight - barHeight
                val radius = JBUI.scale(4).toDouble()

                g2.color = Palette.track
                g2.fill(RoundRectangle2D.Double(cx - barWidth / 2, 0.0, barWidth, chartHeight.toDouble(), radius, radius))
                if (barHeight > 0) {
                    g2.color = if (day.isToday) Palette.accent else Palette.accentSoft
                    g2.fill(RoundRectangle2D.Double(cx - barWidth / 2, top, barWidth, barHeight, radius, radius))
                }
                g2.color = if (day.isToday) UIUtil.getLabelForeground() else Palette.muted
                g2.drawString(day.label, (cx - fm.stringWidth(day.label) / 2).toFloat(), (height - fm.descent - 1).toFloat())
            }
        } finally {
            g2.dispose()
        }
    }
}

/**
 * Read-only, word-wrapping text. A plain [JLabel] cannot wrap inside vertical flow
 * layouts, so this re-validates once its real width is known.
 */
class WrappedText(text: String = "", muted: Boolean = false, bold: Boolean = false) : JTextArea(text) {
    init {
        lineWrap = true
        wrapStyleWord = true
        isEditable = false
        isFocusable = false
        isOpaque = false
        border = BorderFactory.createEmptyBorder()
        font = if (bold) UIUtil.getLabelFont().deriveFont(Font.BOLD) else UIUtil.getLabelFont()
        foreground = if (muted) Palette.muted else UIUtil.getLabelForeground()
        addComponentListener(object : ComponentAdapter() {
            private var lastWidth = -1
            override fun componentResized(e: ComponentEvent) {
                if (width != lastWidth) {
                    lastWidth = width
                    revalidate()
                }
            }
        })
    }

    override fun setText(t: String?) {
        if (t != text) {
            super.setText(t)
            revalidate()
        }
    }
}

/** Section header that shows or hides its body; keyboard operable because it is a real button. */
class CollapsibleSection(
    title: String,
    private val body: JComponent,
    expanded: Boolean,
    private val onToggle: (Boolean) -> Unit,
) : RoundedCard(BorderLayout(0, JBUI.scale(8))) {

    private val header = JButton(title).apply {
        horizontalAlignment = SwingConstants.LEFT
        isBorderPainted = false
        isContentAreaFilled = false
        isFocusPainted = true
        border = JBUI.Borders.empty(2, 0)
        font = font.deriveFont(Font.BOLD)
        iconTextGap = JBUI.scale(6)
    }
    private var expanded = expanded

    init {
        add(header, BorderLayout.NORTH)
        add(body, BorderLayout.CENTER)
        header.addActionListener {
            this.expanded = !this.expanded
            apply()
            onToggle(this.expanded)
        }
        apply()
    }

    private fun apply() {
        body.isVisible = expanded
        header.icon = if (expanded) AllIcons.General.ArrowDown else AllIcons.General.ArrowRight
        header.accessibleContext.accessibleDescription = if (expanded) "Expanded" else "Collapsed"
        revalidate()
        repaint()
    }
}

fun mutedLabel(text: String = ""): JBLabel = JBLabel(text).apply {
    foreground = Palette.muted
    font = JBUI.Fonts.smallFont()
}

/**
 * Modern pill-style segmented control for switching between primary dashboard modes
 * (e.g. Stopwatch and Pomodoro). Fully keyboard accessible (Tab, Left/Right, Space/Enter)
 * and themed cleanly for both light and dark IDE appearances.
 */
class SegmentedToggle<T>(
    private val items: List<Pair<T, String>>,
    initial: T,
    private val onSelect: (T) -> Unit,
) : JComponent() {
    var selected: T = initial
        set(value) {
            if (field != value) {
                field = value
                accessibleContext.accessibleDescription = labelFor(value)
                repaint()
            }
        }

    private var hoveredIndex: Int = -1
    private val badgeMap: MutableMap<T, Boolean> = mutableMapOf()
    private var tabListAccessibleContext: AccessibleContext? = null

    init {
        isOpaque = false
        isFocusable = true
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
        accessibleContext.accessibleName = "Timer mode switcher"
        accessibleContext.accessibleDescription = labelFor(initial)

        addMouseListener(object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                requestFocusInWindow()
                val idx = indexAt(e.x)
                if (idx in items.indices) selectIndex(idx)
            }

            override fun mouseExited(e: MouseEvent) {
                if (hoveredIndex != -1) {
                    hoveredIndex = -1
                    repaint()
                }
            }
        })

        addMouseMotionListener(object : MouseAdapter() {
            override fun mouseMoved(e: MouseEvent) {
                val idx = indexAt(e.x)
                if (idx != hoveredIndex) {
                    hoveredIndex = idx
                    repaint()
                }
            }
        })

        addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                val current = items.indexOfFirst { it.first == selected }.coerceAtLeast(0)
                when (e.keyCode) {
                    KeyEvent.VK_LEFT -> selectIndex((current - 1 + items.size) % items.size)
                    KeyEvent.VK_RIGHT -> selectIndex((current + 1) % items.size)
                    KeyEvent.VK_HOME -> selectIndex(0)
                    KeyEvent.VK_END -> selectIndex(items.lastIndex)
                    KeyEvent.VK_SPACE, KeyEvent.VK_ENTER -> selectIndex(current)
                }
            }
        })

        addFocusListener(object : FocusAdapter() {
            override fun focusGained(e: FocusEvent) = repaint()
            override fun focusLost(e: FocusEvent) = repaint()
        })
    }

    /** Shows a subtle live indicator dot next to an inactive tab when its timer is running. */
    fun setRunningBadge(item: T, active: Boolean) {
        if (badgeMap[item] == active) return
        badgeMap[item] = active
        repaint()
    }

    private fun labelFor(item: T): String = items.firstOrNull { it.first == item }?.second.orEmpty()

    private fun indexAt(x: Int): Int {
        if (items.isEmpty() || width <= 0) return -1
        val pad = JBUI.scale(3)
        val usable = (width - pad * 2).coerceAtLeast(1)
        return ((x - pad) * items.size / usable).coerceIn(0, items.lastIndex)
    }

    private fun selectIndex(index: Int) {
        val item = items[index].first
        if (item == selected) return
        selected = item
        onSelect(item)
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(220), JBUI.scale(34))
    override fun getMinimumSize(): Dimension = Dimension(JBUI.scale(150), JBUI.scale(32))
    override fun getMaximumSize(): Dimension = Dimension(Int.MAX_VALUE, JBUI.scale(34))

    override fun getAccessibleContext(): AccessibleContext {
        var ctx = tabListAccessibleContext
        if (ctx == null) {
            ctx = object : AccessibleJComponent() {
                override fun getAccessibleRole(): AccessibleRole = AccessibleRole.PAGE_TAB_LIST
            }
            tabListAccessibleContext = ctx
        }
        return ctx
    }

    override fun paintComponent(g: Graphics) {
        if (items.isEmpty()) return
        val g2 = g.antialiased()
        try {
            val w = width.toDouble()
            val h = height.toDouble()
            val outerArc = JBUI.scale(10).toDouble()
            val pad = JBUI.scale(3).toDouble()

            val track = RoundRectangle2D.Double(0.5, 0.5, w - 1.0, h - 1.0, outerArc, outerArc)
            g2.color = Palette.pillTrack
            g2.fill(track)
            g2.color = if (isFocusOwner) Palette.accent else Palette.cardLine
            g2.draw(track)

            val segW = (w - pad * 2) / items.size
            val segH = h - pad * 2
            val innerArc = JBUI.scale(7).toDouble()

            items.forEachIndexed { i, (item, label) ->
                val sx = pad + i * segW
                val isSelected = item == selected
                val isHovered = i == hoveredIndex && !isSelected

                if (isSelected) {
                    val pill = RoundRectangle2D.Double(sx + 0.5, pad + 0.5, segW - 1.0, segH - 1.0, innerArc, innerArc)
                    g2.color = Palette.pillActive
                    g2.fill(pill)
                    g2.color = Palette.pillLine
                    g2.draw(pill)
                } else if (isHovered) {
                    val hover = RoundRectangle2D.Double(sx + 1.0, pad + 1.0, segW - 2.0, segH - 2.0, innerArc, innerArc)
                    g2.color = Palette.cardLine.withAlpha(70)
                    g2.fill(hover)
                }

                g2.font = JBUI.Fonts.label().deriveFont(if (isSelected) Font.BOLD else Font.PLAIN)
                g2.color = if (isSelected) UIUtil.getLabelForeground() else Palette.muted
                val fm = g2.fontMetrics
                val hasBadge = badgeMap[item] == true
                val dotSize = JBUI.scale(6)
                val dotGap = if (hasBadge) JBUI.scale(5) else 0
                val contentWidth = fm.stringWidth(label) + (if (hasBadge) dotSize + dotGap else 0)
                val textX = (sx + (segW - contentWidth) / 2.0).toFloat()
                val textY = ((h - fm.height) / 2.0 + fm.ascent).toFloat()
                g2.drawString(label, textX, textY)

                if (hasBadge) {
                    val dx = textX + fm.stringWidth(label) + dotGap
                    val dy = (h - dotSize) / 2.0
                    g2.color = Palette.accent
                    g2.fill(Ellipse2D.Double(dx.toDouble(), dy, dotSize.toDouble(), dotSize.toDouble()))
                }
            }
        } finally {
            g2.dispose()
        }
    }
}

private fun Color.withAlpha(alpha: Int): Color = Color(red, green, blue, alpha.coerceIn(0, 255))

/** Rounded shimmering placeholder block driven by a shared phase (0f..1f). */
private class SkeletonBlock(
    private val phaseProvider: () -> Float,
    private val blockWidth: Int,
    private val blockHeight: Int,
    private val radiusPx: Int = 6,
    private val stretchWidth: Boolean = false,
) : JComponent() {
    init {
        isOpaque = false
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(blockWidth), JBUI.scale(blockHeight))
    override fun getMinimumSize(): Dimension = Dimension(if (stretchWidth) JBUI.scale(40) else JBUI.scale(blockWidth), JBUI.scale(blockHeight))
    override fun getMaximumSize(): Dimension = Dimension(if (stretchWidth) Int.MAX_VALUE else JBUI.scale(blockWidth), JBUI.scale(blockHeight))

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val arc = JBUI.scale(radiusPx).toDouble()
            val shape = RoundRectangle2D.Double(0.0, 0.0, width.toDouble(), height.toDouble(), arc, arc)
            g2.paint = shimmerPaint(phaseProvider(), width.toFloat(), height.toFloat())
            g2.fill(shape)
        } finally {
            g2.dispose()
        }
    }
}

/** Circular shimmering placeholder mirroring [RingComponent] during initial load. */
private class SkeletonRing(private val phaseProvider: () -> Float) : JComponent() {
    init {
        isOpaque = false
    }

    override fun getPreferredSize(): Dimension = Dimension(JBUI.scale(168), JBUI.scale(168))
    override fun getMinimumSize(): Dimension = Dimension(JBUI.scale(120), JBUI.scale(120))

    override fun paintComponent(g: Graphics) {
        val g2 = g.antialiased()
        try {
            val stroke = JBUI.scale(8).toFloat()
            val size = (minOf(width, height) - stroke - 2).toDouble()
            val x = (width - size) / 2.0
            val y = (height - size) / 2.0
            val paint = shimmerPaint(phaseProvider(), width.toFloat(), height.toFloat())
            g2.paint = paint
            g2.stroke = java.awt.BasicStroke(stroke, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND)
            g2.draw(Ellipse2D.Double(x, y, size, size))

            // Subtle placeholder lines inside the ring for clock & subtitle.
            val tw = JBUI.scale(78).toDouble()
            val th = JBUI.scale(24).toDouble()
            g2.fill(RoundRectangle2D.Double((width - tw) / 2.0, height / 2.0 - th + JBUI.scale(6), tw, th, JBUI.scale(6).toDouble(), JBUI.scale(6).toDouble()))
            val sw = JBUI.scale(56).toDouble()
            val sh = JBUI.scale(10).toDouble()
            g2.fill(RoundRectangle2D.Double((width - sw) / 2.0, height / 2.0 + JBUI.scale(14), sw, sh, JBUI.scale(5).toDouble(), JBUI.scale(5).toDouble()))
        } finally {
            g2.dispose()
        }
    }
}

private fun shimmerPaint(phase: Float, w: Float, h: Float): LinearGradientPaint {
    val span = maxOf(w, JBUI.scale(140).toFloat())
    val offset = -span + phase * span * 2.6f
    val base = Palette.skeletonBase
    val highlight = Palette.skeletonHighlight
    return LinearGradientPaint(
        offset,
        0f,
        offset + span,
        h * 0.25f,
        floatArrayOf(0f, 0.5f, 1f),
        arrayOf<Color>(base, highlight, base),
    )
}

/**
 * Full-layout loading skeleton matching the CodeSprint dashboard structure. Drives a
 * single synchronized shimmer animation and stops cleanly when hidden or disposed.
 */
class DashboardSkeletonPanel : JPanel(BorderLayout()) {
    private var phase: Float = 0f
    private val shimmerTimer = Timer(40) {
        phase = (phase + 0.045f) % 1.0f
        repaint()
    }.apply { isRepeats = true }

    init {
        isOpaque = false
        border = JBUI.Borders.empty(10)
        accessibleContext.accessibleName = "Loading CodeSprint dashboard"

        val column = JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(10), true, false)).apply {
            isOpaque = false
            // Header
            add(JPanel(BorderLayout(JBUI.scale(8), 0)).apply {
                isOpaque = false
                add(JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(8), 0)).apply {
                    isOpaque = false
                    add(block(28, 28, radius = 8))
                    add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(4), false, false)).apply {
                        isOpaque = false
                        add(block(92, 13))
                        add(block(118, 9))
                    })
                }, BorderLayout.WEST)
                add(block(22, 22, radius = 11), BorderLayout.EAST)
            })
            // Greeting
            add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(5), true, false)).apply {
                isOpaque = false
                add(block(120, 16))
                add(block(210, 11, stretch = true))
            })
            // Segmented switcher (Stopwatch | Pomodoro)
            add(block(220, 34, radius = 10, stretch = true))
            // Timer card
            add(RoundedCard().apply {
                add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(10), true, false)).apply {
                    isOpaque = false
                    add(JPanel(GridLayout(1, 3, JBUI.scale(6), 0)).apply {
                        isOpaque = false
                        repeat(3) { add(block(64, 24, radius = 6, stretch = true)) }
                    })
                    add(JPanel(FlowLayout(FlowLayout.CENTER, 0, 0)).apply {
                        isOpaque = false
                        add(SkeletonRing { phase })
                    })
                    add(JPanel(FlowLayout(FlowLayout.CENTER, 0, 0)).apply {
                        isOpaque = false
                        add(block(86, 11))
                    })
                    add(JPanel(FlowLayout(FlowLayout.CENTER, JBUI.scale(8), 0)).apply {
                        isOpaque = false
                        add(block(86, 28, radius = 6))
                        add(block(72, 28, radius = 6))
                    })
                }, BorderLayout.CENTER)
            })
            // Daily goal card
            add(RoundedCard().apply {
                add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(8), true, false)).apply {
                    isOpaque = false
                    add(block(90, 13))
                    add(block(180, 8, radius = 4, stretch = true))
                    add(JPanel(FlowLayout(FlowLayout.LEFT, JBUI.scale(4), 0)).apply {
                        isOpaque = false
                        repeat(4) { add(block(42, 22, radius = 6)) }
                    })
                }, BorderLayout.CENTER)
            })
            // Statistics card
            add(RoundedCard().apply {
                add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(8), true, false)).apply {
                    isOpaque = false
                    add(block(80, 13))
                    add(JPanel(GridLayout(3, 2, JBUI.scale(12), JBUI.scale(8))).apply {
                        isOpaque = false
                        repeat(6) {
                            add(JPanel(VerticalFlowLayout(VerticalFlowLayout.TOP, 0, JBUI.scale(3), false, false)).apply {
                                isOpaque = false
                                add(block(48, 9))
                                add(block(62, 13))
                            })
                        }
                    })
                }, BorderLayout.CENTER)
            })
        }
        add(column, BorderLayout.NORTH)
    }

    private fun block(w: Int, h: Int, radius: Int = 5, stretch: Boolean = false): SkeletonBlock =
        SkeletonBlock({ phase }, w, h, radius, stretch)

    fun startAnimation() {
        if (!shimmerTimer.isRunning) shimmerTimer.start()
    }

    fun stopAnimation() {
        shimmerTimer.stop()
    }
}
