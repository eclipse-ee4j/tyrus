/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2013, 2017 Oracle and/or its affiliates. All rights reserved.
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

import java.io.IOException;
import java.net.URI;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.logging.Logger;

import org.glassfish.tyrus.core.l10n.LocalizationMessages;

import static org.glassfish.tyrus.client.auth.AuthConfig.CHARACTER_SET;

/**
 * Generates a value of {@code Authorization} header of HTTP request for Digest Http Authentication scheme (RFC 2617).
 *
 * @author raphael.jolivet@gmail.com
 * @author Stefan Katerkamp (stefan@katerkamp.de)
 * @author Miroslav Fuksa
 * @author Ondrej Kosatka
 */
final class DigestAuthenticator extends Authenticator {
    private static final Logger LOG = Logger.getLogger(DigestAuthenticator.class.getName());

    private static final char[] HEX_ARRAY =
            {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};
    private static final int CLIENT_NONCE_BYTE_COUNT = 4;

    private SecureRandom randomGenerator;

    DigestAuthenticator() {
        try {
            randomGenerator = SecureRandom.getInstance("SHA1PRNG");
        } catch (NoSuchAlgorithmException e) {
            LOG.config(LocalizationMessages.AUTHENTICATION_DIGEST_NO_SUCH_ALG());
        }
    }

    @Override
    public String generateAuthorizationHeader(final URI uri, final String wwwAuthenticateHeader,
                                              final Credentials credentials) throws AuthenticationException {
        if (credentials == null) {
            throw new AuthenticationException(LocalizationMessages.AUTHENTICATION_CREDENTIALS_MISSING());
        }
        DigestScheme digestScheme = parseAuthHeaders(wwwAuthenticateHeader);
        if (digestScheme == null) {
            throw new AuthenticationException(LocalizationMessages.AUTHENTICATION_CREATE_AUTH_HEADER_FAILED());
        }

        return createNextAuthToken(digestScheme, requestTarget(uri), credentials);
    }

    private static String requestTarget(final URI uri) {
        final String path = (uri.getRawPath() == null || uri.getRawPath().isEmpty()) ? "/" : uri.getRawPath();
        return uri.getRawQuery() == null ? path : path + "?" + uri.getRawQuery();
    }

    /**
     * Parse digest header.
     *
     * @param authHeader value of {@code WWW-Authenticate} header
     * @return DigestScheme or {@code null} if no digest header exists.
     * @throws AuthenticationException
     */
    private DigestScheme parseAuthHeaders(final String authHeader) throws AuthenticationException {

        if (authHeader == null) {
            return null;
        }

        String[] parts = authHeader.trim().split("\\s+", 2);

        if (parts.length != 2) {
            return null;
        }
        if (!parts[0].toLowerCase().equals("digest")) {
            return null;
        }
        return DigestScheme.parseParams(parts[1]);
    }

    /**
     * Creates digest string including counter.
     *
     * @param ds  DigestScheme instance
     * @param uri client request uri
     * @return digest authentication token string
     * @throws AuthenticationException if auth hash fails
     */
    private String createNextAuthToken(final DigestScheme ds, final String uri, final Credentials credentials)
        throws AuthenticationException {
        final Algorithm alg = ds.getAlgorithm();
        final Charset cs = ds.getCharset();
        final String username = credentials.getUsername();
        final String password = new String(credentials.getPassword(), cs);
        final boolean qopSpecified = !ds.getQop().equals(QOP.UNSPECIFIED);

        final StringBuilder sb = new StringBuilder(200);
        sb.append("Digest ");
        append(sb, "username", username);
        append(sb, "realm", ds.getRealm());
        append(sb, "nonce", ds.getNonce());
        append(sb, "opaque", ds.getOpaque());
        append(sb, "algorithm", alg.getToken(), false);
        append(sb, "qop", ds.getQop().toString(), false);
        append(sb, "uri", uri);

        final String cnonce = (qopSpecified || alg.isSession()) ? randomBytes(CLIENT_NONCE_BYTE_COUNT) : null;

        String ha1 = hash(alg, cs, username, ds.getRealm(), password);
        if (alg.isSession()) {
            ha1 = hash(alg, cs, ha1, ds.getNonce(), cnonce);
        }
        final String ha2 = hash(alg, cs, "GET", uri);

        final String response;
        if (qopSpecified) {
            final String nc = String.format("%08x", ds.incrementCounter());
            append(sb, "cnonce", cnonce);
            append(sb, "nc", nc, false);
            response = hash(alg, cs, ha1, ds.getNonce(), nc, cnonce, ds.getQop().toString(), ha2);
        } else {
            response = hash(alg, cs, ha1, ds.getNonce(), ha2);
        }
        append(sb, "response", response);
        return sb.toString();
    }

    /**
     * Append comma separated key=value token
     *
     * @param sb       string builder instance
     * @param key      key string
     * @param value    value string
     * @param useQuote true if value needs to be enclosed in quotes
     */
    private static void append(StringBuilder sb, String key, String value, boolean useQuote) {

        if (value == null) {
            return;
        }
        if (sb.length() > 0) {
            if (sb.charAt(sb.length() - 1) != ' ') {
                sb.append(", ");
            }
        }
        sb.append(key);
        sb.append('=');
        if (useQuote) {
            sb.append('"');
        }
        sb.append(value);
        if (useQuote) {
            sb.append('"');
        }
    }

    /**
     * Append comma separated key=value token. The value gets enclosed in quotes.
     *
     * @param sb    string builder instance
     * @param key   key string
     * @param value value string
     */
    private static void append(StringBuilder sb, String key, String value) {
        append(sb, key, value, true);
    }

    /**
     * Convert bytes array to hex string.
     *
     * @param bytes array of bytes
     * @return hex string
     */
    private static String bytesToHex(byte[] bytes) {
        char[] hexChars = new char[bytes.length * 2];
        int v;
        for (int j = 0; j < bytes.length; j++) {
            v = bytes[j] & 0xFF;
            hexChars[j * 2] = HEX_ARRAY[v >>> 4];
            hexChars[j * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars);
    }

    private static String hash(Algorithm alg, Charset cs, String... parts) throws AuthenticationException {
        try {
            MessageDigest md = MessageDigest.getInstance(alg.getJcaName());
            byte[] d = md.digest(String.join(":", parts).getBytes(cs));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString(); // lowercase hex, as the RFC requires
        } catch (NoSuchAlgorithmException e) {
            throw new AuthenticationException("Unsupported digest algorithm: " + alg);
        }
    }

    /**
     * Generate a random sequence of bytes and return its hex representation
     *
     * @param nbBytes number of bytes to generate
     * @return hex string
     */
    private String randomBytes(int nbBytes) {
        byte[] bytes = new byte[nbBytes];
        randomGenerator.nextBytes(bytes);
        return bytesToHex(bytes);
    }
}
