package com.devops.parallel;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.Point;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.WebDriverException;

public class DriverFactory {
    private static final ThreadLocal<WebDriver> driverThread = new ThreadLocal<>();
    // change if your Brave is installed elsewhere:
    private static final String BRAVE_PATH = "C:\\Program Files\\BraveSoftware\\Brave-Browser\\Application\\brave.exe";

    public static void preSetupDrivers() {
        // Call this once before tests to avoid runtime driver download blocking
        WebDriverManager.chromedriver().setup();
    }

    public static void createDriver(String browser) {
        WebDriver driver;
        try {
            // compute half-screen width and height
            java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            int halfWidth = Math.max(640, screen.width / 2); // min width 640
            int height = Math.max(720, screen.height - 120);

            if ("brave".equalsIgnoreCase(browser)) {
                WebDriverManager.chromedriver().setup();
                ChromeOptions braveOptions = baseChromeOptions();
                braveOptions.setBinary(BRAVE_PATH);
                driver = new ChromeDriver(braveOptions);
                // position on right half
                driver.manage().window().setPosition(new Point(halfWidth, 0));
                driver.manage().window().setSize(new Dimension(halfWidth, height));
            } else { // default -> chrome
                WebDriverManager.chromedriver().setup();
                ChromeOptions chromeOptions = baseChromeOptions();
                driver = new ChromeDriver(chromeOptions);
                // position on left half
                driver.manage().window().setPosition(new Point(0, 0));
                driver.manage().window().setSize(new Dimension(halfWidth, height));
            }

            driverThread.set(driver);
        } catch (WebDriverException e) {
            throw new RuntimeException("Failed to start browser " + browser + ": " + e.getMessage(), e);
        }
    }

    private static ChromeOptions baseChromeOptions() {
        ChromeOptions options = new ChromeOptions();
        // reduce automation fingerprint and disable things that may close session/popups
        options.addArguments("--disable-gpu");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-extensions");
        options.addArguments("--disable-popup-blocking");
        options.addArguments("--start-maximized");
        options.addArguments("--remote-allow-origins=*");
        options.setExperimentalOption("excludeSwitches", new String[]{"enable-automation"});
        options.setExperimentalOption("useAutomationExtension", false);
        // disable the "Chrome is being controlled by automated test software" infobar where possible:
        options.addArguments("--disable-blink-features=AutomationControlled");
        // accept insecure certs if any
        options.setAcceptInsecureCerts(true);
        return options;
    }

    public static WebDriver getDriver() {
        return driverThread.get();
    }

    // keep browsers open for manual inspection — quit manually if needed
    public static void quitDriver() {
        // intentionally empty
    }
}
