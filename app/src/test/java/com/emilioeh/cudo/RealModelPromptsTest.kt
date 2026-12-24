package com.emilioeh.cudo

import com.emilioeh.cudo.helper.HelperPrompts
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The app asks Gemma exactly what was tested on the real model in probe round 8, and reads its
 * real answers into the same names. The file holds each question, the model's first answer
 * and the names it gave.
 */
class RealModelPromptsTest {
    private val cases = Json.parseToJsonElement(javaClass.classLoader!!.getResource("round8-prompts.json")!!.readText()).jsonArray

    @Test fun sameWordsAsTheRealModelRun() {
        for (c in cases) {
            val o = c.jsonObject
            val name = o["case"]!!.jsonPrimitive.content
            val thing = o["thing"]!!.jsonPrimitive.content
            val marks = o["marks"]!!.jsonPrimitive.boolean
            val used = (o["used"] as JsonArray).map { it.jsonPrimitive.content }
            val first = HelperPrompts.lookFirst(thing, o["closeUps"]!!.jsonPrimitive.int, o["holds"]!!.jsonPrimitive.content, marks)
            assertEquals("first turn, $name", o["first"]!!.jsonPrimitive.content, first)
            val second = HelperPrompts.namesFor(thing, o["look"]!!.jsonPrimitive.content, marks, emptyList(), 0, used)
            assertEquals("second turn, $name", o["second"]!!.jsonPrimitive.content, second)
        }
    }

    @Test fun theRealAnswersReadAsTheSameNames() {
        for (c in cases) {
            val o = c.jsonObject
            val chips = o["chips"]!!.jsonArray.map { it.jsonPrimitive.content }
            // The names the probe read; the app's reader and sentence case keep them as they are.
            assertEquals(o["case"]!!.jsonPrimitive.content, chips, HelperPrompts.parseNames(chips.joinToString("\n")).map(HelperPrompts::sentenceCase))
        }
    }
}
