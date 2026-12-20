package id.asisten.suara.parser

import id.asisten.suara.data.ActionStep
import id.asisten.suara.data.ActionType
import id.asisten.suara.data.VoiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ParserTest {
    private fun cmd(id: String, name: String, vararg phrases: String, priority: Int = 0, enabled: Boolean = true) =
        VoiceCommand(id, name, phrases.toList(), listOf(ActionStep(ActionType.OPEN_CAMERA)), "", enabled, priority)

    @Test fun normalizeDropsFillersAndCanonicalizesVerbs() {
        assertEquals("buka whatsapp", TextNormalizer.normalize("Tolong bukakan WhatsApp dong!"))
    }

    @Test fun wakeWordWithCommand() {
        val d = WakeWordMatcher.detect("Jarvis, buka WhatsApp.", "Jarvis")
        assertEquals(WakeDetection.WithCommand("buka whatsapp"), d)
    }

    @Test fun wakeWordFuzzyMisspelling() {
        assertTrue(WakeWordMatcher.detect("jarwis buka whatsapp", "Jarvis") is WakeDetection.WithCommand)
    }

    @Test fun wakeWordSplitByRecognizer() {
        assertEquals(WakeDetection.WithCommand("nyalakan senter"), WakeWordMatcher.detect("Nex us nyalakan senter", "Nexus"))
    }

    @Test fun wakeWordAfterGreeting() {
        assertEquals(WakeDetection.WithCommand("nyalakan senter"), WakeWordMatcher.detect("halo nexus nyalakan senter", "Nexus"))
    }

    @Test fun wakeWordOnly() {
        assertEquals(WakeDetection.WakeOnly, WakeWordMatcher.detect("Jarvis", "Jarvis"))
    }

    @Test fun noWakeWord() {
        assertEquals(WakeDetection.None, WakeWordMatcher.detect("buka whatsapp", "Jarvis"))
    }

    @Test fun threeVariantsReachSameCommand() {
        val wa = cmd("1", "WhatsApp", "buka whatsapp", "tolong bukakan whatsapp", "ayo chat whatsapp")
        val m = CommandMatcher("Jarvis")
        listOf("Jarvis buka WhatsApp", "Jarvis, tolong bukakan WhatsApp", "Jarvis ayo chat WhatsApp").forEach {
            assertEquals("1", m.match(it, listOf(wa))?.command?.id)
        }
    }

    @Test fun fillerKitaIsIgnored() {
        val ff = cmd("ff", "Free Fire", "ayo main free fire")
        assertEquals("ff", CommandMatcher("Jarvis").match("Jarvis ayo kita main Free Fire", listOf(ff))?.command?.id)
    }

    @Test fun longerExactPhraseWins() {
        val a = cmd("a", "WA", "buka whatsapp")
        val b = cmd("b", "WA Business", "buka whatsapp business")
        assertEquals("b", CommandMatcher("Jarvis").match("buka whatsapp business", listOf(a, b))?.command?.id)
    }

    @Test fun partialWordDoesNotTrigger() {
        val torch = cmd("t", "Senter", "senter")
        assertNull(CommandMatcher("Jarvis").match("matikan senter", listOf(torch)))
    }

    @Test fun disabledCommandIsIgnored() {
        assertNull(CommandMatcher("Jarvis").match("buka kamera", listOf(cmd("c", "Kamera", "buka kamera", enabled = false))))
    }

    @Test fun conflictIsDetected() {
        val m = CommandMatcher("Jarvis")
        val existing = cmd("1", "WhatsApp", "buka whatsapp")
        val dup = cmd("2", "Chat", "Jarvis, buka WhatsApp")
        assertNotNull(m.findConflict(dup, listOf(existing)))
        assertNull(m.findConflict(existing, listOf(existing)))
    }
}
