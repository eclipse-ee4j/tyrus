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

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.System.Logger;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static java.lang.System.Logger.Level.DEBUG;
import static java.lang.System.Logger.Level.INFO;
import static java.lang.System.Logger.Level.WARNING;

/**
 * Minimal WebSocket echo server (RFC 6455) based only on JDK classes.
 * <p>
 * It deliberately does not use Tyrus or any other WebSocket library, so the only Tyrus classes on the
 * test classpath are those inside the bundle under test. Fragmented messages are not supported,
 * which is enough for short test messages.
 */
public final class EchoServer implements Closeable {
    private static final Logger LOG = System.getLogger(EchoServer.class.getName());

    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";

    private final ServerSocket server;

    EchoServer() throws IOException {
        this.server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread acceptor = new Thread(this::acceptLoop, "echo-server-accept");
        acceptor.setDaemon(true);
        acceptor.start();
        LOG.log(INFO, "Echo server started: " + acceptor);
    }

    int port() {
        return server.getLocalPort();
    }

    @Override
    public void close() throws IOException {
        server.close();
    }

    private void acceptLoop() {
        try {
            while (true) {
                Socket socket = server.accept();
                LOG.log(INFO, "Accepted socket: " + socket);
                Thread handler = new Thread(() -> serveQuietly(socket), "echo-server-connection");
                handler.setDaemon(true);
                handler.start();
            }
        } catch (Exception e) {
            LOG.log(DEBUG, "The accept loop stopped because of an exception!", e);
        }
    }

    private void serveQuietly(Socket socket) {
        try (socket) {
            serve(socket);
        } catch (IOException e) {
            LOG.log(WARNING, "The accept loop stopped because of an exception!", e);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void serve(Socket socket) throws Exception {
        LOG.log(INFO, "serve(socket={0})", socket);
        InputStream in = new BufferedInputStream(socket.getInputStream());
        OutputStream out = socket.getOutputStream();

        String key = null;
        String line;
        while (!(line = readLine(in)).isEmpty()) {
            if (line.regionMatches(true, 0, "Sec-WebSocket-Key:", 0, 18)) {
                key = line.substring(18).trim();
            }
        }
        if (key == null) {
            throw new IOException("Not a WebSocket handshake");
        }
        byte[] sha1 = MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.ISO_8859_1));
        String response = "HTTP/1.1 101 Switching Protocols\r\n"
                + "Upgrade: websocket\r\n"
                + "Connection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + Base64.getEncoder().encodeToString(sha1) + "\r\n\r\n";
        out.write(response.getBytes(StandardCharsets.ISO_8859_1));
        out.flush();

        DataInputStream data = new DataInputStream(in);
        while (true) {
            int b0 = data.read();
            if (b0 == -1) {
                return;
            }
            int opcode = b0 & 0x0F;
            int b1 = data.readUnsignedByte();
            boolean masked = (b1 & 0x80) != 0;
            long length = b1 & 0x7F;
            if (length == 126) {
                length = data.readUnsignedShort();
            } else if (length == 127) {
                length = data.readLong();
            }
            byte[] mask = new byte[4];
            if (masked) {
                data.readFully(mask);
            }
            byte[] payload = new byte[(int) length];
            data.readFully(payload);
            if (masked) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] ^= mask[i % 4];
                }
            }
            switch (opcode) {
                case 0x1, 0x2 -> writeFrame(out, opcode, payload);   // text, binary: echo
                case 0x9 -> writeFrame(out, 0xA, payload);           // ping -> pong
                case 0x8 -> {                                        // close: confirm and finish
                    writeFrame(out, 0x8, payload);
                    return;
                }
                default -> { }
            }
        }
    }

    private static void writeFrame(OutputStream out, int opcode, byte[] payload) throws IOException {
        out.write(0x80 | opcode);
        if (payload.length < 126) {
            out.write(payload.length);
        } else if (payload.length <= 0xFFFF) {
            out.write(126);
            out.write(payload.length >> 8);
            out.write(payload.length & 0xFF);
        } else {
            throw new IOException("Test server supports payloads up to 64 KB only");
        }
        out.write(payload);
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') {
                return sb.toString();
            }
            if (c != '\r') {
                sb.append((char) c);
            }
        }
        throw new EOFException();
    }
}
