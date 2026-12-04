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

package org.glassfish.tyrus.client.auth;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Digest scheme POJO
 */
final class DigestScheme {

    private final String realm;
    private final String nonce;
    private final String opaque;
    private final Algorithm algorithm;
    private final QOP qop;
    private final boolean stale;
    private final Charset charset;
    private volatile int nc;

    private DigestScheme(String realm,
                 String nonce,
                 String opaque,
                 QOP qop,
                 Algorithm algorithm,
                 Charset charset,
                 boolean stale) {
        this.realm = realm;
        this.nonce = nonce;
        this.opaque = opaque;
        this.qop = qop;
        this.algorithm = algorithm;
        this.stale = stale;
        this.charset = charset;
        this.nc = 0;
    }

    public int incrementCounter() {
        return ++nc;
    }

    public String getNonce() {
        return nonce;
    }

    public String getRealm() {
        return realm;
    }

    public String getOpaque() {
        return opaque;
    }

    public Algorithm getAlgorithm() {
        return algorithm;
    }

    public QOP getQop() {
        return qop;
    }

    public Charset getCharset() {
        return charset;
    }

    public boolean isStale() {
        return stale;
    }

    public int getNc() {
        return nc;
    }

    static DigestScheme parseParams(String s) throws AuthenticationException {
        final Map<String, String> params = new LinkedHashMap<>();
        final int n = s.length();
        int i = 0;
        while (i < n) {
            while (i < n && (s.charAt(i) == ' ' || s.charAt(i) == ',')) {
                i++;
            }
            final int keyStart = i;
            while (i < n && s.charAt(i) != '=' && s.charAt(i) != ',') {
                i++;
            }
            if (i >= n || s.charAt(i) != '=') {
                break;
            }
            final String key = s.substring(keyStart, i).trim().toLowerCase(Locale.ROOT);
            i++; // skip '='
            while (i < n && s.charAt(i) == ' ') {
                i++;
            }

            final String value;
            if (i < n && s.charAt(i) == '"') {
                i++; // opening quote
                final StringBuilder sb = new StringBuilder();
                while (i < n && s.charAt(i) != '"') {
                    if (s.charAt(i) == '\\' && i + 1 < n) {
                        i++; // quoted-pair
                    }
                    sb.append(s.charAt(i++));
                }
                i++; // closing quote
                value = sb.toString();
            } else {
                final int valueStart = i;
                while (i < n && s.charAt(i) != ',') {
                    i++;
                }
                value = s.substring(valueStart, i).trim();
            }
            params.put(key, value);
        }
        QOP qop = QOP.UNSPECIFIED;
        String realm = null;
        String nonce = null;
        String opaque = null;
        Charset charset = StandardCharsets.UTF_8;
        boolean stale = false;
        Algorithm algorithm = Algorithm.SHA_256;
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            System.err.println("key=" + key + ", val=" + val);
            if (key.equals("qop")) {
                qop = QOP.parse(val);
            } else if (key.equals("realm")) {
                realm = val;
            } else if (key.equals("nonce")) {
                nonce = val;
            } else if (key.equals("opaque")) {
                opaque = val;
            } else if (key.equals("charset")) {
                charset = Charset.forName(val);
            } else if (key.equals("stale")) {
                stale = Boolean.parseBoolean(val);
            } else if (key.equals("algorithm")) {
                algorithm = Algorithm.parse(val);
            } else if (key.equals("userhash")) {
                if ("true".equals(val)) {
                    throw new AuthenticationException("userhash is not supported yet.");
                }
            }
        }

        return new DigestScheme(realm, nonce, opaque, qop, algorithm, charset, stale);
    }
}
