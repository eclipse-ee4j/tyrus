/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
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

import java.io.Reader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.websocket.MessageHandler;

import org.junit.Assert;
import org.junit.Test;

public class ReaderBufferTest {

    // one java char, three bytes in UTF-8
    private static final String THREE_BYTE_CHAR = "\u0800";

    @Test
    public void testBufferSizeIsCountedInBytes() {
        final ExecutorService executorService = Executors.newSingleThreadExecutor();
        try {
            ReaderBuffer buffer = new ReaderBuffer(executorService);
            buffer.setMessageHandler(new MessageHandler.Whole<Reader>() {
                @Override
                public void onMessage(Reader message) {
                }
            });
            buffer.resetBuffer(6);

            buffer.appendMessagePart(THREE_BYTE_CHAR, false);
            buffer.appendMessagePart(THREE_BYTE_CHAR, false);

            try {
                buffer.appendMessagePart(THREE_BYTE_CHAR, true);
                Assert.fail("MessageTooBigException expected, the buffered message is 9 bytes long");
            } catch (MessageTooBigException expected) {
                // expected
            }
        } finally {
            executorService.shutdownNow();
        }
    }
}
