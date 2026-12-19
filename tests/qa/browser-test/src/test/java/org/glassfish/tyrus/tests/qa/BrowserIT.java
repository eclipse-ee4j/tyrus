/*
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 * Copyright (c) 2011, 2023 Oracle and/or its affiliates. All rights reserved.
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

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import org.glassfish.tyrus.tests.qa.SeleniumToolkit.Browser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

import static java.util.logging.Level.INFO;

/**
 * @author Michal Čonos
 */
@DisabledIfSystemProperty(named = "disableBrowserIT", matches = "true")
public class BrowserIT {

    private static final Logger LOG = Logger.getLogger(BrowserIT.class.getCanonicalName());
    private static Browser browser;

    @BeforeAll
    public static void selectBrowser() {
        browser = Browser.valueOf(System.getProperty("selenium.browser", "CHROME"));
    }

    @AfterEach
    public void cleanup() {
        SeleniumToolkit.quit();
    }

    @Test
    public void clientHandShake() throws Exception {
        simpleClientHandShake(browser);
    }

    @Test
    public void clientChat() throws Exception {
        clientChat(browser);
    }

    @Test
    public void clientChatWithTwoUsers() throws Exception {
        twoClientsChat(browser, browser);
    }

    @Test
    public void clientChatWith100Users() throws Exception {
        chatScalabitlity(browser);
    }

    @Test
    public void clientAuction() throws Exception {
        auctionTest(browser);
    }

    private void simpleClientHandShake(SeleniumToolkit.Browser browser) throws Exception {
        LOG.log(INFO, "===============testSimpleClientHandshake===============");
        TestScenarios ts = new TestScenarios(new SeleniumToolkit(browser));
        ts.testSimpleHandshake();
        LOG.log(INFO, "========================================================");
    }

    private void clientChat(SeleniumToolkit.Browser browser) throws Exception {
        LOG.log(INFO, "============testClientChatApp=================");
        TestScenarios ts = new TestScenarios(new SeleniumToolkit(browser));
        ts.testChatSample();
        LOG.log(INFO, "==================================================");
    }

    private void twoClientsChat(SeleniumToolkit.Browser alice, SeleniumToolkit.Browser bob) throws Exception {
        LOG.log(INFO, "============testClientChatWithTwoUsers=================");
        SeleniumToolkit aliceBrowser = new SeleniumToolkit(alice);
        SeleniumToolkit bobBrowser = new SeleniumToolkit(bob);
        TestScenarios ts = new TestScenarios(aliceBrowser, bobBrowser);
        ts.testChatSampleWithTwoUsers();
        LOG.log(INFO, "==============================================================");
    }

    private void chatScalabitlity(SeleniumToolkit.Browser browser) throws Exception {
        LOG.log(INFO, "=============testScalabilityWith" + TestScenarios.MAX_CHAT_CLIENTS
                + "Users===============================");
        List<SeleniumToolkit> toolkits = new ArrayList<>();
        // Launch 100 browsers
        for (int idx = 0; idx < TestScenarios.MAX_CHAT_CLIENTS; idx++) {
            toolkits.add(new SeleniumToolkit(browser));
        }
        TestScenarios ts = new TestScenarios(toolkits.toArray(new SeleniumToolkit[toolkits.size()]));
        ts.testChatSampleWith100Users();
        LOG.log(INFO, "==============================================================");
    }

    private void auctionTest(SeleniumToolkit.Browser browser) throws Exception {
        LOG.log(INFO, "============testClientAuction=================");
        TestScenarios ts = new TestScenarios(new SeleniumToolkit(browser));
        ts.testAuctionSample();
        LOG.log(INFO, "=====================================================");
    }
}
