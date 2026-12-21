/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2021, 2024 Oracle and/or its affiliates. All rights reserved.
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

/**
 * Tyrus Client Module
 */
module org.glassfish.tyrus.client {
    requires java.logging;

    requires jakarta.websocket.client;

    requires transitive org.glassfish.tyrus.core;
    requires org.glassfish.tyrus.spi;

    exports org.glassfish.tyrus.client;
    exports org.glassfish.tyrus.client.auth;
    exports org.glassfish.tyrus.client.exception;

    opens org.glassfish.tyrus.client to
          org.glassfish.tyrus.ext.extension.deflate,
          org.glassfish.tyrus.ext.monitoring.jmx;
}
