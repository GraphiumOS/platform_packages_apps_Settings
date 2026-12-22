/*
 * Copyright (C) 2026 GraphiumOS
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.settings.graphium

import android.app.Activity
import android.app.WallpaperManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.util.LruCache
import android.util.Size
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.android.settings.R
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.min

/**
 * Graphium > Wallpaper & style > Lock screen / Home screen. From the top: Cancel and Apply, the
 * wallpapers as cards on a wide arc, the options of the chosen tab, and the tabs. Nothing is
 * changed until Apply.
 */
class WallpaperStyleActivity : Activity() {

    /** A wallpaper the cards can show: from Graphium, from the device, or the one in use. */
    private class Wall(
        val key: String,
        val label: String,
        val source: Int,
        val resName: String? = null,
        val uri: Uri? = null,
    )

    /** One choice in the strip under the cards. */
    private class Choice(val label: String, val value: Int, val typeface: Typeface? = null)

    private val isLock by lazy { intent.getStringExtra(EXTRA_TARGET) != TARGET_HOME }
    private val io = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Bitmap>(24) {}

    private val allWalls = ArrayList<Wall>()
    private var walls = ArrayList<Wall>()
    private var filter = SOURCE_ALL
    private var pendingWall: Wall? = null

    private var pendingFont = 0
    private var pendingCocoon = 0
    private var tab = TAB_WALLPAPER

    private lateinit var cards: RecyclerView
    private lateinit var panel: FrameLayout
    private lateinit var strip: RecyclerView
    private var stripChoices: List<Choice> = emptyList()
    private var stripSelected = 0
    private lateinit var tabs: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)

        pendingFont = Settings.Secure.getInt(contentResolver, FONT_KEY, 0)
        pendingCocoon = currentCocoon()
        collectWalls()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.setBackgroundColor(attr(android.R.attr.colorBackground))
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }

        // Top: Cancel at one corner, Apply at the other
        val top = FrameLayout(this)
        top.addView(
            pill(getString(R.string.wallpaper_style_cancel), false) { finish() },
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.START or Gravity.CENTER_VERTICAL)
                .apply { setMargins(dp(16), dp(8), 0, dp(8)) },
        )
        top.addView(
            text(
                getString(if (isLock) R.string.wallpaper_style_lock else R.string.wallpaper_style_home),
                18f,
            ),
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER),
        )
        top.addView(
            pill(getString(R.string.wallpaper_style_apply), true) { apply() },
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { setMargins(0, dp(8), dp(16), dp(8)) },
        )
        root.addView(top, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))

        // The cards take what is left
        cards = RecyclerView(this)
        cards.clipChildren = false
        cards.clipToPadding = false
        cards.overScrollMode = View.OVER_SCROLL_NEVER
        cards.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        cards.adapter = CardAdapter()
        LinearSnapHelper().attachToRecyclerView(cards)
        cards.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = arrange()

                override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        pendingWall = walls.getOrNull(centerPosition(cards))
                    }
                }
            }
        )
        cards.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
            if (r - l != oldR - oldL || b - t != oldB - oldT) {
                val pad = ((r - l) - itemWidth(r - l)) / 2
                cards.setPadding(pad, 0, pad, 0)
            }
            cards.post { arrange() }
        }
        val holder = FrameLayout(this)
        holder.clipChildren = false
        holder.addView(cards, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        root.addView(holder, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))

        // The options: buttons at both ends, the choices between them
        panel = FrameLayout(this)
        val ends = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        ends.gravity = Gravity.CENTER_VERTICAL
        ends.addView(arrow("‹", -1), LinearLayout.LayoutParams(dp(44), dp(44)))
        strip = RecyclerView(this)
        strip.clipChildren = false
        strip.clipToPadding = false
        strip.overScrollMode = View.OVER_SCROLL_NEVER
        strip.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        strip.adapter = StripAdapter()
        LinearSnapHelper().attachToRecyclerView(strip)
        strip.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = fade()

                override fun onScrollStateChanged(rv: RecyclerView, newState: Int) {
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        val at = centerPosition(strip)
                        if (at in stripChoices.indices && at != stripSelected) choose(at)
                    }
                }
            }
        )
        strip.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val pad = ((r - l) - dp(STRIP_ITEM)) / 2
            if (pad > 0) strip.setPadding(pad, 0, pad, 0)
            strip.post { fade() }
        }
        ends.addView(strip, LinearLayout.LayoutParams(0, dp(72), 1f))
        ends.addView(arrow("›", 1), LinearLayout.LayoutParams(dp(44), dp(44)))
        panel.addView(ends, FrameLayout.LayoutParams(MATCH_PARENT, dp(80), Gravity.CENTER))
        root.addView(
            panel,
            LinearLayout.LayoutParams(MATCH_PARENT, dp(88)).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) },
        )

        // The tabs
        tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabs.setPadding(dp(12), 0, dp(12), 0)
        val scroller = HorizontalScrollView(this)
        scroller.isHorizontalScrollBarEnabled = false
        scroller.addView(tabs)
        root.addView(
            scroller,
            LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, dp(4), 0, dp(12)) },
        )
        buildTabs()

        setContentView(root)
        showTab(TAB_WALLPAPER, animate = false)
        cards.post { scrollToCurrent() }
    }

    override fun onDestroy() {
        io.shutdownNow()
        super.onDestroy()
    }

    // ---- Wallpapers ----------------------------------------------------------------------

    private fun collectWalls() {
        allWalls.add(Wall("current", getString(R.string.wallpaper_style_current), SOURCE_CURRENT))
        try {
            val res = packageManager.getResourcesForApplication(GRAPHIUM_PACKAGE)
            val xml = res.getXml(res.getIdentifier("wallpapers", "xml", GRAPHIUM_PACKAGE))
            while (xml.next() != android.content.res.XmlResourceParser.END_DOCUMENT) {
                if (xml.eventType == android.content.res.XmlResourceParser.START_TAG &&
                    xml.name == "static-wallpaper"
                ) {
                    val id = xml.getAttributeValue(null, "id") ?: continue
                    allWalls.add(Wall("g:$id", id.removePrefix("wall_"), SOURCE_GRAPHIUM, resName = id))
                }
            }
        } catch (e: Exception) {
            // Without the Graphium wallpapers app the list simply has the other sources.
        }
        try {
            val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME)
            contentResolver
                .query(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${MediaStore.Images.Media.DATE_ADDED} DESC",
                )
                ?.use { c ->
                    var n = 0
                    while (c.moveToNext() && n < MAX_DEVICE) {
                        val uri =
                            ContentUris.withAppendedId(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                                c.getLong(0),
                            )
                        allWalls.add(Wall("d:${c.getLong(0)}", c.getString(1) ?: "", SOURCE_DEVICE, uri = uri))
                        n++
                    }
                }
        } catch (e: Exception) {
            // No access to the pictures: only Graphium's wallpapers are offered.
        }
        applyFilter(SOURCE_ALL)
    }

    private fun applyFilter(source: Int) {
        filter = source
        walls = ArrayList(allWalls.filter { it.source == SOURCE_CURRENT || source == SOURCE_ALL || it.source == source })
        pendingWall = walls.firstOrNull()
        if (::cards.isInitialized) {
            cards.adapter?.notifyDataSetChanged()
            cards.post { scrollToCurrent() }
        }
    }

    private fun scrollToCurrent() {
        cards.scrollToPosition(0)
        cards.post { arrange() }
    }

    private fun load(wall: Wall, width: Int, height: Int): Bitmap? =
        try {
            when (wall.source) {
                SOURCE_GRAPHIUM -> {
                    val res = packageManager.getResourcesForApplication(GRAPHIUM_PACKAGE)
                    val id = res.getIdentifier(wall.resName, "drawable", GRAPHIUM_PACKAGE)
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeResource(res, id, bounds)
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= width) sample *= 2
                    BitmapFactory.decodeResource(res, id, BitmapFactory.Options().apply { inSampleSize = sample })
                }
                SOURCE_DEVICE ->
                    try {
                        contentResolver.loadThumbnail(wall.uri!!, Size(width, height), null)
                    } catch (e: Exception) {
                        // A picture from the file browser may have no thumbnail: shrink it here.
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, wall.uri!!)) { d, info, _ ->
                            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            d.setTargetSampleSize((info.size.width / width).coerceAtLeast(1))
                        }
                    }
                else -> {
                    val manager = WallpaperManager.getInstance(this)
                    val flag = if (isLock) WallpaperManager.FLAG_LOCK else WallpaperManager.FLAG_SYSTEM
                    // The one this page changes: the lock screen's, or the home screen's.
                    val own =
                        try {
                            manager.getWallpaperFile(flag)?.use {
                                BitmapFactory.decodeFileDescriptor(it.fileDescriptor)
                            }
                        } catch (e: Exception) {
                            null
                        }
                    if (own != null) return own
                    val drawable = manager.getDrawable() ?: return null
                    val bitmap =
                        Bitmap.createBitmap(
                            drawable.intrinsicWidth.coerceAtLeast(1),
                            drawable.intrinsicHeight.coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888,
                        )
                    drawable.setBounds(0, 0, bitmap.width, bitmap.height)
                    drawable.draw(Canvas(bitmap))
                    bitmap
                }
            }
        } catch (e: Exception) {
            null
        }

    private fun full(wall: Wall): Bitmap? =
        when (wall.source) {
            SOURCE_DEVICE ->
                try {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, wall.uri!!)) { d, _, _ ->
                        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } catch (e: Exception) {
                    null
                }
            else -> load(wall, 2400, 4800)
        }

    // ---- The cards ------------------------------------------------------------------------

    private inner class CardAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = walls.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val item = FrameLayout(parent.context)
            item.clipChildren = false
            // The card: the wallpaper, with a small copy of the screen drawn over it
            val frame = FrameLayout(parent.context)
            val card = ImageView(parent.context)
            card.scaleType = ImageView.ScaleType.CENTER_CROP
            card.setBackgroundColor(Color.DKGRAY)
            frame.addView(card, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            frame.addView(Preview(parent.context), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            frame.clipToOutline = true
            frame.outlineProvider =
                object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, dp(28).toFloat())
                        // No shadow, so that the cards behind do not darken
                        outline.alpha = 0f
                    }
                }
            item.addView(frame, FrameLayout.LayoutParams(0, 0, Gravity.CENTER))
            item.layoutParams = RecyclerView.LayoutParams(itemWidth(parent.width), MATCH_PARENT)
            return object : RecyclerView.ViewHolder(item) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val item = holder.itemView as FrameLayout
            val frame = item.getChildAt(0) as FrameLayout
            val card = frame.getChildAt(0) as ImageView
            (frame.getChildAt(1) as Preview).update()
            val wall = walls[position]
            val width = (cards.width * CARD_WIDTH).toInt()
            val height = (cards.height * CARD_HEIGHT).toInt()
            frame.layoutParams = FrameLayout.LayoutParams(width, height, Gravity.CENTER)
            item.layoutParams = RecyclerView.LayoutParams(itemWidth(cards.width), MATCH_PARENT)
            card.tag = wall.key
            val cached = cache.get(wall.key)
            if (cached != null) {
                card.setImageBitmap(cached)
                return
            }
            card.setImageDrawable(null)
            io.execute {
                val bitmap = load(wall, width, height) ?: return@execute
                cache.put(wall.key, bitmap)
                runOnUiThread { if (card.tag == wall.key) card.setImageBitmap(bitmap) }
            }
        }
    }

    /** A card and the margin after it, which is how far apart the cards sit. */
    private fun itemWidth(total: Int) = (total * CARD_WIDTH).toInt() + dp(CARD_MARGIN)

    /** The cards sit in a straight row with a margin between; the front one is a little bigger. */
    private fun arrange() {
        val middle = cards.width / 2f
        for (i in 0 until cards.childCount) {
            val child = cards.getChildAt(i)
            val x = (child.left + child.right) / 2f - middle
            val distance = abs(x) / itemWidth(cards.width)
            val scale = 1f - SIDE_SHRINK * min(distance, 1f)
            val card = (child as FrameLayout).getChildAt(0)
            card.pivotX = card.width / 2f
            card.pivotY = card.height / 2f
            card.scaleX = scale
            card.scaleY = scale
        }
    }

    private fun centerPosition(rv: RecyclerView): Int {
        val middle = rv.width / 2f
        var best = RecyclerView.NO_POSITION
        var bestDistance = Float.MAX_VALUE
        for (i in 0 until rv.childCount) {
            val child = rv.getChildAt(i)
            val d = abs((child.left + child.right) / 2f - middle)
            if (d < bestDistance) {
                bestDistance = d
                best = rv.getChildAdapterPosition(child)
            }
        }
        return best
    }

    // ---- The strip and the tabs -----------------------------------------------------------

    private inner class StripAdapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        override fun getItemCount() = stripChoices.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val label = text("", 20f)
            label.gravity = Gravity.CENTER
            label.layoutParams = RecyclerView.LayoutParams(dp(STRIP_ITEM), MATCH_PARENT)
            return object : RecyclerView.ViewHolder(label) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val label = holder.itemView as TextView
            val choice = stripChoices[position]
            label.text = choice.label
            label.typeface = choice.typeface ?: Typeface.DEFAULT
            // On the tabs that only lead to another page, the one item opens it.
            label.setOnClickListener {
                if (tab == TAB_SHORTCUTS || tab == TAB_HOME) openMore()
                else strip.smoothScrollToPosition(position)
            }
        }
    }

    /** The one in the middle is full; the further away, the fainter and smaller. */
    private fun fade() {
        val middle = strip.width / 2f
        for (i in 0 until strip.childCount) {
            val child = strip.getChildAt(i)
            val d = abs((child.left + child.right) / 2f - middle) / dp(STRIP_ITEM)
            child.alpha = (1f - 0.4f * d).coerceIn(0.1f, 1f)
            val s = (1f - 0.18f * d).coerceIn(0.5f, 1f)
            child.scaleX = s
            child.scaleY = s
        }
    }

    private fun choose(position: Int) {
        stripSelected = position
        val value = stripChoices[position].value
        when (tab) {
            TAB_WALLPAPER ->
                if (value == SOURCE_BROWSE) {
                    browse()
                    // The strip goes back to the source that was in use.
                    stripSelected = filter
                    strip.smoothScrollToPosition(filter)
                } else {
                    applyFilter(value)
                }
            TAB_CLOCK -> {
                pendingFont = value
                refreshPreviews()
            }
            TAB_COCOON -> {
                pendingCocoon = value
                refreshPreviews()
            }
        }
    }

    private fun arrow(label: String, step: Int): View =
        text(label, 28f).apply {
            gravity = Gravity.CENTER
            setOnClickListener {
                val at = (centerPosition(strip) + step).coerceIn(0, (stripChoices.size - 1).coerceAtLeast(0))
                strip.smoothScrollToPosition(at)
            }
        }

    private fun buildTabs() {
        tabs.removeAllViews()
        val names = tabNames()
        names.forEach { (id, name) ->
            tabs.addView(
                pill(name, id == tab) { showTab(id, animate = true) },
                LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(dp(4), 0, dp(4), 0) },
            )
        }
    }

    private fun tabNames(): List<Pair<Int, String>> =
        if (isLock) {
            listOf(
                TAB_WALLPAPER to getString(R.string.wallpaper_style_tab_wallpaper),
                TAB_CLOCK to getString(R.string.wallpaper_style_tab_clock),
                TAB_SHORTCUTS to getString(R.string.wallpaper_style_tab_shortcuts),
                TAB_COCOON to getString(R.string.wallpaper_style_tab_cocoon),
            )
        } else {
            listOf(
                TAB_WALLPAPER to getString(R.string.wallpaper_style_tab_wallpaper),
                TAB_HOME to getString(R.string.wallpaper_style_tab_launcher),
            )
        }

    private fun showTab(id: Int, animate: Boolean) {
        tab = id
        buildTabs()
        stripChoices =
            when (id) {
                TAB_CLOCK -> FONTS.mapIndexed { i, (name, family) ->
                        Choice(name, i, family?.let { Typeface.create(it, Typeface.NORMAL) })
                    }
                TAB_COCOON -> listOf(
                        Choice(getString(R.string.wallpaper_style_cocoon_off), 0),
                        Choice(getString(R.string.wallpaper_style_cocoon_water), 1),
                        Choice(getString(R.string.wallpaper_style_cocoon_simple), 2),
                        Choice(getString(R.string.wallpaper_style_cocoon_still), 3),
                    )
                TAB_SHORTCUTS, TAB_HOME -> listOf(Choice(getString(R.string.wallpaper_style_open_more), 0))
                else -> listOf(
                        Choice(getString(R.string.wallpaper_style_all), SOURCE_ALL),
                        Choice(getString(R.string.wallpaper_style_graphium), SOURCE_GRAPHIUM),
                        Choice(getString(R.string.wallpaper_style_device), SOURCE_DEVICE),
                        Choice(getString(R.string.wallpaper_style_browse), SOURCE_BROWSE),
                    )
            }
        stripSelected =
            when (id) {
                TAB_CLOCK -> pendingFont
                TAB_COCOON -> pendingCocoon
                TAB_WALLPAPER -> filter
                else -> 0
            }.coerceIn(0, stripChoices.size - 1)
        strip.adapter?.notifyDataSetChanged()
        strip.post {
            strip.scrollToPosition(stripSelected)
            strip.post { fade() }
        }
        if (animate) {
            // The options come up from the bottom, and the cards settle a little shorter
            panel.alpha = 0f
            panel.translationY = dp(60).toFloat()
            panel.animate().alpha(1f).translationY(0f).setDuration(260).start()
            cards.animate().scaleY(0.96f).scaleX(0.98f).setDuration(130).withEndAction {
                cards.animate().scaleY(1f).scaleX(1f).setDuration(200).start()
            }.start()
        }
    }

    /** Opens the device's file browser to pick any picture as the wallpaper. */
    private fun browse() {
        startActivityForResult(
            Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*"),
            REQUEST_BROWSE,
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != REQUEST_BROWSE || resultCode != RESULT_OK || uri == null) return
        val wall = Wall("b:$uri", getString(R.string.wallpaper_style_picked), SOURCE_DEVICE, uri = uri)
        // The picked picture comes right after the current wallpaper, and is the chosen one.
        allWalls.add(1, wall)
        walls.add(1, wall)
        pendingWall = wall
        cards.adapter?.notifyDataSetChanged()
        cards.post {
            cards.smoothScrollToPosition(1)
            cards.post { arrange() }
        }
    }

    private fun refreshPreviews() {
        for (i in 0 until cards.childCount) {
            val frame = (cards.getChildAt(i) as? FrameLayout)?.getChildAt(0) as? FrameLayout
            (frame?.getChildAt(1) as? Preview)?.update()
        }
    }

    /**
     * What the screen looks like with the chosen options, drawn small over the wallpaper: the
     * lock screen's clock in the chosen font, the date, the shortcuts and Cocoon, or the home
     * screen's icons and dock.
     */
    private inner class Preview(context: Context) : View(context) {
        private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        private var typeface: Typeface = Typeface.DEFAULT
        private var cocoon = false
        private var scale = 1f

        fun update() {
            typeface = FONTS.getOrNull(pendingFont)?.second?.let { Typeface.create(it, Typeface.NORMAL) }
                ?: Typeface.DEFAULT
            cocoon = pendingCocoon != 0
            scale = Settings.Secure.getInt(contentResolver, CLOCK_SIZE_KEY, 100).coerceIn(70, 130) / 100f
            invalidate()
        }

        private fun fill(argb: Int) {
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = argb
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            if (isLock) drawLock(canvas, w, h) else drawHome(canvas, w, h)
        }

        private fun drawLock(canvas: Canvas, w: Float, h: Float) {
            val now = java.util.Calendar.getInstance()
            val hour = String.format("%02d", now.get(java.util.Calendar.HOUR_OF_DAY))
            val minute = String.format("%02d", now.get(java.util.Calendar.MINUTE))
            // The clock, in the chosen font and size
            paint.typeface = typeface
            paint.textAlign = android.graphics.Paint.Align.CENTER
            paint.textSize = h * 0.2f * scale
            fill(Color.WHITE)
            canvas.drawText(hour, w / 2, h * 0.24f, paint)
            canvas.drawText(minute, w / 2, h * 0.24f + paint.textSize * 0.95f, paint)
            // The date chip
            val dateY = h * 0.24f + paint.textSize * 0.95f + h * 0.05f
            fill(Color.argb(60, 255, 255, 255))
            val chip = android.graphics.RectF(w * 0.25f, dateY, w * 0.75f, dateY + h * 0.055f)
            canvas.drawRoundRect(chip, h, h, paint)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = h * 0.03f
            fill(Color.WHITE)
            val date = java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault()).format(now.time)
            canvas.drawText(date, w / 2, dateY + h * 0.038f, paint)
            // The shortcuts and Cocoon along the bottom
            val r = w * 0.07f
            val cy = h * 0.93f
            fill(Color.argb(190, 0, 20, 40))
            canvas.drawCircle(w * 0.12f, cy, r, paint)
            canvas.drawCircle(w * 0.88f, cy, r, paint)
            if (cocoon) {
                val pill = android.graphics.RectF(w * 0.26f, cy - r, w * 0.74f, cy + r)
                canvas.drawRoundRect(pill, r, r, paint)
                fill(Color.WHITE)
                paint.textSize = h * 0.028f
                canvas.drawText("Timer 04:30", w / 2, cy + h * 0.01f, paint)
            }
        }

        private fun drawHome(canvas: Canvas, w: Float, h: Float) {
            val icon = w * 0.15f
            val gapX = (w - icon * 4) / 5f
            fill(Color.argb(110, 255, 255, 255))
            for (row in 0 until 5) {
                for (col in 0 until 4) {
                    val x = gapX + col * (icon + gapX)
                    val y = h * 0.10f + row * (icon + h * 0.045f)
                    canvas.drawRoundRect(x, y, x + icon, y + icon, icon * 0.3f, icon * 0.3f, paint)
                }
            }
            // The dock
            fill(Color.argb(90, 255, 255, 255))
            canvas.drawRoundRect(w * 0.06f, h * 0.84f, w * 0.94f, h * 0.84f + icon * 1.3f, icon * 0.6f, icon * 0.6f, paint)
            fill(Color.argb(150, 255, 255, 255))
            for (col in 0 until 4) {
                val x = gapX + col * (icon + gapX)
                canvas.drawRoundRect(x, h * 0.84f + icon * 0.15f, x + icon, h * 0.84f + icon * 1.15f, icon * 0.3f, icon * 0.3f, paint)
            }
        }
    }

    private fun openMore() {
        if (tab == TAB_HOME) {
            val home = packageManager
                .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName
            startActivity(Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(home))
        } else {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .setClassName(packageName, "com.android.settings.SubSettings")
                    .putExtra(":settings:show_fragment", GraphiumLockScreenSettingsFragment::class.java.name)
            )
        }
    }

    // ---- Apply -----------------------------------------------------------------------------

    private fun currentCocoon(): Int {
        val on = Settings.Secure.getInt(contentResolver, COCOON_ENABLED, 1) == 1
        if (!on) return 0
        return when (Settings.Secure.getInt(contentResolver, COCOON_ANIMATION, 0)) {
            1 -> 2
            2 -> 3
            else -> 1
        }
    }

    private fun apply() {
        val wall = pendingWall
        val flag = if (isLock) WallpaperManager.FLAG_LOCK else WallpaperManager.FLAG_SYSTEM
        io.execute {
            var failed = false
            if (wall != null && wall.source != SOURCE_CURRENT) {
                val bitmap = full(wall)
                if (bitmap == null) failed = true
                else
                    try {
                        WallpaperManager.getInstance(this).setBitmap(bitmap, null, true, flag)
                    } catch (e: Exception) {
                        failed = true
                    }
            }
            runOnUiThread {
                if (isLock) {
                    Settings.Secure.putInt(contentResolver, FONT_KEY, pendingFont)
                    Settings.Secure.putInt(contentResolver, COCOON_ENABLED, if (pendingCocoon == 0) 0 else 1)
                    if (pendingCocoon != 0) {
                        Settings.Secure.putInt(
                            contentResolver,
                            COCOON_ANIMATION,
                            when (pendingCocoon) {
                                2 -> 1
                                3 -> 2
                                else -> 0
                            },
                        )
                    }
                }
                if (failed) {
                    Toast.makeText(this, R.string.wallpaper_style_failed, Toast.LENGTH_SHORT).show()
                }
                finish()
            }
        }
    }

    // ---- Small helpers ----------------------------------------------------------------------

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun attr(id: Int): Int {
        val v = TypedValue()
        theme.resolveAttribute(id, v, true)
        return v.data
    }

    private fun text(value: String, size: Float) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(attr(android.R.attr.textColorPrimary))
        }

    private fun pill(label: String, filled: Boolean, onClick: () -> Unit): TextView =
        text(label, 15f).apply {
            setPadding(dp(18), dp(10), dp(18), dp(10))
            gravity = Gravity.CENTER
            val accent = attr(android.R.attr.colorAccent)
            background =
                GradientDrawable().apply {
                    cornerRadius = dp(24).toFloat()
                    setColor(if (filled) accent else Color.argb(32, 128, 128, 128))
                }
            if (filled) setTextColor(attr(android.R.attr.textColorPrimaryInverse))
            setOnClickListener { onClick() }
        }

    companion object {
        const val EXTRA_TARGET = "target"
        const val TARGET_LOCK = "lock"
        const val TARGET_HOME = "home"

        private const val GRAPHIUM_PACKAGE = "com.graphium.wallpapers"
        private const val FONT_KEY = "lockscreen_clock_font"
        private const val COCOON_ENABLED = "cocoon_lockscreen_enabled"
        private const val COCOON_ANIMATION = "cocoon_animation"
        private const val CLOCK_SIZE_KEY = "lockscreen_clock_size"

        private const val SOURCE_ALL = 0
        private const val SOURCE_GRAPHIUM = 1
        private const val SOURCE_DEVICE = 2
        private const val SOURCE_CURRENT = 3
        private const val SOURCE_BROWSE = 4
        private const val REQUEST_BROWSE = 1
        private const val MAX_DEVICE = 60

        private const val TAB_WALLPAPER = 0
        private const val TAB_CLOCK = 1
        private const val TAB_SHORTCUTS = 2
        private const val TAB_COCOON = 3
        private const val TAB_HOME = 4

        /** The width of a card, of the screen's, and the margin between cards, in dp. */
        private const val CARD_WIDTH = 0.62f
        private const val CARD_MARGIN = 16
        private const val CARD_HEIGHT = 0.96f
        /** How much smaller a card beside the front one is. */
        private const val SIDE_SHRINK = 0.1f
        private const val STRIP_ITEM = 124

        /** The lock screen clock fonts, in the order of the setting. */
        private val FONTS =
            listOf(
                "Default" to null,
                "Sans" to "sans-serif",
                "Serif" to "serif",
                "Condensed" to "sans-serif-condensed",
                "Mono" to "monospace",
                "Flex" to "roboto-flex",
                "Casual" to "casual",
                "Cursive" to "cursive",
                "Thin" to "sans-serif-thin",
                "Black" to "sans-serif-black",
                "Light" to "sans-serif-condensed-light",
                "Caps" to "sans-serif-smallcaps",
                "Serif mono" to "serif-monospace",
            )
    }
}
