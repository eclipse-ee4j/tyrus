/*
 * Copyright (c) 2023, 2026 Oracle and/or its affiliates. All rights reserved.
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

import org.glassfish.tyrus.core.frame.Frame;
import org.glassfish.tyrus.spi.CompletionHandler;
import org.glassfish.tyrus.spi.Writer;
import org.glassfish.tyrus.spi.WriterInfo;
import org.junit.Assert;
import org.junit.Test;

import jakarta.websocket.CloseReason;
import jakarta.websocket.DeploymentException;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.SocketException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;

public class ProtocolHandlerTest {

    public static class ProtocolHandlerOnCloseEndpoint extends Endpoint {
        CountDownLatch onCloseLatch = new CountDownLatch(1);

        public void onClose(Session session, CloseReason closeReason) {
            onCloseLatch.countDown();
        }

        @Override
        public void onOpen(Session session, EndpointConfig config) {

        }
    }

    @Test
    public void testOnCloseIsCalledWhenCloseThrowsError() throws DeploymentException {
        ProtocolHandler handler = new ProtocolHandler(false, null);
        handler.setWriter(new Writer() {
            @Override
            public void write(ByteBuffer buffer, CompletionHandler<ByteBuffer> completionHandler) {
                throw new IllegalStateException("Not Expected");
            }

            @Override
            public void write(ByteBuffer buffer, CompletionHandler<ByteBuffer> completionHandler, WriterInfo writerInfo) {
                if (writerInfo.getMessageType() == WriterInfo.MessageType.CLOSE) {
                    throw new UncheckedIOException(new SocketException("Connection reset"));
                }
            }

            @Override
            public void close() throws IOException {
            }
        });

        ProtocolHandlerOnCloseEndpoint endpoint = new ProtocolHandlerOnCloseEndpoint();
        TyrusEndpointWrapper endpointWrapper = new TyrusEndpointWrapper(
                endpoint, null, ComponentProviderService.create(), null, "path",
                null, new TyrusEndpointWrapper.SessionListener() {}, null, null, null);

        TyrusWebSocket tyrusWebSocket = new TyrusWebSocket(handler, endpointWrapper);
        handler.setWebSocket(tyrusWebSocket);
        endpointWrapper.createSessionForRemoteEndpoint(tyrusWebSocket, null, Collections.emptyList(), new DebugContext());
        handler.close(1000, "TEST");
        Assert.assertEquals(0, endpoint.onCloseLatch.getCount());
    }

    @Test
    public void testServerRejectsUnmaskedFrame() {
        try {
            new ProtocolHandler(false, null).unframe(textFrame("hello", null));
            Assert.fail("Unmasked client to server frame was accepted");
        } catch (ProtocolException e) {
            // expected, RFC 6455 chapter 5.1
        }
    }

    @Test
    public void testServerAcceptsMaskedFrame() {
        Frame frame = new ProtocolHandler(false, null).unframe(textFrame("hello", 0x01020304));
        Assert.assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8), frame.getPayloadData());
    }

    @Test
    public void testClientRejectsMaskedFrame() {
        try {
            new ProtocolHandler(true, null).unframe(textFrame("hello", 0x01020304));
            Assert.fail("Masked server to client frame was accepted");
        } catch (ProtocolException e) {
            // expected, RFC 6455 chapter 5.1
        }
    }

    @Test
    public void testClientAcceptsUnmaskedFrame() {
        Frame frame = new ProtocolHandler(true, null).unframe(textFrame("hello", null));
        Assert.assertArrayEquals("hello".getBytes(StandardCharsets.UTF_8), frame.getPayloadData());
    }

    private static ByteBuffer textFrame(String payload, Integer maskingKey) {
        byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(2 + (maskingKey == null ? 0 : 4) + bytes.length);
        buffer.put((byte) 0x81); // FIN, text frame
        if (maskingKey == null) {
            buffer.put((byte) bytes.length);
            buffer.put(bytes);
        } else {
            buffer.put((byte) (0x80 | bytes.length));
            byte[] mask = {(byte) (maskingKey >> 24), (byte) (maskingKey >> 16), (byte) (maskingKey >> 8),
                    maskingKey.byteValue()};
            buffer.put(mask);
            for (int i = 0; i < bytes.length; i++) {
                buffer.put((byte) (bytes[i] ^ mask[i % 4]));
            }
        }
        buffer.flip();
        return buffer;
    }
}
