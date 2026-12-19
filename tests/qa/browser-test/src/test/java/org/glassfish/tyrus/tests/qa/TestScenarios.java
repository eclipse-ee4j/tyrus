/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2011, 2017 Oracle and/or its affiliates. All rights reserved.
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

package org.glassfish.tyrus.tests.qa;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;

import static org.glassfish.tyrus.tests.qa.SeleniumToolkit.assertWithDeadline;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.text.StringContainsInOrder.stringContainsInOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Michal Čonos
 */
public class TestScenarios {

    class ChatSample {
        private final String CHAT_CONTEXT_PATH = "/sample-chat";

        SeleniumToolkit session;

        public ChatSample(SeleniumToolkit session) {
            this.session = session;
        }

        void login(String user) throws InterruptedException, Exception {
            // Get the URI of sample-chat application
            session.get(getURI(CHAT_CONTEXT_PATH).toString());
            // Login as user mikc
            session.click(By.id("LoginButtonID"));
            session.getDriver().switchTo().alert().sendKeys(user);
            Thread.sleep(2000);
            session.getDriver().switchTo().alert().accept();
        }

        void logout() throws Exception {
            session.click(By.id("LoginButtonID"));
        }

        void sendMessage(String message) throws Exception {
            session.sendKeys(By.id("chatMessageTextID"), message);
            // Send the message
            session.click(By.id("SendChatButtonID"));
        }

        String getChatWindowText() {
            return session.getTextById("chatTranscriptID");
        }

        String getChatUsersWindowText() {
            return session.getTextById("userListID");
        }
    }

    class AuctionSample {
        private static final String AUCTION_CONTEXT_PATH = "/sample-auction";
        public static final int AUCTION_TIMEOUT = 2000;

        SeleniumToolkit session;
        JavascriptExecutor js;

        public AuctionSample(SeleniumToolkit session) {
            this.session = session;
            js = (JavascriptExecutor) session.getDriver();
        }

        void login(String user) throws InterruptedException, Exception {
            session.get(getURI(AUCTION_CONTEXT_PATH).toString());
            session.sendKeys(By.id("loginID"), user);
            session.click(By.id("loginButtonID"));
        }

        void chooseAuction(String item) throws Exception {
            session.click(By.xpath("//option[text()='" + item + "']"));
            session.click(By.id("selectButtonID"));
        }

        private String jsValue(String id) {
            return String.valueOf(js.executeScript("return document.getElementById('" + id + "').value"));
        }

        String getAuctionStatus() {
            return jsValue("startTimeID");

        }

        Float getItemCurrentPrice() {
            return Float.valueOf(jsValue("currentPriceID"));
        }

        String getAuctionRemainingTime() {
            return jsValue("remainingTimeID");
        }

        void bidOnItem(Float howMuch) throws InterruptedException, Exception {
            session.sendKeys(By.id("bidID"), String.valueOf(howMuch.floatValue()));
            session.click(By.id("sendBidID"));
        }

        void exit() throws Exception {
            session.click(By.id("backButtonID"));
        }


    }

    private final String DEFAULT_HOST = "localhost";
    private final int DEFAULT_INSTANCE_PORT = 18025;
    private final String HANDSHAKE_CONTEXT_PATH = "/browser-test";
    static final int MAX_CHAT_CLIENTS = 20;

    SeleniumToolkit toolkit = null;
    List<SeleniumToolkit> toolkits = new CopyOnWriteArrayList<>();

    public TestScenarios(SeleniumToolkit toolkit) {
        this.toolkit = toolkit;
        toolkits.add(toolkit);
    }

    public TestScenarios(SeleniumToolkit... toolKits) {
        if (toolKits.length <= 0) {
            throw new IllegalArgumentException("toolkits array has zero length!");
        }
        for (SeleniumToolkit tool : toolKits) {
            toolkits.add(tool);
        }
        this.toolkit = toolkits.get(0);
    }

    public boolean numOfClientsGreaterThan(int n) {
        return toolkits.size() >= n;
    }

    public boolean hasOneClient() {
        return toolkits.size() == 1;
    }

    public boolean hasAtLeastTwoClients() {
        return numOfClientsGreaterThan(2);
    }

    public boolean hasAtLeastOneClient() {
        return numOfClientsGreaterThan(1);
    }

    private String getHost() {
        final String host = System.getProperty("tyrus.test.host");
        if (host != null) {
            return host;
        }
        return DEFAULT_HOST;
    }

    private int getPort() {
        final String port = System.getProperty("tyrus.test.port");
        if (port != null) {
            try {
                return Integer.parseInt(port);
            } catch (NumberFormatException nfe) {
                // do nothing
            }
        }
        return DEFAULT_INSTANCE_PORT;
    }

    private URI getURI(String ctx) {
        try {
            return new URI("http", null, getHost(), getPort(), ctx, null, null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    public void testSimpleHandshake() throws Exception {
        assertTrue(hasAtLeastOneClient(), "we need at least one client connecting");
        toolkit.get(getURI(HANDSHAKE_CONTEXT_PATH).toString() + "/reset.jsp");
        toolkit.get(getURI(HANDSHAKE_CONTEXT_PATH).toString() + "/status.jsp");
        assertEquals("Status: NONE", toolkit.bodyText(), "Status NONE after deployment/reset");
        // Now change the ConnState
        toolkit.get(getURI(HANDSHAKE_CONTEXT_PATH).toString());
        toolkit.click(By.id("startTransferButton"));
        assertWithDeadline(10L, () -> {
                toolkit.get(getURI(HANDSHAKE_CONTEXT_PATH).toString() + "/status.jsp");
                assertEquals("Status: BROWSER_OKAY", toolkit.bodyText(), "Status BROWSER_OKAY after test");
                return null;
            });
    }

    public void testChatSample() throws InterruptedException, Exception {
        assertTrue(hasAtLeastOneClient(), "we need at least one client connecting");
        ChatSample session = new ChatSample(toolkit);
        session.login("Sam");
        session.sendMessage("Hello guys");
        // check we get what we wanted
        assertThat("We got the message from the client", session.getChatWindowText(), stringContainsInOrder("Hello guys"));
        assertThat("User shown in the user-list window", session.getChatUsersWindowText(), stringContainsInOrder("Sam"));
        session.logout();
        Thread.sleep(2000);
    }

    public void testChatSampleWithTwoUsers() throws InterruptedException, Exception {
        assertTrue(hasAtLeastOneClient(), "we need at least one client connecting");
        ChatSample aliceSession = new ChatSample(toolkits.get(0));
        ChatSample bobSession = new ChatSample(toolkits.get(1));
        aliceSession.login("Alice");
        aliceSession.sendMessage("Hello guys");
        bobSession.login("Bob");
        bobSession.sendMessage("Hi Alice");
        // now both users must see ``Hi from Alice''
        assertThat("Alice sees Hi from Alice", aliceSession.getChatWindowText(), stringContainsInOrder("Hi Alice"));
        assertThat("Bob sees Hi from Alice", bobSession.getChatWindowText(), stringContainsInOrder("Hi Alice"));
        // both users must see themselves
        assertThat("Alice sees Bob", aliceSession.getChatUsersWindowText(), stringContainsInOrder("Bob"));
        assertThat("Alice sees herself", aliceSession.getChatUsersWindowText(), stringContainsInOrder("Alice"));
        assertThat("Bob sees Alice", bobSession.getChatUsersWindowText(), stringContainsInOrder("Alice"));
        assertThat("Bob sees himself", bobSession.getChatUsersWindowText(), stringContainsInOrder("Bob"));
        bobSession.logout();
        assertThat("Alice doesn't see Bob anymore", aliceSession.getChatUsersWindowText(), not(stringContainsInOrder("Bob")));
        aliceSession.logout();
    }

    public void testChatSampleWith100Users() throws InterruptedException, Exception {
        assertTrue(numOfClientsGreaterThan(MAX_CHAT_CLIENTS), "Need 100 clients");
        List<ChatSample> sessions = new ArrayList<ChatSample>(MAX_CHAT_CLIENTS);
        // Login and send some text
        for (int idx = 0; idx < MAX_CHAT_CLIENTS; idx++) {
            sessions.add(new ChatSample(toolkits.get(idx)));
            sessions.get(idx).login("User" + idx);
            sessions.get(idx).sendMessage("Hi from User" + idx);
        }
        // Verify All users in user window by some user
        for (int idx = 0; idx < MAX_CHAT_CLIENTS; idx++) {
            assertThat("User" + idx + " seen by User50", sessions.get(MAX_CHAT_CLIENTS / 2).getChatUsersWindowText(),
                stringContainsInOrder("User" + idx));

        }
        for (int idx = MAX_CHAT_CLIENTS / 4; idx < MAX_CHAT_CLIENTS; idx++) {
            assertThat("Hi from User" + idx + " seen by User25", sessions.get(MAX_CHAT_CLIENTS / 4).getChatWindowText(),
                stringContainsInOrder("Hi from User" + idx));
        }
        //Logout
        for (int idx = 0; idx < MAX_CHAT_CLIENTS; idx++) {
            sessions.get(idx).logout();
        }
    }

    public void testAuctionSample() throws InterruptedException, Exception {
        assertTrue(hasAtLeastOneClient(), "we need at least one client connecting");
        AuctionSample session = new AuctionSample(toolkit);
        session.login("Richard");
        session.chooseAuction("Omega");
        Thread.sleep(AuctionSample.AUCTION_TIMEOUT);
        assertEquals("Auction Started", session.getAuctionStatus());
        Float bid = 10.0f + session.getItemCurrentPrice();
        session.bidOnItem(bid);
        Float newPrice = session.getItemCurrentPrice();
        assertEquals(bid, newPrice, "New bid accepted");
        session.exit();
    }

}
