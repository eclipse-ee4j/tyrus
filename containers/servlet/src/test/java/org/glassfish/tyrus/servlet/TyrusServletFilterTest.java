/*
 * Copyright (c) 2026 Oracle and/or its affiliates. All rights reserved.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0, which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the
 * Eclipse Public License v. 2.0 are satisfied: GNU General Public License,
 * version 2 with the GNU Classpath Exception, which is available at
 * https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 */

package org.glassfish.tyrus.servlet;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import javax.servlet.http.HttpSession;
import javax.servlet.http.HttpSessionEvent;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Tests that all WebSocket connections opened under one {@link HttpSession} are closed when that session is
 * invalidated (websocket spec 7.2, [WSC-7.2-3]).
 */
public class TyrusServletFilterTest {

    @Test
    public void testAllHandlersOfInvalidatedSessionAreNotified() {
        final TyrusServletFilter filter = new TyrusServletFilter(null);

        final HttpSession httpSession = createHttpSession();
        final RecordingUpgradeHandler first = new RecordingUpgradeHandler();
        final RecordingUpgradeHandler second = new RecordingUpgradeHandler();
        filter.registerHandler(httpSession, first);
        filter.registerHandler(httpSession, second);

        final HttpSession otherHttpSession = createHttpSession();
        final RecordingUpgradeHandler other = new RecordingUpgradeHandler();
        filter.registerHandler(otherHttpSession, other);

        filter.sessionDestroyed(new HttpSessionEvent(httpSession));

        assertTrue(first.notified);
        assertTrue(second.notified);
        assertFalse(other.notified);
    }

    /**
     * {@link HttpSession} is only used as a key here, so an instance that answers nothing but {@code equals} and
     * {@code hashCode} is enough and keeps the test free of a mocking framework.
     */
    private static HttpSession createHttpSession() {
        return (HttpSession) Proxy.newProxyInstance(TyrusServletFilterTest.class.getClassLoader(),
                                                    new Class<?>[] {HttpSession.class}, new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method method, Object[] args) {
                        if ("equals".equals(method.getName())) {
                            return proxy == args[0];
                        }
                        if ("hashCode".equals(method.getName())) {
                            return System.identityHashCode(proxy);
                        }
                        return null;
                    }
                });
    }

    private static class RecordingUpgradeHandler extends TyrusHttpUpgradeHandler {

        private volatile boolean notified = false;

        @Override
        public void sessionDestroyed() {
            notified = true;
        }
    }
}
