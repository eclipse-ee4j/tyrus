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

package org.glassfish.tyrus.core;

import java.net.URI;
import java.util.Collections;

import javax.websocket.HandshakeResponse;
import javax.websocket.OnMessage;
import javax.websocket.server.HandshakeRequest;
import javax.websocket.server.ServerEndpoint;
import javax.websocket.server.ServerEndpointConfig;

import org.glassfish.tyrus.spi.UpgradeRequest;
import org.glassfish.tyrus.spi.UpgradeResponse;
import org.glassfish.tyrus.spi.WebSocketEngine;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Unit tests for {@link TyrusWebSocketEngine}.
 */
public class TyrusWebSocketEngineTest {

    public static class UnauthorizedConfigurator extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
            ((UpgradeResponse) response).setStatus(401);
            response.getHeaders().put(UpgradeResponse.WWW_AUTHENTICATE,
                                      Collections.singletonList("Basic realm=\"tyrus\""));
        }
    }

    @ServerEndpoint(value = "/unauthorized", configurator = UnauthorizedConfigurator.class)
    public static class UnauthorizedEndpoint {
        @OnMessage
        public void onMessage(String message) {
            throw new IllegalStateException("ON MESSAGE");
        }
    }

    @ServerEndpoint("/echo")
    public static class EchoEndpoint {
        @OnMessage
        public String onMessage(String message) {
            return message;
        }
    }

    @Test
    public void testConfiguratorErrorStatusDoesNotUpgrade() throws Exception {
        TyrusWebSocketEngine engine = TyrusWebSocketEngine.builder(new TestContainer()).build();
        engine.register(UnauthorizedEndpoint.class, "");

        TyrusUpgradeResponse response = new TyrusUpgradeResponse();
        WebSocketEngine.UpgradeInfo upgradeInfo = engine.upgrade(upgradeRequest("/unauthorized"), response);

        // the refusal is still sent back to the client ...
        assertEquals(401, response.getStatus());
        assertEquals("Basic realm=\"tyrus\"", response.getFirstHeaderValue(UpgradeResponse.WWW_AUTHENTICATE));
        // ... but the transport must not create a connection, SUCCESS is what makes it do so
        assertEquals(WebSocketEngine.UpgradeStatus.HANDSHAKE_FAILED, upgradeInfo.getStatus());
    }

    @Test
    public void testSwitchingProtocolsUpgrades() throws Exception {
        TyrusWebSocketEngine engine = TyrusWebSocketEngine.builder(new TestContainer()).build();
        engine.register(EchoEndpoint.class, "");

        TyrusUpgradeResponse response = new TyrusUpgradeResponse();
        WebSocketEngine.UpgradeInfo upgradeInfo = engine.upgrade(upgradeRequest("/echo"), response);

        assertEquals(101, response.getStatus());
        assertEquals(WebSocketEngine.UpgradeStatus.SUCCESS, upgradeInfo.getStatus());
    }

    private static RequestContext upgradeRequest(String path) {
        RequestContext requestContext = RequestContext.Builder.create()
                                                              .requestURI(URI.create(path))
                                                              .build();
        requestContext.getHeaders().put(UpgradeRequest.UPGRADE,
                                        Collections.singletonList(UpgradeRequest.WEBSOCKET));
        requestContext.getHeaders().put(UpgradeRequest.CONNECTION,
                                        Collections.singletonList(UpgradeRequest.UPGRADE));
        requestContext.getHeaders().put(UpgradeRequest.HOST, Collections.singletonList("localhost"));
        requestContext.getHeaders().put(HandshakeRequest.SEC_WEBSOCKET_VERSION, Collections.singletonList("13"));
        requestContext.getHeaders().put(HandshakeRequest.SEC_WEBSOCKET_KEY,
                                        Collections.singletonList("dGhlIHNhbXBsZSBub25jZQ=="));
        return requestContext;
    }
}
