package com.music.bitchord.desktop

import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Guid.CLSID
import com.sun.jna.platform.win32.Guid.IID
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HBITMAP
import com.sun.jna.platform.win32.WinDef.HICON
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinGDI
import com.sun.jna.platform.win32.WinNT.HRESULT
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.W32APIOptions
import java.awt.EventQueue
import java.awt.Window
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * Windows taskbar thumbnail hover controls (`ITaskbarList3`):
 * Shuffle / Previous / Play-Pause / Next / Repeat.
 *
 * Mirrors BitChord-PC's `thumbar.ts` (32x32 SDF-antialiased glyphs, theme-aware
 * dark/light icons, and retry/TaskbarButtonCreated handling) using JNA COM.
 * No-ops on non-Windows platforms.
 */
internal object DesktopWindowsThumbar {

    enum class Action { TOGGLE_SHUFFLE, PREVIOUS, TOGGLE_PLAY, NEXT, CYCLE_REPEAT }

    data class State(
        val hasTrack: Boolean = false,
        val playing: Boolean = false,
        val hasNext: Boolean = false,
        val shuffle: Boolean = false,
        val repeat: DesktopRepeatMode = DesktopRepeatMode.OFF,
    )

    private enum class Glyph {
        SHUFFLE_OFF,
        SHUFFLE_ON,
        PREVIOUS,
        PLAY,
        PAUSE,
        NEXT,
        REPEAT_OFF,
        REPEAT_ALL,
        REPEAT_ONE,
    }

    private const val ICON_SIZE = 32
    private const val ID_SHUFFLE = 1001
    private const val ID_PREVIOUS = 1002
    private const val ID_PLAY_PAUSE = 1003
    private const val ID_NEXT = 1004
    private const val ID_REPEAT = 1005

    private const val THB_ICON = 0x00000002
    private const val THB_TOOLTIP = 0x00000004
    private const val THB_FLAGS = 0x00000008
    private const val THBF_ENABLED = 0x00000000
    private const val THBF_DISABLED = 0x00000001
    internal const val THBN_CLICKED = 0x1800

    private val CLSID_TASKBAR_LIST = CLSID("{56FDF344-FD6D-11d0-958A-006097C9A090}")
    private val IID_ITASKBAR_LIST3 = IID("{EA1AFB91-9E28-4B86-90E9-9E9F8A5EEFAF}")

    @Volatile
    private var currentState = State()

    @Volatile
    private var currentHwnd: HWND? = null

    @Volatile
    private var buttonsAdded = false

    @Volatile
    private var actionHandler: (Action) -> Unit = {}

    private var taskbarPtr: Pointer? = null
    private var darkIcons: Map<Glyph, HICON>? = null
    private var lightIcons: Map<Glyph, HICON>? = null

    fun bind(onAction: (Action) -> Unit) {
        actionHandler = onAction
    }

    fun attach(window: Window?) {
        if (!DesktopPlatform.isWindows || window == null) return
        val pointer = runCatching { Native.getWindowPointer(window) }.getOrNull() ?: return
        if (Pointer.nativeValue(pointer) == 0L) return
        currentHwnd = HWND(pointer)
        buttonsAdded = false
        EventQueue.invokeLater { applyInternal() }
    }

    fun update(state: State) {
        if (!DesktopPlatform.isWindows) return
        if (state == currentState) return
        currentState = state
        EventQueue.invokeLater { applyInternal() }
    }

    fun onTaskbarButtonCreated() {
        if (!DesktopPlatform.isWindows) return
        buttonsAdded = false
        EventQueue.invokeLater { applyInternal() }
    }

    fun onCommand(buttonId: Int): Boolean {
        val action = when (buttonId) {
            ID_SHUFFLE -> Action.TOGGLE_SHUFFLE
            ID_PREVIOUS -> Action.PREVIOUS
            ID_PLAY_PAUSE -> Action.TOGGLE_PLAY
            ID_NEXT -> Action.NEXT
            ID_REPEAT -> Action.CYCLE_REPEAT
            else -> return false
        }
        actionHandler(action)
        return true
    }

    fun dispose() {
        if (!DesktopPlatform.isWindows) return
        EventQueue.invokeLater {
            darkIcons?.values?.forEach { User32.INSTANCE.DestroyIcon(it) }
            lightIcons?.values?.forEach { User32.INSTANCE.DestroyIcon(it) }
            darkIcons = null
            lightIcons = null
            taskbarPtr?.let { releaseCom(it) }
            taskbarPtr = null
            buttonsAdded = false
        }
    }

    private fun applyInternal() {
        val hwnd = currentHwnd ?: return
        if (!User32.INSTANCE.IsWindowVisible(hwnd)) return
        val ptr = ensureTaskbarList() ?: return

        val icons = iconsForTheme()
        val state = currentState
        val struct = THUMBBUTTON()
        @Suppress("UNCHECKED_CAST")
        val buttons = struct.toArray(5) as Array<THUMBBUTTON>

        configureButton(
            buttons[0],
            id = ID_SHUFFLE,
            icon = if (state.shuffle) icons[Glyph.SHUFFLE_ON] else icons[Glyph.SHUFFLE_OFF],
            tooltip = if (state.shuffle) "Shuffle: On" else "Shuffle: Off",
            enabled = true,
        )
        configureButton(
            buttons[1],
            id = ID_PREVIOUS,
            icon = icons[Glyph.PREVIOUS],
            tooltip = "Previous",
            enabled = state.hasTrack,
        )
        configureButton(
            buttons[2],
            id = ID_PLAY_PAUSE,
            icon = if (state.playing) icons[Glyph.PAUSE] else icons[Glyph.PLAY],
            tooltip = if (state.playing) "Pause" else "Play",
            enabled = state.hasTrack,
        )
        configureButton(
            buttons[3],
            id = ID_NEXT,
            icon = icons[Glyph.NEXT],
            tooltip = "Next",
            enabled = state.hasNext,
        )
        configureButton(
            buttons[4],
            id = ID_REPEAT,
            icon = when (state.repeat) {
                DesktopRepeatMode.ONE -> icons[Glyph.REPEAT_ONE]
                DesktopRepeatMode.ALL -> icons[Glyph.REPEAT_ALL]
                DesktopRepeatMode.OFF -> icons[Glyph.REPEAT_OFF]
            },
            tooltip = when (state.repeat) {
                DesktopRepeatMode.ONE -> "Repeat: One"
                DesktopRepeatMode.ALL -> "Repeat: All"
                DesktopRepeatMode.OFF -> "Repeat: Off"
            },
            enabled = true,
        )

        val mem = buttons[0].pointer
        if (!buttonsAdded) {
            val hr = invokeVtable(ptr, 13, arrayOf(ptr, hwnd, 5, mem))
            if (hr == 0) {
                buttonsAdded = true
            }
        } else {
            val hr = invokeVtable(ptr, 14, arrayOf(ptr, hwnd, 5, mem))
            if (hr != 0) {
                // Explorer may have restarted; re-add buttons.
                val addHr = invokeVtable(ptr, 13, arrayOf(ptr, hwnd, 5, mem))
                if (addHr == 0) buttonsAdded = true
            }
        }
    }

    private fun configureButton(
        btn: THUMBBUTTON,
        id: Int,
        icon: HICON?,
        tooltip: String,
        enabled: Boolean,
    ) {
        btn.dwMask = THB_ICON or THB_TOOLTIP or THB_FLAGS
        btn.iId = id
        btn.iBitmap = 0
        btn.hIcon = icon
        val chars = tooltip.take(259).toCharArray()
        btn.szTip.fill('\u0000')
        chars.copyInto(btn.szTip)
        btn.dwFlags = if (enabled) THBF_ENABLED else THBF_DISABLED
        btn.write()
    }

    private fun ensureTaskbarList(): Pointer? {
        taskbarPtr?.let { return it }
        return runCatching {
            Ole32.INSTANCE.CoInitializeEx(Pointer.NULL, Ole32.COINIT_APARTMENTTHREADED)
            val ref = PointerByReference()
            val hr = Ole32.INSTANCE.CoCreateInstance(
                CLSID_TASKBAR_LIST,
                Pointer.NULL,
                1 /* CLSCTX_INPROC_SERVER */,
                IID_ITASKBAR_LIST3,
                ref,
            )
            if (hr.toInt() != 0) return null
            val ptr = ref.value ?: return null
            val initHr = invokeVtable(ptr, 3, arrayOf(ptr))
            if (initHr != 0) {
                releaseCom(ptr)
                return null
            }
            taskbarPtr = ptr
            ptr
        }.getOrNull()
    }

    private fun invokeVtable(comPtr: Pointer, index: Int, args: Array<Any>): Int {
        val vtable = comPtr.getPointer(0)
        val fnPtr = vtable.getPointer(index.toLong() * Native.POINTER_SIZE)
        val fn = Function.getFunction(fnPtr, Function.ALT_CONVENTION)
        val res = fn.invoke(HRESULT::class.java, args) as HRESULT
        return res.toInt()
    }

    private fun releaseCom(comPtr: Pointer) {
        val vtable = comPtr.getPointer(0)
        val fnPtr = vtable.getPointer(2L * Native.POINTER_SIZE) // IUnknown::Release
        val fn = Function.getFunction(fnPtr, Function.ALT_CONVENTION)
        fn.invoke(Int::class.java, arrayOf(comPtr))
    }

    private fun isSystemTaskbarDark(): Boolean = runCatching {
        val value = Advapi32Util.registryGetIntValue(
            WinReg.HKEY_CURRENT_USER,
            "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
            "SystemUsesLightTheme",
        )
        value == 0
    }.getOrDefault(true)

    private fun iconsForTheme(): Map<Glyph, HICON> {
        return if (isSystemTaskbarDark()) {
            darkIcons ?: buildIconSet(darkBackground = true).also { darkIcons = it }
        } else {
            lightIcons ?: buildIconSet(darkBackground = false).also { lightIcons = it }
        }
    }

    private fun buildIconSet(darkBackground: Boolean): Map<Glyph, HICON> {
        return Glyph.entries.associateWith { glyph ->
            createHIconFromSdf(glyph, darkBackground)
        }
    }

    private fun createHIconFromSdf(glyph: Glyph, darkBackground: Boolean): HICON {
        val (r, g, b) = when (glyph) {
            Glyph.SHUFFLE_ON, Glyph.REPEAT_ALL, Glyph.REPEAT_ONE -> Triple(0xFA, 0x58, 0x6A)
            else -> if (darkBackground) Triple(0xFF, 0xFF, 0xFF) else Triple(0x18, 0x18, 0x1B)
        }
        val baseAlpha = when (glyph) {
            Glyph.SHUFFLE_OFF, Glyph.REPEAT_OFF -> 0.56f
            else -> 0.96f
        }

        val pixels = IntArray(ICON_SIZE * ICON_SIZE)
        val aa = 0.72f
        for (y in 0 until ICON_SIZE) {
            val py = y + 0.5f
            for (x in 0 until ICON_SIZE) {
                val px = x + 0.5f
                val d = glyphSample(glyph, px, py)
                val cov = clamp01(0.5f - d / aa) * baseAlpha
                val a = (cov * 255f + 0.5f).toInt().coerceIn(0, 255)
                // Premultiplied BGRA packed as ARGB int for 32-bit DIB
                val pr = (r * a + 127) / 255
                val pg = (g * a + 127) / 255
                val pb = (b * a + 127) / 255
                pixels[y * ICON_SIZE + x] = (a shl 24) or (pr shl 16) or (pg shl 8) or pb
            }
        }

        val bmi = WinGDI.BITMAPINFO()
        bmi.bmiHeader.biSize = bmi.bmiHeader.size()
        bmi.bmiHeader.biWidth = ICON_SIZE
        bmi.bmiHeader.biHeight = -ICON_SIZE // top-down
        bmi.bmiHeader.biPlanes = 1
        bmi.bmiHeader.biBitCount = 32
        bmi.bmiHeader.biCompression = WinGDI.BI_RGB

        val hdc = User32.INSTANCE.GetDC(null)
        val ppvBits = PointerByReference()
        val colorBmp: HBITMAP = Gdi32Extra.INSTANCE.CreateDIBSection(hdc, bmi, 0, ppvBits, null, 0)
        User32.INSTANCE.ReleaseDC(null, hdc)
        ppvBits.value.write(0, pixels, 0, pixels.size)

        val maskBmp = Gdi32Extra.INSTANCE.CreateBitmap(ICON_SIZE, ICON_SIZE, 1, 1, null)
        val iconInfo = WinGDI.ICONINFO()
        iconInfo.fIcon = true
        iconInfo.hbmColor = colorBmp
        iconInfo.hbmMask = maskBmp
        val hIcon = User32IconExtra.INSTANCE.CreateIconIndirect(iconInfo)

        Gdi32Extra.INSTANCE.DeleteObject(colorBmp)
        Gdi32Extra.INSTANCE.DeleteObject(maskBmp)
        return hIcon
    }

    // ---- SDF Glyph Geometry (32x32, ported from BitChord-PC thumbar.ts) ----

    private fun clamp01(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

    private fun sdCircle(px: Float, py: Float, cx: Float, cy: Float, radius: Float): Float =
        hypot(px - cx, py - cy) - radius

    private fun sdSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val pax = px - ax
        val pay = py - ay
        val bax = bx - ax
        val bay = by - ay
        val denom = bax * bax + bay * bay
        val h = if (denom > 0f) clamp01((pax * bax + pay * bay) / denom) else 0f
        return hypot(pax - bax * h, pay - bay * h)
    }

    private fun sdRoundedBox(px: Float, py: Float, cx: Float, cy: Float, halfW: Float, halfH: Float, radius: Float): Float {
        val dx = abs(px - cx) - (halfW - radius)
        val dy = abs(py - cy) - (halfH - radius)
        return hypot(max(dx, 0f), max(dy, 0f)) + min(max(dx, dy), 0f) - radius
    }

    private fun sdTriangle(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        cx: Float,
        cy: Float,
    ): Float {
        val e0x = bx - ax; val e0y = by - ay
        val e1x = cx - bx; val e1y = cy - by
        val e2x = ax - cx; val e2y = ay - cy

        val v0x = px - ax; val v0y = py - ay
        val v1x = px - bx; val v1y = py - by
        val v2x = px - cx; val v2y = py - cy

        val t0 = clamp01((v0x * e0x + v0y * e0y) / (e0x * e0x + e0y * e0y))
        val t1 = clamp01((v1x * e1x + v1y * e1y) / (e1x * e1x + e1y * e1y))
        val t2 = clamp01((v2x * e2x + v2y * e2y) / (e2x * e2x + e2y * e2y))

        val pq0x = v0x - e0x * t0; val pq0y = v0y - e0y * t0
        val pq1x = v1x - e1x * t1; val pq1y = v1y - e1y * t1
        val pq2x = v2x - e2x * t2; val pq2y = v2y - e2y * t2

        val d2 = min(pq0x * pq0x + pq0y * pq0y, min(pq1x * pq1x + pq1y * pq1y, pq2x * pq2x + pq2y * pq2y))
        val s = sign(e0x * e2y - e0y * e2x)
        val inside = min(
            s * (v0x * e0y - v0y * e0x),
            min(s * (v1x * e1y - v1y * e1x), s * (v2x * e2y - v2y * e2x)),
        )
        return -sqrt(d2) * sign(inside)
    }

    private fun sdShuffleShape(px: Float, py: Float): Float {
        val stroke = 1.05f
        val pathA = min(
            sdSegment(px, py, 8.5f, 11.0f, 12.2f, 11.0f),
            min(sdSegment(px, py, 12.2f, 11.0f, 18.2f, 19.2f), sdSegment(px, py, 18.2f, 19.2f, 21.8f, 19.2f)),
        ) - stroke
        val pathB = min(
            sdSegment(px, py, 8.5f, 19.2f, 12.2f, 19.2f),
            min(sdSegment(px, py, 12.2f, 19.2f, 18.2f, 11.0f), sdSegment(px, py, 18.2f, 11.0f, 21.8f, 11.0f)),
        ) - stroke
        val headTop = sdTriangle(px, py, 20.2f, 8.4f, 24.4f, 11.0f, 20.2f, 13.6f) - 0.35f
        val headBottom = sdTriangle(px, py, 20.2f, 16.6f, 24.4f, 19.2f, 20.2f, 21.8f) - 0.35f
        return min(min(pathA, pathB), min(headTop, headBottom))
    }

    private fun sdRepeatLoop(px: Float, py: Float): Float {
        val stroke = 1.05f
        val topArm = min(
            sdSegment(px, py, 8.8f, 15.0f, 8.8f, 12.4f),
            min(sdSegment(px, py, 8.8f, 12.4f, 10.6f, 10.6f), sdSegment(px, py, 10.6f, 10.6f, 21.4f, 10.6f)),
        ) - stroke
        val bottomArm = min(
            sdSegment(px, py, 23.2f, 15.4f, 23.2f, 17.8f),
            min(sdSegment(px, py, 23.2f, 17.8f, 21.4f, 19.6f), sdSegment(px, py, 21.4f, 19.6f, 10.6f, 19.6f)),
        ) - stroke
        val headRight = sdTriangle(px, py, 19.6f, 8.0f, 23.8f, 10.6f, 19.6f, 13.2f) - 0.35f
        val headLeft = sdTriangle(px, py, 12.4f, 17.0f, 8.2f, 19.6f, 12.4f, 22.2f) - 0.35f
        return min(min(topArm, bottomArm), min(headRight, headLeft))
    }

    private fun sdRepeatOneDigit(px: Float, py: Float): Float {
        val stem = sdSegment(px, py, 16.2f, 13.1f, 16.2f, 17.2f) - 0.85f
        val serif = sdSegment(px, py, 14.8f, 14.1f, 16.2f, 13.1f) - 0.75f
        return min(stem, serif)
    }

    private fun glyphSample(glyph: Glyph, px: Float, py: Float): Float = when (glyph) {
        Glyph.PLAY -> sdTriangle(px, py, 10.5f, 6.8f, 24.2f, 16.0f, 10.5f, 25.2f) - 0.9f
        Glyph.PAUSE -> min(
            sdRoundedBox(px, py, 11.4f, 16.0f, 2.5f, 8.6f, 1.1f),
            sdRoundedBox(px, py, 20.6f, 16.0f, 2.5f, 8.6f, 1.1f),
        )
        Glyph.PREVIOUS -> min(
            sdRoundedBox(px, py, 9.0f, 16.0f, 1.45f, 7.6f, 0.7f),
            sdTriangle(px, py, 22.8f, 8.2f, 11.6f, 16.0f, 22.8f, 23.8f) - 0.7f,
        )
        Glyph.NEXT -> min(
            sdTriangle(px, py, 9.2f, 8.2f, 20.4f, 16.0f, 9.2f, 23.8f) - 0.7f,
            sdRoundedBox(px, py, 23.0f, 16.0f, 1.45f, 7.6f, 0.7f),
        )
        Glyph.SHUFFLE_OFF -> sdShuffleShape(px, py)
        Glyph.SHUFFLE_ON -> min(sdShuffleShape(px, py), sdCircle(px, py, 16.0f, 25.2f, 1.4f))
        Glyph.REPEAT_OFF -> sdRepeatLoop(px, py)
        Glyph.REPEAT_ALL -> min(sdRepeatLoop(px, py), sdCircle(px, py, 16.0f, 25.2f, 1.4f))
        Glyph.REPEAT_ONE -> min(
            min(sdRepeatLoop(px, py), sdRepeatOneDigit(px, py)),
            sdCircle(px, py, 16.0f, 25.2f, 1.4f),
        )
    }

    @Structure.FieldOrder("dwMask", "iId", "iBitmap", "hIcon", "szTip", "dwFlags")
    class THUMBBUTTON : Structure() {
        @JvmField var dwMask: Int = 0
        @JvmField var iId: Int = 0
        @JvmField var iBitmap: Int = 0
        @JvmField var hIcon: HICON? = null
        @JvmField var szTip: CharArray = CharArray(260)
        @JvmField var dwFlags: Int = 0
    }

    private interface Gdi32Extra : Library {
        fun CreateDIBSection(
            hdc: com.sun.jna.platform.win32.WinDef.HDC?,
            pbmi: WinGDI.BITMAPINFO,
            usage: Int,
            ppvBits: PointerByReference,
            hSection: Pointer?,
            offset: Int,
        ): HBITMAP

        fun CreateBitmap(nWidth: Int, nHeight: Int, nPlanes: Int, nBitCount: Int, lpBits: Pointer?): HBITMAP
        fun DeleteObject(ho: HBITMAP): Boolean

        companion object {
            val INSTANCE: Gdi32Extra = Native.load("gdi32", Gdi32Extra::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }

    private interface User32IconExtra : Library {
        fun CreateIconIndirect(piconinfo: WinGDI.ICONINFO): HICON

        companion object {
            val INSTANCE: User32IconExtra = Native.load("user32", User32IconExtra::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }
}
