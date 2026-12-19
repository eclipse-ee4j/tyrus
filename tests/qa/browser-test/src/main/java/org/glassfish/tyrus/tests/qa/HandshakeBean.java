/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2011, 2020 Oracle and/or its affiliates. All rights reserved.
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

package org.glassfish.tyrus.tests.qa;

import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

@ServerEndpoint(value = "/handshake")
public class HandshakeBean {

    private static ConnState state = ConnState.NONE;
    private static final Logger LOG = Logger.getLogger(HandshakeBean.class.getCanonicalName());

    public static ConnState getState() {
        return state;
    }

    public static void reset() {
        state = ConnState.NONE;
    }

    @OnOpen
    public void initSession(Session session) {
        LOG.log(Level.INFO, "Someone connected:{0}", session.getRequestURI());
        System.out.println("server.container:" + session.getContainer());
        state = ConnState.SERVER_OPEN;
    }

    @OnMessage
    public String chatHandler(String message, Session session) {
        LOG.log(Level.INFO, "start: message={0} state={1}\n", new Object[]{message, state});
        state = ConnState.next(message, state);
        LOG.log(Level.INFO, "next: message={0} state={1}\n", new Object[]{message, state});
        return state.getSendMsg();
    }

    @OnError
    public void onError(Throwable t) {
        t.printStackTrace();
    }

}
