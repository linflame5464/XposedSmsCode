package com.linflame.xposedsmscode.feature.scope;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class ScopeSessionTest {
    private final ScopeSession<Object> session = new ScopeSession<>();
    private final Object first = new Object();
    private final List<String> sample = Collections.singletonList("test.package");

    @Test public void incompatibleServiceCannotPublishButNewerCompatibleApiCan() {
        assertFalse(session.accepts(null, 102));
        session.bind(first);
        for (int api : new int[]{-1, 82, 100, 101}) {
            assertFalse(session.accepts(first, api));
            assertFalse(session.update(first, api, sample));
        }
        for (int api : new int[]{102, 103, 104}) {
            assertTrue(session.accepts(first, api));
            assertTrue(session.update(first, api, sample));
            assertEquals(sample, session.snapshot());
        }
        assertFalse(session.update(first, 102, null));
        assertEquals(sample, session.snapshot());
    }

    @Test public void lateApprovalAndDeathCannotReplaceNewSession() {
        session.bind(first);
        assertTrue(session.update(first, 102, sample));
        Object second = new Object();
        session.bind(second);
        assertTrue(session.snapshot().isEmpty());
        assertFalse(session.update(first, 102, sample));
        assertTrue(session.update(second, 102, sample));
        session.died(first);
        assertEquals(sample, session.snapshot());
        session.died(second);
        assertFalse(session.update(second, 102, sample));
        assertTrue(session.snapshot().isEmpty());
    }

    @Test public void snapshotsDoNotShareMutableServiceLists() {
        session.bind(first);
        List<String> mutable = new ArrayList<>(sample);
        assertTrue(session.update(first, 102, mutable));
        mutable.clear();
        assertEquals(sample, session.snapshot());
        assertThrows(UnsupportedOperationException.class, () -> session.snapshot().clear());
        assertTrue(session.update(first, 102, mutable));
        assertTrue(session.snapshot().isEmpty());
    }
}
