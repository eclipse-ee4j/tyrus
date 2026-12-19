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
import java.util.Map;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/**
 *
 */
public class DigestSchemeTest {

    @Test
    public void test() throws Exception {
        String header = "Digest realm=\"ws-realm\", domain=\"/e2e-digest-auth-test\", "
            + "nonce=\"AAABoj5RBgRifgszrPOtB45Ixho1vmlYunKLjY5gKPeEYfumSEVhxmZIeLGr+H1U\", "
            + "opaque=\"wF1conOiY1zzoStsz+FP1uMmDQ7wonWS3QDoEL9LnMU=\", stale=false, "
            + "algorithm=SHA-512-256, qop=\"auth\", charset=ISO8859-2, userhash=false";
        DigestScheme scheme = parse(header.substring("Digest ".length()));
        assertEquals("ws-realm", scheme.getRealm());
        assertEquals(false, scheme.isStale());
        assertEquals("AAABoj5RBgRifgszrPOtB45Ixho1vmlYunKLjY5gKPeEYfumSEVhxmZIeLGr+H1U", scheme.getNonce());
        assertEquals("wF1conOiY1zzoStsz+FP1uMmDQ7wonWS3QDoEL9LnMU=", scheme.getOpaque());
        assertEquals(QOP.AUTH, scheme.getQop());
        assertEquals(Algorithm.SHA_512_256, scheme.getAlgorithm());
        assertEquals(Charset.forName("ISO8859-2"), scheme.getCharset());
        assertEquals(0, scheme.getNc());
    }

    @Test
    public void minimalChallengeLikeJetty12_1_9() throws Exception {
        // no opaque, no charset
        DigestScheme s = parse("realm=\"ws-realm\", domain=\"/e2e-digest-auth-test\", "
                + "nonce=\"Mza3DkOd7nOa73+IzAHDOUQQWBHcgLRx\", algorithm=MD5, qop=\"auth\", stale=false");
        assertNull(s.getOpaque());
        assertEquals(Algorithm.MD5, s.getAlgorithm());
    }

    @Test
    public void defaultsWhenOptionalParametersAreMissing() throws Exception {
        DigestScheme s = parse("realm=\"r\", nonce=\"n\"");   // RFC 2069-style, no qop/algorithm
        assertEquals(Algorithm.SHA_256, s.getAlgorithm());
        assertEquals(QOP.UNSPECIFIED, s.getQop());
    }

    @Test
    public void qopListPicksAuth() throws Exception {
        assertEquals(QOP.AUTH, parse("realm=\"r\", nonce=\"n\", qop=\"auth,auth-int\"").getQop());
    }

    @Test
    public void namesAndTokensAreCaseInsensitive() throws Exception {
        assertEquals(Algorithm.SHA_256, parse("REALM=\"r\", nonce=\"n\", Algorithm=sha-256").getAlgorithm());
    }

    @Test
    public void quotedPairAndCommaInsideQuotes() throws Exception {
        assertEquals("a, \"b\"", parse("realm=\"a, \\\"b\\\"\", nonce=\"n\"").getRealm());
    }

    @Test(expected = AuthenticationException.class)
    public void unknownAlgorithmFailsClearly() throws Exception {
        parse("realm=\"r\", nonce=\"n\", algorithm=FOO");
    }

    @Test(expected = AuthenticationException.class)
    public void userhashTrueIsRejectedUnlessImplemented() throws Exception {
        parse("realm=\"r\", nonce=\"n\", userhash=true");
    }

    private static DigestScheme parse(String params) throws Exception {
        return DigestScheme.parseParams(params);
    }
}
