package com.xawile.goatnuuge.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupsTest {
    // Real pop-ups, names and numbers replaced (CLAUDE.md §2).
    private val pinPrompt =
        "Waxaad ka sarrifanaysaa <NAME> MONEY EXCHANGE Rate: Dollar 1 = 11,050 Shilling " +
            "Amount: Shillings 10,000 oo u dhiganta : Dollar 0.905. Fadlan 9 Next"
    private val success =
        "Waxaad Ka sarrifatay 3,000 Shilling. <NAME> MONEY EXCHANGE & (65XXXXXXX). " +
            "Tix:EE261211.2338.27576686, Hadhagaagu waa 37,820 Shilling. 9 Next"
    private val noDollars = "Hadhaa Kugu Filani Kuuguma Jiro."
    private val dailyLimit = "Dirihu wuxuu Gaadhay Xadiga Lacagta Loo Ogol yahay ee Maalinle."
    private val network = "Connection problem or invalid MMI code."
    private val running = "USSD code running…"

    @Test fun a_pinPrompt() = assertEquals(PopupKind.PIN_PROMPT, Popups.classify(pinPrompt))

    @Test fun b_success() = assertEquals(PopupKind.SUCCESS, Popups.classify(success))

    @Test fun c_noDollars() = assertEquals(PopupKind.NO_DOLLARS, Popups.classify(noDollars))

    @Test fun d_dailyLimit() = assertEquals(PopupKind.DAILY_LIMIT, Popups.classify(dailyLimit))

    @Test fun d_dailyLimit_eitherKey() {
        assertEquals(PopupKind.DAILY_LIMIT, Popups.classify("Xadiga lacagta waa la gaadhay"))
        assertEquals(PopupKind.DAILY_LIMIT, Popups.classify("Dirihu wuxuu gaadhay heerka"))
    }

    @Test fun e_network() {
        assertEquals(PopupKind.NETWORK, Popups.classify(network))
        assertEquals(PopupKind.NETWORK, Popups.classify("Connection problem"))
        assertEquals(PopupKind.NETWORK, Popups.classify("Invalid MMI code."))
    }

    @Test fun f_running() {
        assertEquals(PopupKind.RUNNING, Popups.classify(running))
        assertEquals(PopupKind.RUNNING, Popups.classify("USSD code running..."))
        assertTrue(Popups.isRunning(running))
        assertFalse(Popups.isRunning(pinPrompt))
    }

    @Test fun g_unknown() {
        assertEquals(PopupKind.UNKNOWN, Popups.classify("Adeegan hadda lama heli karo."))
        assertEquals(PopupKind.UNKNOWN, Popups.classify(""))
    }

    // ---- The trap: A and B differ by one word.

    @Test fun aAndB_neverConfused() {
        assertEquals(PopupKind.SUCCESS, Popups.classify(success))
        assertEquals(PopupKind.PIN_PROMPT, Popups.classify(pinPrompt))
        assertEquals(PopupKind.SUCCESS, Popups.classify("waxaad ka sarrifatay 1 shilling"))
        assertEquals(PopupKind.PIN_PROMPT, Popups.classify("waxaad ka sarrifanaysaa x"))
    }

    @Test fun b_checkedBeforeA_whenBothWordsAppear() {
        // A success that also quotes the prompt wording is still a success:
        // the PIN must never be typed into B.
        assertEquals(
            PopupKind.SUCCESS,
            Popups.classify("Waxaad ka sarrifatay 3,000 Shilling (ka sarrifanaysaa)"),
        )
    }

    @Test fun matching_ignoresCaseAndWhitespace() {
        assertEquals(PopupKind.SUCCESS, Popups.classify("WAXAAD  KA\n  SARRIFATAY 3,000 Shilling"))
        assertEquals(PopupKind.PIN_PROMPT, Popups.classify("waxaad\tKa  sarrifanaysaa"))
        assertEquals(PopupKind.NO_DOLLARS, Popups.classify("HADHAA KUGU FILANI\n KUUGUMA   JIRO."))
    }

    @Test fun matching_withButtonLabelsInTheText() {
        assertEquals(PopupKind.SUCCESS, Popups.classify("$success Cancel Send"))
        assertEquals(PopupKind.PIN_PROMPT, Popups.classify("$pinPrompt Cancel Send"))
        assertEquals(PopupKind.NO_DOLLARS, Popups.classify("$noDollars OK"))
    }

    // ---- Stacked answers: newest first above "----------".

    @Test fun stacked_newestWins() {
        assertEquals(PopupKind.SUCCESS, Popups.classify("$success\n----------\n$noDollars"))
        assertEquals(PopupKind.NO_DOLLARS, Popups.classify("$noDollars\n----------\n$success"))
        assertEquals(noDollars, Popups.latestMessage("$noDollars ---------- $success"))
    }

    // ---- Reading B.

    @Test fun receipt_fromSuccess() {
        val r = Popups.receipt(success)
        assertEquals("EE261211.2338.27576686", r.tix)
        assertEquals(3_000L, r.shillings)
        assertEquals(37_820L, r.balance)
    }

    @Test fun receipt_otherSpellings() {
        val r = Popups.receipt("Waxaad Ka sarrifatay 22,000 Shilling. Tix: ab12.3 Hadhaagaagu waa 1,000 Shilling")
        assertEquals("AB12.3", r.tix)
        assertEquals(22_000L, r.shillings)
        assertEquals(1_000L, r.balance)
    }

    @Test fun receipt_missingParts() {
        val r = Popups.receipt("Waxaad Ka sarrifatay")
        assertNull(r.tix)
        assertNull(r.shillings)
        assertNull(r.balance)
    }
}
