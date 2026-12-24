package com.emilioeh.cudo.helper

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** What Fill with can write into text items. */
enum class FillKind(val label: String, val ask: String) {
    Names("Names", "a realistic full name of a person"),
    Places("Places", "a real city and country, like Lisbon, Portugal"),
    Dates("Dates", "a date written like March 14, 2027"),
    Prices("Prices", "a price in US dollars, like \$24.99"),
    Headlines("Headlines", "a short, catchy headline of 3 to 7 words"),
    Paragraphs("Paragraphs", "a short paragraph of 2 sentences"),
}

/** A frame's summary: what it's about, what was decided and what comes next. */
data class Summary(val themes: List<String>, val decided: List<String>, val next: List<String>) {
    /** The text of the summary sticky. */
    fun asText(): String = buildString {
        append("Summary")
        fun list(title: String, lines: List<String>) {
            if (lines.isEmpty()) return
            append("\n\n").append(title)
            for (l in lines) append("\n• ").append(l)
        }
        list("Themes", themes)
        list("Decided", decided)
        list("Next steps", next)
    }
}

/** What Cudo asks the model, and how it reads the answers. Kept apart from the model so it can be checked. */
object HelperPrompts {
    private val json = Json { isLenient = true; ignoreUnknownKeys = true }

    /** "2 photos and a drawing" from a list of kind words. */
    fun counted(kinds: List<String>): String {
        if (kinds.isEmpty()) return ""
        val parts = kinds.groupingBy { it }.eachCount().entries.map { (k, n) -> if (n == 1) "a $k" else "$n ${k}s" }
        return if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }

    private fun numbered(lines: List<String>) = lines.mapIndexed { i, t -> "${i + 1}. ${t.replace('\n', ' ').trim().take(200)}" }.joinToString("\n")

    fun sort(notes: List<String>): String = """
You sort sticky notes from a whiteboard into a few groups by topic.
Make 2 to 5 groups. Give each group a short name of 1 to 4 words, in sentence case. Put every note in exactly one group.
Answer with JSON only, like {"groups":[{"name":"Pricing","notes":[2,5]}]}, using the note numbers.

Notes:
${numbered(notes)}
""".trim()

    /** The groups as (name, note indexes from 0). Notes the model left out land in Other. */
    fun parseSort(answer: String, n: Int): List<Pair<String, List<Int>>>? {
        val root = extract(answer) as? JsonObject ?: return null
        val groups = root["groups"] as? JsonArray ?: return null
        val seen = HashSet<Int>()
        val out = ArrayList<Pair<String, List<Int>>>()
        for (g in groups) {
            val o = g as? JsonObject ?: continue
            val name = (o["name"] as? JsonPrimitive)?.contentOrNull?.trim()?.take(40)?.takeIf { it.isNotEmpty() } ?: continue
            val notes = (o["notes"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull?.minus(1) }
                ?.filter { it in 0 until n && seen.add(it) } ?: continue
            if (notes.isNotEmpty()) out += name to notes
        }
        val left = (0 until n).filter { it !in seen }
        if (left.isNotEmpty()) out += "Other" to left
        return out.takeIf { it.size >= 1 && seen.isNotEmpty() }
    }

    fun summary(texts: List<String>, title: String?): String = """
Sum up this part of a whiteboard${title?.let { " called \"$it\"" } ?: ""}.
Write up to 4 main themes, any decisions that were clearly made, and up to 4 next steps. Keep every line under 12 words. Leave a list empty when there is nothing for it.
Answer with JSON only, like {"themes":["..."],"decided":["..."],"next":["..."]}.

What it says:
${numbered(texts)}
""".trim()

    fun parseSummary(answer: String): Summary? {
        val o = extract(answer) as? JsonObject ?: return null
        fun list(k: String) = (o[k] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.take(120)?.takeIf { s -> s.isNotEmpty() } }?.take(5) ?: emptyList()
        val s = Summary(list("themes"), list("decided"), list("next"))
        return s.takeIf { it.themes.isNotEmpty() || it.decided.isNotEmpty() || it.next.isNotEmpty() }
    }

    /** Words that make a name say nothing about what the frame holds. */
    val vagueNames = setOf("collection", "space", "memories", "memory", "moments", "visual", "creative", "ideas", "stuff", "things", "board", "gallery", "showcase", "journey", "vibes", "inspiration")

    /**
     * First question about a frame's pictures: what they show and, when there are hand-drawn marks, what the marks point at.
     * [closeUps] counts the close-ups sent after the whole frame.
     */
    fun namesLook(closeUps: Int, holds: String, marks: Boolean): String {
        val intro = if (closeUps > 0) "These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close."
        else "This is one frame from a whiteboard app."
        val holding = if (holds.isNotBlank()) " The frame holds $holds." else ""
        val ask = if (marks) "Hand-drawn circles and arrows usually point at the thing the owner cares about. First answer in one sentence: what do the pictures show, and what exactly is inside the hand-drawn circles (a button, a word, an icon, a part of a screen)?"
        else "First answer in one sentence: what does the frame show? Read any words and say what the pictures in it show."
        return "$intro$holding\n$ask"
    }

    /** The first turn for a photo: what the picture shows, with any words read out. */
    fun photoLook(): String =
        "This is one picture on a whiteboard app. It may be a photo, a screenshot or a drawing.\n" +
            "First answer in one sentence: what does the picture show? Read any words in it, and if it's a screenshot, say which app or screen it is."

    /** The ask for names, after [namesLook] or [photoLook], or on its own ([alone]) for a frame of words. */
    fun namesAsk(texts: List<String>, holds: String, current: String, avoid: List<String>, alone: Boolean, thing: String = "frame"): String {
        val sb = StringBuilder()
        if (alone) sb.append("You name ${thing}s on a whiteboard.\n")
        if (texts.isNotEmpty()) sb.append("Text in the $thing:\n").append(numbered(texts)).append("\n")
        if (alone && holds.isNotBlank()) sb.append("The $thing holds $holds.\n")
        if (current.isNotBlank() && !Regex("(Frame|Photo)( \\d+)?").matches(current)) sb.append("Its name now is \"$current\".\n")
        sb.append("Write 3 different names for this $thing, each 2 to 4 words, in sentence case, saying what the $thing ${if (thing == "frame") "is about" else "shows"}, the way someone would name a folder. ")
        if (thing == "picture") sb.append("If the picture has words in it, say what those words are about. Don't name it by its colors or drawing style. ")
        sb.append("Never use vague words like collection, space, memories, visual, creative, ideas or board.\n")
        if (avoid.isNotEmpty()) sb.append("Don't repeat these names: ").append(avoid.joinToString(", ")).append(".\n")
        sb.append("Reply with exactly 3 lines, one name per line, and nothing else.")
        return sb.toString()
    }

    /** Words the model read in a picture: the phrases of 4 words or more it put in quotes. */
    fun quotedWords(about: String): List<String> =
        Regex("[\"\u201c]([^\"\u201d\n]{8,120})[\"\u201d]").findAll(about)
            .map { it.groupValues[1].trim().trimEnd('.') }
            .filter { it.split(Regex("\\s+")).size >= 4 }
            .take(3).toList()

    private val plainWords = setOf("the", "and", "for", "into", "this", "that", "with", "your", "you", "app", "can't", "cant", "from", "are", "was", "not")
    private fun stems(t: String) = Regex("[a-z']+").findAll(t.lowercase()).map { it.value }.filter { it.length >= 3 && it !in plainWords }.map { it.trimEnd('s') }.toSet()

    /**
     * Puts first the name that shares the most words with what the picture says, so a screenshot
     * of an error is named for the error rather than for the marks drawn on it. Ties keep their order.
     */
    fun bestFirst(names: List<String>, words: List<String>): List<String> {
        val key = stems(words.joinToString(" "))
        if (key.isEmpty()) return names
        return names.sortedByDescending { (stems(it) intersect key).size }
    }

    /**
     * The first turn when naming something the helper looks at: what kind of thing it is, its
     * own title and what it's for, before any names. [thing] is "frame" or "picture"; [marks]
     * adds a line on what hand-drawn circles point at. Tested on Gemma 4 E2B (probe rounds 6 and 7).
     */
    fun lookFirst(thing: String, closeUps: Int, holds: String, marks: Boolean): String {
        val intro = if (thing == "frame") {
            if (closeUps > 0) "These pictures come from one frame on a whiteboard app: first the whole frame, then each picture in it up close."
            else "This is one frame from a whiteboard app."
        } else "This is one picture on a whiteboard app."
        val holding = if (holds.isNotBlank()) " The frame holds $holds." else ""
        val marksLine = if (marks) "\nHand-drawn circles and arrows point at what the owner cares about." else ""
        val circled = if (marks) "Circled: what exactly is inside the hand-drawn circles (a button, a word, an icon, a message; give a message word for word)\n" else ""
        return "$intro$holding$marksLine\nIgnore the phone's status bar at the very top (time, battery, weather).\n" +
            "Answer in ${if (marks) 5 else 4} short lines:\n" +
            "Kind: what kind of thing it is (app screen, website, photo, drawing, diagram, document, notes, or something else)\n" +
            "Title: the screen's own title or header, word for word, or none (the phone's status bar with the time, battery and weather is not a title)\n" +
            "Purpose: what it is for in a few words; for an app screen, what you do on this screen\n" +
            "Details: what sets it apart, in a few words\n" + circled +
            "Don't copy long sentences or paragraphs from it; they are content, not what it is."
    }

    /** True when the [lookFirst] answer says it's an app screen, a website, a mockup or the like. */
    fun isScreen(look: String): Boolean {
        val k = (Regex("(?im)^\\W*kind\\W*:\\s*(.+)$").find(look)?.groupValues?.get(1) ?: look).lowercase()
        return listOf("screen", "app", "website", "web page", "interface", "screenshot", "ui", "mockup", "wireframe").any { it in k }
    }

    /** What the [lookFirst] answer says is inside the hand-drawn circles, or "". */
    fun circledOf(look: String): String = Regex("(?im)^\\W*circled\\W*:\\s*(.+)$").find(look)?.groupValues?.get(1)?.trim().orEmpty()

    /**
     * The second turn: names, worded for what the first turn found. Only short labels from the
     * frame go in; longer text is counted, never quoted, so a transcript can't become the name.
     * [used] are names already on the board.
     */
    fun namesFor(thing: String, look: String, marks: Boolean, labels: List<String>, longTexts: Int, used: List<String>): String {
        val sb = StringBuilder()
        if (labels.isNotEmpty()) sb.append("Short labels in the $thing:\n").append(numbered(labels)).append("\n")
        if (longTexts > 0) sb.append("The $thing also has $longTexts longer passage${if (longTexts > 1) "s" else ""} of text; that is content, not what the $thing is.\n")
        when {
            marks -> sb.append("Write 3 different names for this $thing, each 2 to 4 words, in sentence case, the way someone would name a folder. ")
                .append("Name it for what is circled and what that means (for example a problem it shows), not for the drawing or the screen around it. ")
            isScreen(look) -> sb.append("Write 3 different names for this $thing, each 2 to 4 words, in sentence case, the way someone would name a folder. ")
                .append("Say which screen it is, from its title and purpose. Never name it after the content of long text in it. ")
            else -> sb.append("Write 3 different names for this $thing, each 2 to 4 words, in sentence case, saying what it shows, the way someone would name a folder. ")
                .append("Don't put words like photo, picture, image or screen in the names. ")
        }
        sb.append("Never use vague words like collection, space, memories, visual, creative, ideas or board.\n")
        if (used.isNotEmpty()) sb.append("Names already used on this board, don't repeat them: ").append(used.joinToString(", ")).append(".\n")
        sb.append("Reply with exactly 3 lines, one name per line, and nothing else.")
        return sb.toString()
    }

    /** Short labels (5 words or fewer) and how many longer texts there are. */
    fun splitTexts(texts: List<String>): Pair<List<String>, Int> =
        texts.filter { it.trim().split(Regex("\\s+")).size <= 5 } to texts.count { it.trim().split(Regex("\\s+")).size > 5 }

    /** "Recording Playback Screen" becomes "Recording playback screen"; mixed case is left alone. */
    fun sentenceCase(name: String): String {
        val words = name.split(" ").filter { it.isNotEmpty() }
        if (words.size < 2 || !words.all { it.first().isUpperCase() }) return name
        return (listOf(words.first()) + words.drop(1).map { w -> if (w.length > 1 && w.drop(1).any { it.isUpperCase() }) w else w.lowercase() }).joinToString(" ")
    }

    /** A last, plain try when the answer held no usable names. */
    fun namesRetry(about: String, texts: List<String>, avoid: List<String>, thing: String = "frame"): String {
        val sb = StringBuilder("Name a $thing on a whiteboard in 2 to 4 words.\n")
        if (about.isNotBlank()) sb.append("The $thing shows: ").append(about.replace('\n', ' ').take(300)).append("\n")
        if (texts.isNotEmpty()) sb.append("Text in the $thing:\n").append(numbered(texts)).append("\n")
        if (avoid.isNotEmpty()) sb.append("Don't repeat these names: ").append(avoid.joinToString(", ")).append(".\n")
        sb.append("Write 3 names, one per line. Write only the names: no numbers, no quotes, no code, no other words.")
        return sb.toString()
    }

    /** Reads names from what the model wrote: a JSON list, a JSON object with "names", or plain lines. Junk is thrown out. */
    fun parseNames(answer: String): List<String> {
        // Code fences like ```json are never names.
        val text = answer.lineSequence().filterNot { it.trim().startsWith("```") }.joinToString("\n")
        val found = extract(text)
        val list = (found as? JsonArray) ?: ((found as? JsonObject)?.get("names") as? JsonArray)
        val fromJson = list?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        // Broken JSON: take the quoted strings after "names", or in a list that starts the answer.
        val afterKey = text.indexOf("\"names\"").takeIf { it >= 0 }?.let { text.substring(it + 7) }
            ?: text.trimStart().takeIf { it.startsWith("[") }
        val quoted = afterKey?.let { part -> Regex("\"([^\"\\n]{2,60})\"").findAll(part).map { it.groupValues[1] }.toList() }.orEmpty()
        val raw = fromJson.ifEmpty { quoted }.ifEmpty {
            text.lineSequence().filterNot { line ->
                val t = line.trim()
                // JSON pieces and labelled lines ("about": ..., Names:) are not names.
                t.startsWith("{") || t.startsWith("}") || t.startsWith("[") || t.startsWith("]") || Regex("^\"?[A-Za-z ]{1,20}\"?\\s*:").containsMatchIn(t)
            }.toList()
        }
        return raw.map(::cleanName).filter(::looksLikeName)
            .distinctBy { it.lowercase() }
            .sortedBy { n -> n.lowercase().split(' ').count { it in vagueNames } }
            .take(3)
    }

    private fun cleanName(s: String): String = s.trim()
        .replace(Regex("^([-*•]|\\d+[.)])\\s*"), "")
        .trim().trim('"', '\'', '*', '`', ',', '.', ';').trim()

    private fun looksLikeName(s: String): Boolean {
        if (s.length > 40 || s.count { it.isLetter() } < 3) return false
        if (s.split(Regex("\\s+")).size !in 1..5) return false
        if (s.any { it in "{}[]<>:=|\\" }) return false
        return s.lowercase() !in setOf("json", "names", "about", "name", "here are three names", "sure")
    }

    fun fill(hints: List<String>, kind: FillKind?, describe: String?): String {
        val what = when {
            !describe.isNullOrBlank() -> "Write ${describe.trim()} for each one."
            kind != null -> "Write ${kind.ask} for each one."
            else -> "Each text box shows a placeholder like Name, Place or Bio goes here. Write a fitting, realistic made-up value for each one, of the same kind and about the same length as its placeholder suggests; for a placeholder that asks for a longer text, write 1 or 2 sentences."
        }
        return """
Fill text boxes in a mockup with made-up content. $what
Every value must be different. Keep the values about one believable person, place or product when the boxes look like one card.
Answer with JSON only: an array of exactly ${hints.size} strings, in the same order.

Text boxes now:
${numbered(hints)}
""".trim()
    }

    fun parseFill(answer: String, n: Int): List<String>? {
        val a = extract(answer) as? JsonArray ?: return null
        val out = a.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.take(400) }
        return out.takeIf { it.size >= n }?.take(n)
    }

    fun collage(facts: List<String>, layouts: List<Pair<String, String>>): String = """
Pick the best layout and photo order for a photo collage.
Photos, numbered in the order shown:
${numbered(facts)}
Layouts, with their spaces in order:
${layouts.joinToString("\n") { "- ${it.first}: ${it.second}" }}
Put the most striking photo in the biggest space, tall photos in tall spaces and wide photos in wide spaces.
Answer with JSON only, like {"layout":"${layouts.first().first}","order":[2,1,3]}, listing every photo number once.
""".trim()

    fun parseCollage(answer: String, n: Int, layouts: Set<String>): Pair<String, List<Int>>? {
        val o = extract(answer) as? JsonObject ?: return null
        val layout = (o["layout"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it in layouts } ?: return null
        val order = (o["order"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull?.minus(1) }?.filter { it in 0 until n }?.distinct() ?: return null
        val full = order + (0 until n).filter { it !in order }
        return layout to full
    }

    /** The first JSON object or array in the answer, even when the model wrapped it in words or code fences. */
    fun extract(answer: String): JsonElement? {
        val start = answer.indexOfFirst { it == '{' || it == '[' }
        if (start < 0) return null
        val open = answer[start]
        val close = if (open == '{') '}' else ']'
        var depth = 0
        var quoted = false
        var escaped = false
        for (i in start until answer.length) {
            val ch = answer[i]
            if (quoted) {
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> quoted = false
                }
                continue
            }
            when (ch) {
                '"' -> quoted = true
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return runCatching { json.parseToJsonElement(answer.substring(start, i + 1)) }.getOrNull()
                }
            }
        }
        return null
    }
}
