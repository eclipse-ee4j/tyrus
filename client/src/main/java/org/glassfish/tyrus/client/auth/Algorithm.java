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

enum Algorithm {
    MD5("MD5", "MD5", false),
    MD5_SESS("MD5-sess", "MD5", true),
    SHA_256("SHA-256", "SHA-256", false),
    SHA_256_SESS("SHA-256-sess", "SHA-256", true),
    SHA_512_256("SHA-512-256", "SHA-512/256", false),
    SHA_512_256_SESS("SHA-512-256-sess", "SHA-512/256", true);

    // value in the header
    private final String token;
    // MessageDigest name
    private final String jcaName;
    private final boolean session;

    Algorithm(String token, String jcaName, boolean session) {
        this.token = token;
        this.jcaName = jcaName;
        this.session = session;
    }

    public String getToken() {
        return token;
    }

    public String getJcaName() {
        return jcaName;
    }

    public boolean isSession() {
        return this.session;
    }

    @Override
    public String toString() {
        return token;
    }

    public static Algorithm parse(String val) throws AuthenticationException {
        if (val == null || val.isBlank()) {
            return SHA_256;
        }
        val = val.trim();
        for (Algorithm alg : Algorithm.values()) {
            if (val.contains(alg.token) || val.contains(alg.token.toLowerCase())) {
                return alg;
            }
        }
        throw new AuthenticationException("Unknown algorithm: " + val);
    }
}
