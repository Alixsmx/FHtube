package com.newtube.mobile.notify;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class MinuteWorkTest {
    /** A check that booked its own name would cancel itself. */
    @Test
    public void checksTakeTurns() {
        assertEquals(1, MinuteWork.nextTurn(0));
        assertEquals(0, MinuteWork.nextTurn(1));
        assertEquals(0, MinuteWork.nextTurn(-1)); // the periodic safety net starts the chain
    }
}
