package com.forge.game

import android.app.Activity
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val rarities = listOf("common", "rare", "epic", "legendary", "unique")
    private val rarityNames = listOf("Обычный", "Редкий", "Эпический", "Легендарный", "Уникальный")

    private lateinit var contentRoot: LinearLayout
    private lateinit var balanceText: TextView
    private lateinit var overlay: FrameLayout
    private lateinit var modalCard: LinearLayout
    private lateinit var toastText: TextView

    private var skins = listOf<Skin>()
    private var skinMap = mapOf<String, Skin>()
    private var cases = listOf<CaseDef>()
    private var customCases = mutableListOf<CaseDef>()
    private var inventory = mutableListOf<InvItem>()
    private var balance = 3000
    private var opened = 0
    private var upgrades = 0
    private var wins = 0
    private var sold = 0
    private var earned = 0
    private var spent = 0
    private var soundOn = true
    private var autoSellDupes = false
    private var lastDaily = 0L
    private var logLines = mutableListOf<String>()

    private var tab = "cases"
    private var invRarity = "all"
    private var invSortDesc = true
    private var caseSearch = ""
    private var caseSortCheap = true
    private var upSourceUid = ""
    private var upTargetId = ""
    private var upChance = 75
    private var upCustom = false
    private var upMult = 1
    private var modalToken = 0
    private var wheel: WheelView? = null
    private var wsName = ""
    private var wsPrice = "300"
    private var wsDesc = ""
    private var wsEditing = ""
    private var wsPool = mutableSetOf<String>()
    private var wsWeights = linkedMapOf<String, Float>()
    private var wsJson = ""

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<String, Int>()

    private var startBalance = 3000
    private var caseCost = 1500
    private var dailyBonus = 500
    private var sellRate = 0.65f
    private var edge = 0.12f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        loadData()
        loadState()
        initSound()

        val root = vertical()
        root.setBackgroundColor(Palette.BG)
        root.setPadding(dp(12f), dp(12f), dp(12f), dp(12f))
        setContentView(root)

        val head = horizontal()
        val brand = text("FORGE", 21f, Palette.ACCENT)
        brand.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        head.addView(brand)
        balanceText = text("", 14f, Palette.TEXT)
        balanceText.gravity = Gravity.END
        head.addView(balanceText)
        head.addView(button("♪") { toggleSound() })
        head.addView(button("+") { daily() })
        head.addView(button("⚙") { settingsModal() })
        root.addView(head, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Palette.BG)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        contentRoot = vertical()
        scroll.addView(contentRoot, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val nav = horizontal()
        val tabs = listOf("upgrade" to "▲\nАпгрейд", "cases" to "▤\nМагазин", "workshop" to "◫\nРежимы", "inventory" to "▣\nИнвентарь", "profile" to "☻\nПрофиль")
        for ((id, label) in tabs) {
            val b = button(label) { showTab(id) }
            b.layoutParams = LinearLayout.LayoutParams(0, dp(54f), 1f)
            nav.addView(b)
        }
        root.addView(nav, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58f)))

        overlay = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#d9000000")); visibility = View.GONE }
        addContentView(overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        modalCard = vertical().apply { setBackgroundColor(Palette.SURFACE); setPadding(dp(16f), dp(16f), dp(16f), dp(16f)) }
        overlay.addView(modalCard, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER).apply {
            leftMargin = dp(14f); rightMargin = dp(14f)
        })
        overlay.setOnClickListener { closeModal() }

        toastText = text("", 13f, Palette.ACCENT)
        toastText.setBackgroundColor(Palette.SURFACE2)
        toastText.setPadding(dp(12f), dp(8f), dp(12f), dp(8f))
        toastText.visibility = View.GONE
        addContentView(toastText, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(70f) })

        showTab("cases")
    }

    // ---------------------------------------------------------------- data

    private fun asset(name: String): String = assets.open(name).bufferedReader().use { it.readText() }

    private fun loadData() {
        val cfg = JSONObject(asset("config.json"))
        startBalance = cfg.optInt("starting_balance", 3000)
        caseCost = cfg.optInt("case_create_cost", 1500)
        dailyBonus = cfg.optInt("daily_bonus", 500)
        sellRate = cfg.optDouble("sell_rate", 0.65).toFloat()
        edge = cfg.optDouble("house_edge", 0.12).toFloat()
        val skinArr = JSONArray(asset("skins.json"))
        val parsedSkins = mutableListOf<Skin>()
        for (i in 0 until skinArr.length()) {
            val o = skinArr.getJSONObject(i)
            parsedSkins.add(Skin(
                id = o.optString("id"), name = o.optString("name"), weapon = o.optString("weapon", "rifle"),
                rarity = o.optString("rarity", "common"), series = o.optString("series"),
                value = o.optInt("value", 1), hue = o.optInt("hue", 200),
                sat = o.optInt("sat", 40), light = o.optInt("light", 46)
            ))
        }
        skins = parsedSkins
        skinMap = skins.associateBy { it.id }

        val override = java.io.File(filesDir, "dataset.json")
        val caseText = if (override.exists()) {
            val root = JSONObject(override.readText())
            readCases(root.optJSONArray("cases") ?: JSONArray())
        } else asset("cases.json")
        cases = parseCases(caseText)
        if (override.exists()) {
            val arr = JSONArray(JSONObject(override.readText()).optJSONArray("skins").toString())
            val parsed = mutableListOf<Skin>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                parsed.add(Skin(o.optString("id"), o.optString("name"), o.optString("weapon", "rifle"),
                    o.optString("rarity", "common"), o.optString("series"), o.optInt("value", 1),
                    o.optInt("hue", 200), o.optInt("sat", 40), o.optInt("light", 46)))
            }
            if (parsed.isNotEmpty()) { skins = parsed; skinMap = skins.associateBy { it.id } }
        }
    }

    private fun readCases(arr: JSONArray): String = arr.toString()

    private fun parseCases(json: String): List<CaseDef> {
        val arr = JSONArray(json)
        val out = mutableListOf<CaseDef>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val box = CaseDef(
                id = o.optString("id"), name = o.optString("name"), desc = o.optString("desc"),
                price = o.optInt("price", 300), hue = o.optInt("hue", 180)
            )
            val w = o.optJSONObject("weights")
            if (w != null) for (k in w.keys()) box.weights[k] = w.optDouble(k, 0.0).toFloat()
            val pool = o.optJSONArray("pool")
            if (pool != null) for (j in 0 until pool.length()) {
                val id = pool.optString(j)
                if (skinMap.containsKey(id)) box.pool.add(id)
            }
            if (box.pool.isNotEmpty()) out.add(box)
        }
        return out
    }

    private fun loadState() {
        val prefs = getSharedPreferences("forge", MODE_PRIVATE)
        val raw = prefs.getString("save", null) ?: return
        try {
            val o = JSONObject(raw)
            balance = o.optInt("balance", startBalance)
            val inv = o.optJSONArray("inventory") ?: JSONArray()
            inventory = mutableListOf()
            for (i in 0 until inv.length()) {
                val it = inv.getJSONObject(i)
                inventory.add(InvItem(it.optString("uid"), it.optString("skinId")))
            }
            val st = o.optJSONObject("stats") ?: JSONObject()
            opened = st.optInt("opened"); upgrades = st.optInt("upgrades"); wins = st.optInt("wins")
            sold = st.optInt("sold"); earned = st.optInt("earned"); spent = st.optInt("spent")
            val set = o.optJSONObject("settings") ?: JSONObject()
            soundOn = set.optBoolean("sound", true); autoSellDupes = set.optBoolean("autoSellDupes", false)
            lastDaily = o.optLong("lastDaily", 0)
            val logs = o.optJSONArray("log") ?: JSONArray()
            logLines = mutableListOf()
            for (i in 0 until logs.length()) logLines.add(logs.optString(i))
            val customs = o.optJSONArray("customCases") ?: JSONArray()
            customCases = mutableListOf()
            for (i in 0 until customs.length()) {
                val c = customs.getJSONObject(i)
                val box = CaseDef(c.optString("id"), c.optString("name"), c.optString("desc"),
                    c.optInt("price", 300), c.optInt("hue", 180), custom = true)
                val w = c.optJSONObject("weights")
                if (w != null) for (k in w.keys()) box.weights[k] = w.optDouble(k, 0.0).toFloat()
                val pool = c.optJSONArray("pool")
                if (pool != null) for (j in 0 until pool.length()) box.pool.add(pool.optString(j))
                customCases.add(box)
            }
        } catch (e: Exception) {
            balance = startBalance
        }
    }

    private fun saveState() {
        try {
            val o = JSONObject()
            o.put("balance", balance)
            val inv = JSONArray()
            for (it in inventory) inv.put(JSONObject().put("uid", it.uid).put("skinId", it.skinId))
            o.put("inventory", inv)
            val st = JSONObject()
            st.put("opened", opened); st.put("upgrades", upgrades); st.put("wins", wins)
            st.put("sold", sold); st.put("earned", earned); st.put("spent", spent)
            o.put("stats", st)
            val set = JSONObject()
            set.put("sound", soundOn); set.put("autoSellDupes", autoSellDupes)
            o.put("settings", set)
            o.put("lastDaily", lastDaily)
            val logs = JSONArray()
            for (l in logLines) logs.put(l)
            o.put("log", logs)
            val customs = JSONArray()
            for (c in customCases) {
                val b = JSONObject()
                b.put("id", c.id); b.put("name", c.name); b.put("desc", c.desc)
                b.put("price", c.price); b.put("hue", c.hue)
                val w = JSONObject()
                for ((k, v) in c.weights) w.put(k, v.toDouble())
                b.put("weights", w)
                val p = JSONArray()
                for (id in c.pool) p.put(id)
                b.put("pool", p)
                customs.put(b)
            }
            o.put("customCases", customs)
            getSharedPreferences("forge", MODE_PRIVATE).edit().putString("save", o.toString()).apply()
        } catch (e: Exception) {}
    }

    private fun initSound() {
        soundPool = SoundPool.Builder().setMaxStreams(4).build()
        for (name in listOf("click", "toggle", "case_open", "win", "lose", "reward", "daily")) {
            val id = resources.getIdentifier(name, "raw", packageName)
            if (id != 0) soundIds[name] = soundPool!!.load(this, id, 1)
        }
    }

    private fun play(name: String) {
        if (!soundOn) return
        val id = soundIds[name] ?: return
        soundPool?.play(id, 0.6f, 0.6f, 1, 0, 1f)
    }

    // ---------------------------------------------------------------- helpers

    private fun dp(v: Float): Int = dp(this, v)

    private fun text(s: String, size: Float = 14f, color: Int = Palette.TEXT): TextView = TextView(this).apply {
        this.text = s
        this.textSize = size
        setTextColor(color)
        setPadding(0, dp(4f), 0, dp(4f))
    }

    private fun button(s: String, click: () -> Unit): Button = Button(this).apply {
        text = s
        setTextColor(Palette.TEXT)
        setBackgroundColor(Palette.SURFACE2)
        setPadding(dp(10f), dp(6f), dp(10f), dp(6f))
        setOnClickListener { click() }
    }

    private fun vertical(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun horizontal(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    private fun clearContent() { contentRoot.removeAllViews() }

    private fun fmt(v: Int): String {
        val s = kotlin.math.abs(v).toString()
        var out = ""
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) out = " $out"
            out = s[i] + out
        }
        return (if (v < 0) "-" else "") + out
    }

    private fun toast(s: String) {
        toastText.text = s
        toastText.visibility = View.VISIBLE
        handler.removeCallbacksAndMessages("toast")
        handler.postDelayed({ toastText.visibility = View.GONE }, 2600L)
    }

    private fun refreshHeader() {
        balanceText.text = "Баланс: ${fmt(balance)} ₽"
    }

    private fun showTab(id: String) {
        if (id == "profile") { settingsModal(); return }
        tab = id
        closeModal()
        render()
    }

    private fun render() {
        clearContent()
        when (tab) {
            "cases" -> renderCases()
            "upgrade" -> renderUpgrade()
            "inventory" -> renderInventory()
            else -> renderWorkshop()
        }
        refreshHeader()
    }

    private fun openModal(build: LinearLayout.() -> Unit) {
        modalToken++
        modalCard.removeAllViews()
        build(modalCard)
        overlay.visibility = View.VISIBLE
    }

    private fun closeModal() {
        modalToken++
        overlay.visibility = View.GONE
    }

    private fun modalTitle(title: String, subtitle: String = "") {
        modalCard.addView(text(title, 20f, Palette.TEXT))
        if (subtitle.isNotEmpty()) modalCard.addView(text(subtitle, 12f, Palette.MUTED))
    }

    // ---------------------------------------------------------------- economy

    private fun skin(id: String): Skin? = skinMap[id]

    private fun box(id: String): CaseDef? = cases.firstOrNull { it.id == id } ?: customCases.firstOrNull { it.id == id }

    private fun allCases(): List<CaseDef> = cases + customCases

    private fun countSkin(id: String): Int = inventory.count { it.skinId == id }

    private fun inventoryValue(): Int = inventory.mapNotNull { skin(it.skinId) }.sumOf { it.value }

    private fun addItem(id: String) {
        val sk = skin(id) ?: return
        if (autoSellDupes && countSkin(id) > 0) {
            val gain = (sk.value * sellRate).roundToInt()
            balance += gain; earned += gain; sold++
            toast("Дубликат · +${fmt(gain)} ₽")
            return
        }
        inventory.add(InvItem("i${System.currentTimeMillis()}${kotlin.random.Random.nextInt(100000)}", id))
    }

    private fun log(s: String) {
        logLines.add(s)
        if (logLines.size > 40) logLines.removeAt(0)
    }

    private fun weightedRarity(box: CaseDef): String {
        val total = rarities.sumOf { max(0f, box.weight(it)).toDouble() }.toFloat()
        if (total <= 0f) return rarities[0]
        var roll = kotlin.random.Random.nextFloat() * total
        for (r in rarities) {
            roll -= max(0f, box.weight(r))
            if (roll <= 0f) return r
        }
        return rarities.last()
    }

    private fun pickSkin(box: CaseDef): Skin? {
        val wanted = weightedRarity(box)
        var candidates = box.pool.mapNotNull { skin(it) }.filter { it.rarity == wanted }
        if (candidates.isEmpty()) {
            val target = rarities.indexOf(wanted)
            candidates = box.pool.mapNotNull { skin(it) }.filter { kotlin.math.abs(rarities.indexOf(it.rarity) - target) <= 1 }
        }
        if (candidates.isEmpty()) candidates = skins
        return candidates.randomOrNull()
    }

    private fun openCase(id: String): Pair<Skin?, CaseDef?> {
        val b = box(id) ?: return null to null
        if (balance < b.price) { toast("Не хватает монет"); return null to null }
        val sk = pickSkin(b) ?: return null to null
        balance -= b.price; spent += b.price
        addItem(sk.id)
        opened++
        log("Кейс «${b.name}»: ${sk.name}")
        saveState(); refreshHeader()
        return sk to b
    }

    private fun topup(source: Skin, target: Skin, chance: Int, mult: Int): Int {
        val needed = chance / 100f * target.value / (1f - edge)
        return max(0, kotlin.math.ceil(needed - source.value * mult).toInt())
    }

    private fun doUpgrade(uid: String, targetId: String, chance: Int, mult: Int): Boolean {
        val item = inventory.firstOrNull { it.uid == uid } ?: return false
        val source = skin(item.skinId) ?: return false
        val target = skin(targetId) ?: return false
        if (countSkin(source.id) < mult) { toast("Нужно больше копий"); return false }
        if (target.value <= source.value * mult) { toast("Цель должна быть дороже"); return false }
        val cost = topup(source, target, chance, mult)
        if (balance < cost) { toast("Не хватает монет"); return false }
        balance -= cost; spent += cost
        var removed = 0
        inventory = inventory.filter {
            if (removed < mult && it.skinId == source.id) { removed++; false } else true
        }.toMutableList()
        upgrades++
        val win = kotlin.random.Random.nextFloat() * 100f < chance
        if (win) { addItem(target.id); wins++; log("Апгрейд $chance%: ${source.name} → ${target.name}") }
        else log("Апгрейд $chance%: потерян ${source.name}")
        saveState(); refreshHeader()
        return win
    }

    private fun sell(uids: List<String>) {
        val set = uids.toSet()
        val items = inventory.filter { set.contains(it.uid) }.mapNotNull { skin(it.skinId) }
        if (items.isEmpty()) { toast("Выберите предметы"); return }
        val total = items.sumOf { (it.value * sellRate).roundToInt() }
        inventory = inventory.filter { !set.contains(it.uid) }.toMutableList()
        balance += total; earned += total; sold += items.size
        log("Продажа ${items.size} предметов: +${fmt(total)} ₽")
        play("reward"); toast("Продано ${items.size} · +${fmt(total)} ₽")
        saveState(); render()
    }

    private fun daily() {
        val now = System.currentTimeMillis() / 1000
        if (lastDaily > 0 && now - lastDaily < 86400) {
            toast("Бонус через ${(86400 - (now - lastDaily)) / 3600} ч"); return
        }
        lastDaily = now; balance += dailyBonus; earned += dailyBonus
        log("Ежедневный бонус: +${fmt(dailyBonus)} ₽")
        play("daily"); toast("Бонус: +${fmt(dailyBonus)} ₽")
        saveState(); render()
    }

    private fun toggleSound() {
        if (soundOn) play("toggle")
        soundOn = !soundOn
        saveState(); render()
    }

    // ---------------------------------------------------------------- screens

    private fun renderCases() {
        contentRoot.addView(text("МАГАЗИН", 24f, Palette.TEXT))
        val search = EditText(this@MainActivity).apply {
            hint = "Поиск по названию"
            setText(caseSearch)
            setTextColor(Palette.TEXT)
            setBackgroundColor(Palette.SURFACE)
            setPadding(dp(10f), dp(10f), dp(10f), dp(10f))
        }
        contentRoot.addView(search, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)))
        val tools = horizontal()
        tools.addView(button("Найти") { caseSearch = search.text.toString(); render() })
        tools.addView(button(if (caseSortCheap) "↕ Сначала дешёвые" else "↕ Сначала дорогие") { caseSortCheap = !caseSortCheap; render() })
        contentRoot.addView(tools)

        var list = allCases().filter { caseSearch.isEmpty() || it.name.contains(caseSearch, true) }
        list = list.sortedBy { if (caseSortCheap) it.price else -it.price }
        contentRoot.addView(text("${list.size} предметов", 11f, Palette.MUTED))

        var i = 0
        while (i < list.size) {
            val row = horizontal()
            val b = list[i]
            row.addView(caseCard(b), LinearLayout.LayoutParams(0, dp(176f), 1f))
            if (i + 1 < list.size) {
                val c = list[i + 1]
                row.addView(caseCard(c), LinearLayout.LayoutParams(0, dp(176f), 1f))
            } else row.addView(View(this), LinearLayout.LayoutParams(0, dp(176f), 1f))
            contentRoot.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            i += 2
        }
    }

    private fun caseCard(b: CaseDef): View = vertical().apply {
        setBackgroundColor(Palette.SURFACE)
        setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        val art = CaseArtView(this@MainActivity, b.hue)
        addView(art, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(92f)))
        addView(text(b.name, 13f, Palette.TEXT))
        addView(text("${fmt(b.price)} ₽", 12f, Palette.ACCENT))
        setOnClickListener { play("click"); caseModal(b.id) }
    }

    private fun caseModal(id: String) {
        val b = box(id) ?: return
        openModal {
            modalTitle(b.name, b.desc)
            val total = rarities.sumOf { max(0f, b.weight(it)).toDouble() }.toFloat().let { if (it <= 0f) 1f else it }
            for (i in rarities.indices) {
                val p = max(0f, b.weight(rarities[i])) / total
                if (p <= 0f) continue
                val row = horizontal()
                row.addView(text(rarityNames[i], 12f, Palette.rarity(rarities[i])))
                val bar = View(this@MainActivity).apply { setBackgroundColor(Palette.rarity(rarities[i])) }
                row.addView(bar, LinearLayout.LayoutParams(0, dp(8f), 1f))
                row.addView(text("${(p * 100).roundToInt()}%", 11f, Palette.MUTED))
                addView(row)
            }
            addView(text("Скинов: ${b.pool.size}", 11f, Palette.MUTED))
            val row = horizontal()
            row.addView(button("Открыть за ${fmt(b.price)} ₽") { caseAnimation(id) })
            row.addView(button("Закрыть") { closeModal() })
            addView(row)
        }
    }

    private fun caseAnimation(id: String) {
        val (sk, b) = openCase(id)
        if (sk == null || b == null) return
        play("case_open")
        val token = modalToken
        val roll = text("", 15f, Palette.ACCENT)
        openModal {
            modalTitle(b.name, "Открытие кейса")
            addView(roll)
        }
        var step = 0
        fun tick() {
            if (token != modalToken) return
            if (step++ < 24) {
                roll.text = b.pool.randomOrNull()?.let { skin(it)?.name } ?: ""
                handler.postDelayed({ tick() }, 75L)
            } else {
                openModal {
                    modalTitle(sk.name, "Редкость: ${rarityNames.getOrElse(rarities.indexOf(sk.rarity)) { sk.rarity }}")
                    val art = SkinArtView(this@MainActivity, sk)
                    addView(art, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110f)))
                    addView(text("Стоимость: ${fmt(sk.value)} ₽", 13f, Palette.ACCENT))
                    val row = horizontal()
                    row.addView(button("Ещё за ${fmt(b.price)} ₽") { caseAnimation(id) })
                    row.addView(button("Назад") { closeModal() })
                    addView(row)
                }
                render()
            }
        }
        tick()
    }

    private fun sourceSkin(): Skin? = inventory.firstOrNull { it.uid == upSourceUid }?.let { skin(it.skinId) }
    private fun targetSkin(): Skin? = skin(upTargetId)

    private fun renderUpgrade() {
        contentRoot.addView(text("UPGRADER", 24f, Palette.TEXT))
        val top = horizontal()
        top.addView(button("♪") { toggleSound() })
        top.addView(button("▤ Кейсы") { showTab("cases") })
        top.addView(button("⚙") { settingsModal() })
        contentRoot.addView(top)

        val w = WheelView(this, upChance.toFloat())
        wheel = w
        contentRoot.addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240f)))

        val source = sourceSkin()
        val target = targetSkin()
        val stage = horizontal()
        stage.addView(slotView("ВАША СТАВКА", source, "▼ ▼ ▼") { pickSource() }, LinearLayout.LayoutParams(0, dp(180f), 1f))
        stage.addView(text("→", 20f, Palette.ACCENT))
        stage.addView(slotView("ЦЕЛЬ", target, "▲ ▲ ▲") { pickTarget() }, LinearLayout.LayoutParams(0, dp(180f), 1f))
        contentRoot.addView(stage, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        contentRoot.addView(button("ВЫБЕРИТЕ СКИНЫ ДЛЯ СТАВКИ") { pickSource() })

        val mults = horizontal()
        for (m in listOf(1, 2, 4, 8)) {
            val b = button("x$m") { play("click"); upMult = m; render() }
            if (upMult == m) b.setBackgroundColor(Palette.ACCENT_DARK)
            mults.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        contentRoot.addView(mults)
        val chances = horizontal()
        for (p in listOf(25, 35, 55, 75)) {
            val b = button("$p%") { play("click"); upChance = p; upCustom = false; render() }
            if (!upCustom && upChance == p) b.setBackgroundColor(Palette.ACCENT_DARK)
            chances.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        chances.addView(button("свой") { upCustom = true; render() })
        contentRoot.addView(chances)

        if (upCustom) {
            val seek = SeekBar(this@MainActivity)
            seek.max = 90; seek.progress = upChance - 5
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                    upChance = progress + 5
                    w.updateChance(upChance.toFloat())
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) { render() }
            })
            contentRoot.addView(seek, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        val owned = source?.let { countSkin(it.id) } ?: 0
        val cost = if (source != null && target != null) topup(source, target, upChance, upMult) else 0
        contentRoot.addView(text("Ставка: $upMult шт. · доплата: ${fmt(cost)} ₽ · комиссия ${(edge * 100).roundToInt()}%", 12f, Palette.MUTED))
        val start = button("НАЧАТЬ АПГРЕЙД") { upgradeAnimation() }
        start.isEnabled = source != null && target != null && owned >= upMult && target.value > source.value * upMult && balance >= cost
        contentRoot.addView(start)
        if (source != null && owned < upMult) contentRoot.addView(text("Нужно $upMult копий этого скина.", 12f, Palette.RED))
    }

    private fun slotView(label: String, skin: Skin?, decoration: String, click: () -> Unit): View = vertical().apply {
        setBackgroundColor(Palette.SURFACE)
        setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
        addView(text(label, 11f, Palette.MUTED))
        addView(text(decoration, 13f, Palette.ACCENT))
        if (skin == null) addView(text("Пусто", 13f, Palette.MUTED))
        else {
            addView(SkinArtView(this@MainActivity, skin), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(74f)))
            addView(text(skin.name, 12f, Palette.TEXT))
            addView(text("${fmt(skin.value)} ₽", 12f, Palette.ACCENT))
        }
        setOnClickListener { click() }
    }

    private fun pickSource() {
        openModal {
            modalTitle("Ваш предмет", "Выберите скин из инвентаря")
            var i = 0
            val items = inventory.mapNotNull { item -> skin(item.skinId)?.let { item to it } }.sortedByDescending { it.second.value }
            while (i < items.size) {
                val row = horizontal()
                val (item, sk) = items[i]
                row.addView(skinCard(sk, false) { upSourceUid = item.uid; closeModal(); render() }, LinearLayout.LayoutParams(0, dp(132f), 1f))
                if (i + 1 < items.size) {
                    val (item2, sk2) = items[i + 1]
                    row.addView(skinCard(sk2, false) { upSourceUid = item2.uid; closeModal(); render() }, LinearLayout.LayoutParams(0, dp(132f), 1f))
                }
                addView(row)
                i += 2
            }
            addView(button("Отмена") { closeModal() })
        }
    }

    private fun pickTarget() {
        openModal {
            modalTitle("Цель", "Каталог скинов")
            val list = skins.sortedByDescending { it.value }.take(60)
            var i = 0
            while (i < list.size) {
                val row = horizontal()
                row.addView(skinCard(list[i], false) { upTargetId = list[i].id; closeModal(); render() }, LinearLayout.LayoutParams(0, dp(132f), 1f))
                if (i + 1 < list.size) row.addView(skinCard(list[i + 1], false) { upTargetId = list[i + 1].id; closeModal(); render() }, LinearLayout.LayoutParams(0, dp(132f), 1f))
                addView(row)
                i += 2
            }
            addView(button("Отмена") { closeModal() })
        }
    }

    private fun skinCard(sk: Skin, sell: Boolean, click: () -> Unit): View = vertical().apply {
        setBackgroundColor(Palette.SURFACE)
        setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
        addView(SkinArtView(this@MainActivity, sk), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64f)))
        addView(text(sk.weapon.uppercase(), 9f, Palette.MUTED))
        addView(text(sk.name, 11f, Palette.TEXT))
        addView(text("${fmt(sk.value)} ₽", 12f, Palette.ACCENT))
        setOnClickListener { click() }
    }

    private fun upgradeAnimation() {
        val source = sourceSkin() ?: return
        val target = targetSkin() ?: return
        val token = modalToken
        openModal {
            modalTitle("Апгрейд $upChance%", "Ставка x$upMult")
            val w = WheelView(this@MainActivity, 0f)
            wheel = w
            addView(w, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(240f)))
        }
        var step = 0
        fun tick() {
            if (token != modalToken) return
            if (step < 20) {
                step++
                wheel?.updateChance(upChance * step / 20f)
                handler.postDelayed({ tick() }, 75L)
            } else {
                val win = doUpgrade(upSourceUid, upTargetId, upChance, upMult)
                play(if (win) "win" else "lose")
                openModal {
                    modalTitle(if (win) "УСПЕХ" else "НЕ ПОВЕЗЛО", "")
                    addView(text(if (win) "${target.name} теперь ваш" else "${source.name} потерян", 14f, if (win) Palette.ACCENT else Palette.RED))
                    addView(button("Продолжить") { showTab("upgrade") })
                }
                upSourceUid = ""; upTargetId = ""
                render()
            }
        }
        tick()
    }

    private fun renderInventory() {
        val items = inventory.mapNotNull { item -> skin(item.skinId)?.let { item to it } }
        val head = horizontal()
        head.addView(text("ИНВЕНТАРЬ", 24f, Palette.TEXT), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(text("ПРЕДМЕТОВ: ${items.size}", 12f, Palette.MUTED))
        contentRoot.addView(head)

        val row = horizontal()
        val b1 = vertical().apply { setBackgroundColor(Palette.SURFACE) }
        b1.addView(text("${fmt(balance)} ₽", 16f, Palette.ACCENT))
        b1.addView(text("баланс", 10f, Palette.MUTED))
        row.addView(b1, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val b2 = vertical().apply { setBackgroundColor(Palette.SURFACE) }
        b2.addView(text("${fmt(inventoryValue())} ₽", 16f, Palette.ACCENT))
        b2.addView(text("ценность", 10f, Palette.MUTED))
        row.addView(b2, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(button("⊕ КЕЙС ЗА БОНУС") { daily() })
        contentRoot.addView(row)
        contentRoot.addView(button("✦ ПРОДАТЬ ВСЁ · ${fmt((inventoryValue() * sellRate).roundToInt())} ₽") {
            sell(inventory.map { it.uid })
        })

        val filters = horizontal()
        filters.addView(button("⚙ Фильтры") { showTab("workshop") })
        filters.addView(button(if (invSortDesc) "↕ Сначала дорогие" else "↕ Сначала дешёвые") { invSortDesc = !invSortDesc; render() })
        contentRoot.addView(filters)
        val rr = horizontal()
        rr.addView(button("Все") { invRarity = "all"; render() })
        for (i in rarities.indices) {
            val r = rarities[i]
            rr.addView(button(rarityNames[i]) { invRarity = r; render() })
        }
        contentRoot.addView(rr)

        val shown = items.filter { invRarity == "all" || it.second.rarity == invRarity }
            .sortedBy { if (invSortDesc) -it.second.value else it.second.value }
        if (shown.isEmpty()) { contentRoot.addView(text("Пусто. Откройте кейс.", 13f, Palette.MUTED)); return }
        var i = 0
        while (i < shown.size) {
            val line = horizontal()
            val (it1, sk1) = shown[i]
            line.addView(cardWithSell(sk1, it1.uid), LinearLayout.LayoutParams(0, dp(176f), 1f))
            if (i + 1 < shown.size) {
                val (it2, sk2) = shown[i + 1]
                line.addView(cardWithSell(sk2, it2.uid), LinearLayout.LayoutParams(0, dp(176f), 1f))
            }
            contentRoot.addView(line)
            i += 2
        }
    }

    private fun cardWithSell(sk: Skin, uid: String): View = vertical().apply {
        setBackgroundColor(Palette.SURFACE)
        setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
        addView(SkinArtView(this@MainActivity, sk), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(60f)))
        addView(text(sk.weapon.uppercase(), 9f, Palette.MUTED))
        addView(text(sk.name, 11f, Palette.TEXT))
        addView(text("${fmt(sk.value)} ₽", 12f, Palette.ACCENT))
        addView(button("ПРОДАТЬ") { sell(listOf(uid)) })
    }

    private fun renderWorkshop() {
        contentRoot.addView(text("МАСТЕРСКАЯ", 24f, Palette.TEXT))
        contentRoot.addView(text("Создание кейса — ${fmt(caseCost)} ₽", 12f, Palette.MUTED))
        val nameInput = field("Название", wsName)
        val priceInput = field("Цена открытия", wsPrice)
        val descInput = field("Описание", wsDesc)
        contentRoot.addView(text("Шансы, %", 12f, Palette.MUTED))
        for (i in rarities.indices) {
            val r = rarities[i]
            val row = horizontal()
            row.addView(text(rarityNames[i], 11f, Palette.rarity(r)))
            val seek = SeekBar(this@MainActivity)
            seek.max = 100
            val initial = wsWeights[r] ?: when (r) {
                "common" -> 45f; "rare" -> 30f; "epic" -> 17f; "legendary" -> 6f; else -> 2f
            }
            seek.progress = initial.toInt()
            wsWeights[r] = initial
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, f: Boolean) { wsWeights[r] = p.toFloat() }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            row.addView(seek, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            contentRoot.addView(row)
        }
        contentRoot.addView(text("Скины: ${wsPool.size} (минимум 3)", 12f, Palette.MUTED))
        var i = 0
        val poolList = skins.take(40)
        while (i < poolList.size) {
            val row = horizontal()
            for (j in 0..1) {
                if (i + j >= poolList.size) break
                val sk = poolList[i + j]
                val id = sk.id
                val v = vertical().apply {
                    setBackgroundColor(if (wsPool.contains(id)) Palette.ACCENT_DARK else Palette.SURFACE2)
                    addView(text(sk.name, 10f, Palette.TEXT))
                    setOnClickListener {
                        if (wsPool.contains(id)) wsPool.remove(id) else wsPool.add(id)
                        render()
                    }
                }
                row.addView(v, LinearLayout.LayoutParams(0, dp(70f), 1f))
            }
            contentRoot.addView(row)
            i += 2
        }
        contentRoot.addView(button(if (wsEditing.isEmpty()) "СОЗДАТЬ КЕЙС" else "СОХРАНИТЬ") {
            wsName = nameInput.text.toString(); wsPrice = priceInput.text.toString(); wsDesc = descInput.text.toString()
            saveCase()
        })
        contentRoot.addView(button("Очистить") { wsEditing = ""; wsName = ""; wsPool.clear(); render() })

        contentRoot.addView(text("Мои кейсы: ${customCases.size}", 17f, Palette.TEXT))
        for (c in customCases) {
            val id = c.id
            val line = horizontal()
            line.addView(text("${c.name} · ${fmt(c.price)} ₽", 11f, Palette.MUTED), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(button("Открыть") { showTab("cases") })
            line.addView(button("×") { customCases.removeAll { it.id == id }; saveState(); render() })
            contentRoot.addView(line)
        }
        contentRoot.addView(text("База данных", 17f, Palette.TEXT))
        val jsonInput = EditText(this@MainActivity).apply {
            hint = "Вставьте JSON со скинами и кейсами"
            setText(wsJson)
            setTextColor(Palette.TEXT)
            setBackgroundColor(Palette.SURFACE2)
            minLines = 4
        }
        contentRoot.addView(jsonInput)
        contentRoot.addView(button("Загрузить JSON") { wsJson = jsonInput.text.toString(); importDatabase() })
        contentRoot.addView(button("Скачать бэкап") { exportDatabase() })
        contentRoot.addView(button("Звук: ${if (soundOn) "вкл" else "выкл"}") { toggleSound() })
        contentRoot.addView(button("Сбросить прогресс") {
            balance = startBalance; inventory.clear(); customCases.clear()
            opened = 0; upgrades = 0; wins = 0; sold = 0; earned = 0; spent = 0
            logLines.clear(); lastDaily = 0; saveState(); render()
        })
    }

    private fun field(label: String, value: String): EditText {
        contentRoot.addView(text(label, 11f, Palette.MUTED))
        val input = EditText(this@MainActivity).apply {
            setText(value)
            setTextColor(Palette.TEXT)
            setBackgroundColor(Palette.SURFACE2)
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
        }
        contentRoot.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)))
        return input
    }

    private fun saveCase() {
        val total = wsWeights.values.sum().toInt()
        if (total <= 0 || wsName.length < 2 || wsPool.size < 3) { toast("Нужно название, шансы и 3 скина"); return }
        val weights = linkedMapOf<String, Float>()
        for ((k, v) in wsWeights) weights[k] = v / total * 100f
        val price = wsPrice.toIntOrNull() ?: 300
        if (wsEditing.isEmpty()) {
            if (balance < caseCost) { toast("Не хватает монет"); return }
            if (allCases().any { it.name.equals(wsName, true) }) { toast("Такое название уже есть"); return }
            balance -= caseCost; spent += caseCost
            customCases.add(0, CaseDef("u${System.currentTimeMillis()}", wsName, wsDesc, price, 120, weights, wsPool.toMutableList(), true))
            play("reward"); toast("Кейс создан за ${fmt(caseCost)} ₽")
        } else {
            customCases.firstOrNull { it.id == wsEditing }?.let {
                it.name = wsName; it.desc = wsDesc; it.price = price; it.weights = weights; it.pool = wsPool.toMutableList()
            }
            toast("Кейс обновлён")
        }
        wsEditing = ""; wsName = ""; wsPool.clear()
        saveState(); render()
    }

    private fun importDatabase() {
        try {
            val root = JSONObject(wsJson)
            val arr = root.optJSONArray("skins") ?: return toast("Нужны массивы skins и cases")
            val parsed = mutableListOf<Skin>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                parsed.add(Skin(o.optString("id"), o.optString("name"), o.optString("weapon", "rifle"),
                    o.optString("rarity", "common"), o.optString("series"), o.optInt("value", 1),
                    o.optInt("hue", 200), o.optInt("sat", 40), o.optInt("light", 46)))
            }
            val newCases = parseCases(root.optJSONArray("cases")?.toString() ?: "[]")
            if (parsed.isEmpty() || newCases.isEmpty()) { toast("Нет валидных данных"); return }
            skins = parsed; skinMap = skins.associateBy { it.id }; cases = newCases
            inventory = inventory.filter { skinMap.containsKey(it.skinId) }.toMutableList()
            java.io.File(filesDir, "dataset.json").writeText(root.toString())
            toast("Загружено: ${skins.size} скинов, ${cases.size} кейсов")
            render()
        } catch (e: Exception) { toast("Ошибка JSON") }
    }

    private fun exportDatabase() {
        try {
            val root = JSONObject()
            val sa = JSONArray()
            for (s in skins) sa.put(JSONObject().put("id", s.id).put("name", s.name).put("weapon", s.weapon)
                .put("rarity", s.rarity).put("series", s.series).put("value", s.value)
                .put("hue", s.hue).put("sat", s.sat).put("light", s.light))
            root.put("skins", sa)
            val ca = JSONArray()
            for (c in cases) {
                val o = JSONObject()
                o.put("id", c.id); o.put("name", c.name); o.put("desc", c.desc)
                o.put("price", c.price); o.put("hue", c.hue)
                val w = JSONObject(); for ((k, v) in c.weights) w.put(k, v.toDouble()); o.put("weights", w)
                val p = JSONArray(); for (id in c.pool) p.put(id); o.put("pool", p)
                ca.put(o)
            }
            root.put("cases", ca)
            java.io.File(filesDir, "backup.json").writeText(root.toString())
            toast("Бэкап сохранён")
        } catch (e: Exception) { toast("Ошибка") }
    }

    private fun settingsModal() {
        openModal {
            modalTitle("Настройки", "Прогресс хранится на устройстве")
            addView(text("Открыто кейсов: $opened", 13f, Palette.TEXT))
            addView(text("Побед: $wins / $upgrades", 13f, Palette.TEXT))
            addView(text("Получено: ${fmt(earned)} ₽ · потрачено: ${fmt(spent)} ₽", 12f, Palette.MUTED))
            addView(button("Звук: ${if (soundOn) "вкл" else "выкл"}") { toggleSound() })
            addView(button("Дубликаты: ${if (autoSellDupes) "продавать" else "в инвентарь"}") {
                autoSellDupes = !autoSellDupes; saveState(); settingsModal()
            })
            addView(button("Закрыть") { closeModal() })
        }
    }
}
