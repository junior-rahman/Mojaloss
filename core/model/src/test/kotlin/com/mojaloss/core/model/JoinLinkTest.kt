package com.mojaloss.core.model

import org.junit.Assert.*
import org.junit.Test

class JoinLinkTest {
    @Test fun roundTrip() {
        val l = JoinLink("482913", "https://www.mojaloss.stream/jelly")
        assertEquals(l, JoinLink.parse(l.toUri()))
        assertEquals("mojaloss://join?code=482913&server=https%3A%2F%2Fwww.mojaloss.stream%2Fjelly", l.toUri())
    }
    @Test fun typedCodes() {
        assertEquals(JoinLink("482913", null), JoinLink.parse(" 482 913 "))
        assertEquals(JoinLink("482913", null), JoinLink.parse("482-913"))
        assertNull(JoinLink.parse("48291"))
        assertNull(JoinLink.parse("abcdef"))
        assertNull(JoinLink.parse(""))
    }
    @Test fun rejectsUnsafeLinks() {
        assertNull(JoinLink.parse("https://join?code=482913"))
        assertNull(JoinLink.parse("mojaloss://other?code=482913"))
        assertNull(JoinLink.parse("mojaloss://join?code=482913&token=abc"))
        assertNull(JoinLink.parse("mojaloss://join?code=482913&server=http%3A%2F%2Fevil"))
        assertNull(JoinLink.parse("mojaloss://join?code=482913&server=https%3A%2F%2Fu%3Ap%40host"))
        assertNull(JoinLink.parse("mojaloss://join?code=12"))
        assertNull(JoinLink.parse("mojaloss://join?code=482913&server=" + "x".repeat(600)))
    }
    @Test fun serverOptional() = assertEquals(JoinLink("000111", null), JoinLink.parse("mojaloss://join?code=000111"))
    @Test fun waitStateMachine() {
        assertEquals(QuickConnectWait.Step.Poll, QuickConnectWait.next(0, 4_999, false))
        assertEquals(QuickConnectWait.Step.Authenticate, QuickConnectWait.next(0, 299_000, true))
        assertEquals(QuickConnectWait.Step.Authenticate, QuickConnectWait.next(0, 400_000, true))
        assertEquals(QuickConnectWait.Step.Expired, QuickConnectWait.next(0, 300_000, false))
        assertEquals(QuickConnectWait.Step.Expired, QuickConnectWait.next(10_000, 5_000, false)) // clock went backwards
    }
}
