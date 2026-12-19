/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2012, 2021 Oracle and/or its affiliates. All rights reserved.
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

import jakarta.websocket.ClientEndpointConfig;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.MessageHandler;
import jakarta.websocket.Session;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.glassfish.tyrus.client.ClientManager;
import org.glassfish.tyrus.server.Server;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * @author Pavel Bucek
 * @author Michal Conos
 */
public class HandshakeTest {

    private static final String CONTEXT_PATH = "/handshake-test";
    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 18025;
    private static Server server;

    @BeforeAll
    public static void startServer() throws DeploymentException {
        server = new Server(getHost(), getPort(), CONTEXT_PATH, null, Set.of(HandshakeBean.class));
        server.start();
    }

    @AfterAll
    public static void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    private static String getHost() {
        final String host = System.getProperty("tyrus.test.host");
        if (host != null) {
            return host;
        }
        return DEFAULT_HOST;
    }

    private static int getPort() {
        final String port = System.getProperty("tyrus.test.port");
        if (port != null) {
            try {
                return Integer.parseInt(port);
            } catch (NumberFormatException nfe) {
                // do nothing
            }
        }
        return DEFAULT_PORT;
    }

    private URI getURI() {
        try {
            return new URI("ws", null, getHost(), getPort(), CONTEXT_PATH + "/handshake", null, null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    @Test
    public void testChatBean() throws DeploymentException, InterruptedException, IOException {
        final CountDownLatch stopConversation = new CountDownLatch(1);
        final ClientManager client = ClientManager.createClient();
        client.connectToServer(new Endpoint() {
            ConnState state = ConnState.NONE;
            boolean sendOver = false;

            @Override
            public void onOpen(final Session session, EndpointConfig EndpointConfig) {

                System.out.println("client.container:" + session.getContainer().toString());
                try {
                    session.addMessageHandler(new MessageHandler.Whole<String>() {
                        @Override
                        public void onMessage(String message) {

                            try {
                                System.out.println("RECEIVED: " + message);
                                assertEquals(state.getSendMsg(), message);
                                if (!sendOver) {
                                    System.out.println("SENDING : " + state.getExpMsg());
                                    session.getBasicRemote().sendText(state.getExpMsg());
                                    state = ConnState.next(state.getExpMsg(), state);
                                    if (state == ConnState.BROWSER_OKAY) {
                                        sendOver = true;
                                        stopConversation.countDown();
                                    }
                                }
                            } catch (IOException ex) {
                                Logger.getLogger(HandshakeTest.class.getName()).log(Level.SEVERE, null, ex);
                            }


                        }
                    });

                    System.out.println("SENDING : " + state.getExpMsg());
                    session.getBasicRemote().sendText(state.getExpMsg());
                    state = ConnState.next(state.getExpMsg(), state);
                } catch (IOException e) {
                    // do nothing
                }

            }
        }, ClientEndpointConfig.Builder.create().build(), getURI());

        stopConversation.await(10, TimeUnit.SECONDS);
        if (stopConversation.getCount() != 0) {
            fail();
        }
    }
}
