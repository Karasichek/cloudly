package io.github.karasichek.sprout.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.util.Calendar

/** What's happening around the mascot: dictation, voice level, a holiday for debugging. */
object MascotSignals {
    var listening by mutableStateOf(false)
    var level by mutableFloatStateOf(0f)
    /** Debug build only: `--es dev_holiday halloween` shows an outfit without waiting for the date. */
    var forced by mutableStateOf<Holiday?>(null)
    /** The agent just finished ([Outcome.ok]) or failed: the mascot on screen reacts once. */
    var outcome by mutableStateOf<Outcome?>(null)
    /** How far the side menu is out, 0..1: the mascot on the home screen looks toward it. */
    var drawer by mutableFloatStateOf(0f)
}

class Outcome(val ok: Boolean, val at: Long = System.currentTimeMillis(), val sessionId: String? = null)

/**
 * A holiday or season: the mascot's outfit and what flies around it.
 * [outfit] is a hat/decoration, [ambient] a particle (f snow, c confetti, b bat, l leaf, h heart),
 * [every] how often it appears, ms.
 */
enum class Holiday(val outfit: Outfit?, val ambient: Char?, val every: Long, val sneezes: Boolean = false) {
    NewYear(PARTY_HAT, 'c', 450),
    Christmas(SANTA_HAT, 'f', 380),
    Winter(null, 'f', 1400),
    Valentine(BOW, 'h', 1600),
    WomensDay(TULIP, null, 0),
    Patrick(TOP_HAT, null, 0),
    AprilFools(null, null, 0),
    Spring(SPROUT, null, 0),
    Summer(SHADES, null, 0),
    Halloween(WITCH_HAT, 'b', 1700),
    Autumn(null, 'l', 1300, sneezes = true);

    companion object {
        fun now(): Holiday? {
            MascotSignals.forced?.let { return it }
            val c = Calendar.getInstance()
            val m = c.get(Calendar.MONTH) + 1
            val d = c.get(Calendar.DAY_OF_MONTH)
            return when {
                (m == 12 && d == 31) || (m == 1 && d <= 2) -> NewYear
                m == 12 -> Christmas
                m == 2 && d == 14 -> Valentine
                m == 1 || m == 2 -> Winter
                m == 3 && d == 8 -> WomensDay
                m == 3 && d == 17 -> Patrick
                m == 4 && d == 1 -> AprilFools
                m in 3..5 -> Spring
                m in 6..8 -> Summer
                m == 10 && d >= 25 -> Halloween
                m in 9..11 -> Autumn
                else -> null
            }
        }

        fun parse(s: String): Holiday? = entries.firstOrNull { it.name.equals(s, true) }

        /** What's worn now: debug first, then the settings choice (auto by date, off for nothing). */
        fun chosen(): Holiday? = MascotSignals.forced ?: when (val o = io.github.karasichek.sprout.Graph.prefs.mascotOutfit) {
            "auto" -> now()
            "off" -> null
            else -> parse(o)
        }

        /** Outfits to pick by hand: label → the holiday whose outfit and particles are used. */
        val wardrobe = listOf(
            "Party hat" to NewYear, "Santa hat" to Christmas, "Witch hat" to Halloween, "Green top hat" to Patrick,
            "Bow" to Valentine, "Tulip" to WomensDay, "Sprout" to Spring, "Shades" to Summer,
        )
    }
}

// outfits on the sprout's 32 x 32 grid: [center] column and [bottom] row (exclusive) of the picture
class Outfit(val pic: List<String>, val center: Int, val bottom: Int)

private val PARTY_HAT = Outfit(listOf("....y....", "...lpl...", "...lll...", "..lplpl..", "..lllll..", ".lplplpl.", ".lllllll.", "lllllllll"), 14, 11)
private val SANTA_HAT = Outfit(listOf("......ww", ".....rww", "....rrr.", "...rrrr.", "..rrrrr.", ".rrrrrr.", "wwwwwwwww"), 14, 11)
private val WITCH_HAT = Outfit(listOf(".....d...", "....dd...", "...ddd...", "..dddd...", "..llll...", ".dddddd..", "ddddddddd"), 14, 11)
private val TOP_HAT = Outfit(listOf("..ggggg..", "..ggggg..", "..ggggg..", "..kyyyk..", "ggggggggg"), 14, 11)
private val BOW = Outfit(listOf("pp...pp", "ppppppp", "pp...pp"), 15, 18)
private val TULIP = Outfit(listOf(".p.p.", "ppppp", "ppppp", ".ppp.", "..g..", ".gg..", "..g.."), 14, 11)
private val SPROUT = Outfit(listOf("gg.gg", ".ggg.", "..g..", "..g.."), 14, 11)
private val SHADES = Outfit(listOf("kwkkkkkwkk", "kkkkkkkkk", ".kkkkkkk."), 15, 26)

private val OUTFIT_COLORS = mapOf(
    'r' to Color(0xFFD9575B), 'w' to Color(0xFFF4F4F6), 'l' to Color(0xFF9F9DF2), 'p' to Color(0xFFF08DB0),
    'y' to Color(0xFFF2C94C), 'd' to Color(0xFF3A3150), 'g' to Color(0xFF5DAE6B), 'k' to Color(0xFF18181A),
)

/** Draws an outfit on the sprout's grid: [x], [y] is the virtual origin, [k] the scale. */
internal fun DrawScope.drawOutfit(h: Holiday, x: Float, y: Float, k: Float) {
    val o = h.outfit ?: return
    val left = o.center - o.pic.maxOf { it.length } / 2
    o.pic.forEachIndexed { r, row ->
        row.forEachIndexed { cI, ch ->
            OUTFIT_COLORS[ch]?.let { drawGridRect(x, y, k, (left + cI).toFloat(), (o.bottom - o.pic.size + r).toFloat(), it) }
        }
    }
}

/** What the mascot says in its room. */
object CloudTalk {
    val hello = listOf("Oh, hi!", "You came to visit!", "Hey, friend.", "I was just soaking up the sun.", "Welcome to my room.")
    val tap = listOf("Boop.", "Hehe.", "That tickles!", "Hi again!", "Yes?", "I'm a sprout, not a button!", "Again!", "*bounces*", "Poke detected.", "Careful, I might grow on you.")
    val pet = listOf("Purrr…", "That's nice.", "More, please.", "I like you.", "Best human ever.", "*happy sprout noises*", "Softest pets.")
    val sleep = listOf("Zzz…", "Five more minutes…", "Dreaming of sunlight…")
    val wake = listOf("I'm up! I'm up!", "Was I snoring?", "Huh? What did I miss?")
    val angry = listOf("Hey! Stop it!", "Grr.", "I'm a nettle now.", "Rude.")
    val dizzy = listOf("Whoa… the room is spinning.", "Not the shaking!", "I feel like a tumbleweed.")
    val idle = listOf(
        "Your task is still running. Wanna play?", "Did you know a sprout can push through concrete?", "I'd ask for rain, but your phone is not waterproof.",
        "I'm 0% water, 100% pixels.", "Ping-pong? I'm undefeated. Mostly.", "Do you think the code is happy?", "I counted the stars. There are many.",
    )
    val won = listOf("Ha! My point.", "Too slow!", "Sprout wins!", "Gotcha.")
    val lost = listOf("Lucky shot.", "Okay, okay, you got me.", "Rematch!", "I let you win.")
    fun of(event: String): String? = when (event) {
        "tap" -> tap; "pet" -> pet; "sleep" -> sleep; "wake" -> wake; "angry" -> angry; "dizzy" -> dizzy
        else -> null
    }?.random()

    fun currentHour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
}
