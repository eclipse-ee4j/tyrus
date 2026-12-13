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

import com.google.common.io.Files;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.junit.jupiter.api.function.ThrowingSupplier;
import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.Platform;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.chromium.ChromiumDriverLogLevel;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeDriverService;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxDriverLogLevel;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.firefox.FirefoxProfile;
import org.openqa.selenium.firefox.GeckoDriverService;
import org.openqa.selenium.safari.SafariDriver;
import org.opentest4j.AssertionFailedError;

import static java.util.logging.Level.INFO;


/**
 * @author mikc
 */
public class SeleniumToolkit {

    enum Browser {
        FIREFOX, EDGE, CHROME, SAFARI
    }

    private static final Logger LOG = Logger.getLogger(SeleniumToolkit.class.getCanonicalName());
    private static List<WebDriver> webDriverInstances = new CopyOnWriteArrayList<>();
    private WebDriver driver;
    private long sleepTime = 500;

    public SeleniumToolkit(Browser browser) {
        switch (browser) {
            case FIREFOX:
                setUpFirefox();
                break;
            case EDGE:
                setUpEdge();
                break;
            case CHROME:
                setUpChrome();
                break;
            case SAFARI:
                setUpSafari();
                break;
            default:

        }
    }

    public WebDriver getDriver() {
        return driver;
    }

    public static boolean onWindows() {
        return Platform.WINDOWS.is(Platform.getCurrent());
    }

    public static boolean onMac() {
        return Platform.MAC.is(Platform.getCurrent());
    }

    public static boolean safariPlatform() {
        return Platform.MAC.is(Platform.getCurrent());
    }

    private void commonBrowserSetup() {
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(10L));
        driver.manage().window().maximize();
        webDriverInstances.add(driver);
    }

    public void setUpSafari() {
        try {
            //System.setProperty("webdriver.safari.driver", getEnv("SAFARI_EXTENSION"));
            driver = new SafariDriver();
            commonBrowserSetup();
            LOG.log(INFO, "Safari Setup PASSED");
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        } finally {
            assert driver != null : "Driver is null";
        }
    }

    public void setUpChrome() {
        try {
            ChromeDriverService service = new ChromeDriverService.Builder().usingAnyFreePort().withLogOutput(System.err)
                .withLogLevel(ChromiumDriverLogLevel.INFO).build();
            service.start();
            LOG.log(INFO, "ChromeDriverService.URL: {0}", service.getUrl());
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--headless=new");
            options.addArguments("--window-size=1920,1080");
            driver = new ChromeDriver(service, options);
            commonBrowserSetup();
            LOG.log(INFO, "Chrome Setup PASSED");
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * See https://www.selenium.dev/documentation/webdriver/browsers/edge/
     */
    public void setUpEdge() {
        EdgeDriverService service = new EdgeDriverService.Builder().usingAnyFreePort().withLogOutput(System.err)
            .withLoglevel(ChromiumDriverLogLevel.INFO).build();
        EdgeOptions options = new EdgeOptions();
        options.addArguments("--headless=new", "--window-size=1920,1080");
        // required on linux at least
        options.addArguments("--no-sandbox", "--disable-dev-shm-usage");
        driver = new EdgeDriver(service, options);
        commonBrowserSetup();
        LOG.log(INFO, "EDGE Setup PASSED");
    }

    public void setUpFirefox() {
        GeckoDriverService service = new GeckoDriverService.Builder().usingAnyFreePort().withLogOutput(System.err)
            .withLogLevel(FirefoxDriverLogLevel.INFO).build();
        FirefoxProfile profile = new FirefoxProfile();
        profile.setPreference("network.proxy.type", 0);
        FirefoxOptions options = new FirefoxOptions(profile);
        // single dash is ok!
        options.addArguments("-headless");
        options.addArguments("--width=1920", "--height=1080");
        options.setLogLevel(FirefoxDriverLogLevel.TRACE);
        driver = new FirefoxDriver(service, options);
        commonBrowserSetup();
        LOG.log(INFO, "FF Setup PASSED");
    }

    /**
     * Takes screenshot of BUI. This is usually used if a test fails
     */
    public String takeScreenshot(WebDriver driver) {
        File scrFile = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
        //System.out.println("XXX:"+scrFile.getAbsolutePath());
        File parent = new File(System.getProperty("selenium.screenshot.dir", "."));
        if (!parent.exists()) {
            parent.mkdirs();
        }
        File dstFile = new File(parent, "testcase_" + LocalTime.now() + ".png");
        try {
            Files.copy(scrFile, dstFile);
            LOG.log(INFO, "Took screenshot into: {0}", dstFile);
        } catch (IOException ex) {
            LOG.log(Level.SEVERE, "Impossible to write into file " + dstFile, ex);
        }
        return dstFile.getName();
    }

    public void get(String url) throws InterruptedException {
        LOG.log(INFO, "GET {0}", url);
        driver.get(url);
        Thread.sleep(sleepTime);
        takeScreenshot(driver);
        LOG.log(INFO, "========BODY=======\n{0}\n=======================",
                   driver.findElement(By.tagName("body")).getText());
    }

    public void click(By by) throws Exception {
        WebElement el = driver.findElement(by);
        if (el == null) {
            throw new Exception("Can't find element: " + by.toString());
        }
        Thread.sleep(sleepTime);
        takeScreenshot(driver);
        el.click();
    }

    public void sendKeys(By by, String text) throws InterruptedException, Exception {
        WebElement el = driver.findElement(by);
        if (el == null) {
            throw new Exception("Can't find element: " + by.toString());
        }
        Thread.sleep(sleepTime);
        takeScreenshot(driver);
        el.clear();
        el.sendKeys(text);
    }

    public String bodyText() {
        return getTextByTagName("body");
    }

    public static void quit() {
        for (WebDriver driver : webDriverInstances) {
            driver.quit();
        }
    }

    public String getTextById(String id) {
        return driver.findElement(By.id(id)).getText();
    }

    public String getValue(By by) {
        return driver.findElement(by).getAttribute("value");
    }

    public String getTextByTagName(String name) {
        return driver.findElement(By.tagName(name)).getText();
    }

    /**
     * Swallows exceptions until deadline, then throws {@link AssertionFailedError}.
     */
    static <T> T assertWithDeadline(long timeoutInSeconds, ThrowingSupplier<T> action) {
        AssertionFailedError failure = new AssertionFailedError("Timed out after " + timeoutInSeconds + "s");
        Instant start = Instant.now();
        Instant deadline = start.plusSeconds(timeoutInSeconds);
        while (true) {
            try {
                T result = action.get();
                LOG.log(INFO, "Assertion passed after " + Duration.between(start, Instant.now()).toSeconds() + " s");
                return result;
            } catch (Throwable e) {
                failure.addSuppressed(e);
                if (Instant.now().isAfter(deadline)) {
                    throw failure;
                }
            }
        }
    }
}
