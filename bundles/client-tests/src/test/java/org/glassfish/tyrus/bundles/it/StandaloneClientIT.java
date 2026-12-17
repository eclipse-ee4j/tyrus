/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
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

package org.glassfish.tyrus.bundles.it;

import jakarta.websocket.ClientEndpointConfig;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;

import java.io.IOException;
import java.lang.System.Logger;
import java.net.URI;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.glassfish.tyrus.client.ClientManager;
import org.glassfish.tyrus.container.grizzly.client.GrizzlyClientContainer;
import org.glassfish.tyrus.container.jdk.client.JdkClientContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static java.lang.System.Logger.Level.ERROR;
import static java.lang.System.Logger.Level.INFO;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Connects to a plain JDK echo server using only the classes from the standalone bundle.
 * The container implementation (Grizzly or JDK) is selected by the {@code tyrus.container} system property.
 */
public class StandaloneClientIT {
    private static final Logger LOG = System.getLogger(StandaloneClientIT.class.getName());

    private static EchoServer server;

    @BeforeAll
    static void startServer() throws IOException {
        server = new EchoServer();
        LOG.log(INFO, "Server is listening on port " + server.port());
    }

    @AfterAll
    static void stopServer() throws IOException {
        if (server != null) {
            server.close();
        }
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void testJdkClient() throws Exception {
        ClientManager clientMgr = ClientManager.createClient(JdkClientContainer.class.getName());
        textMessageIsEchoed(clientMgr);
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void testGrizzlyClient() throws Exception {
        ClientManager clientMgr = ClientManager.createClient(GrizzlyClientContainer.class.getName());
        textMessageIsEchoed(clientMgr);
    }

    private void textMessageIsEchoed(ClientManager clientMgr) throws Exception {
        CompletableFuture<String> reply = new CompletableFuture<>();
        ClientEndpointConfig cfg = ClientEndpointConfig.Builder.create().build();
        Endpoint endpoint = new Endpoint() {
            @Override
            public void onOpen(Session s, EndpointConfig config) {
                LOG.log(INFO, "onOpen(s={0} config={1})", s, config);
                s.addMessageHandler(String.class, message -> reply.complete(message));
                try {
                    s.getBasicRemote().sendText("hello");
                } catch (IOException e) {
                    reply.completeExceptionally(e);
                }
            }

            @Override
            public void onError(Session s, Throwable t) {
                LOG.log(ERROR, "onError called!", t);
                reply.completeExceptionally(t);
            }
        };

        URI uri = URI.create("ws://127.0.0.1:" + server.port());
        try (Session session = clientMgr.connectToServer(endpoint, cfg, uri)) {
            assertEquals("hello", reply.get(10, TimeUnit.SECONDS));
        }
    }
}
