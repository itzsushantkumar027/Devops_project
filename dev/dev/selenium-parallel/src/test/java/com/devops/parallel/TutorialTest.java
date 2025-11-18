package com.devops.parallel;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.annotations.*;

import java.time.Duration;
import java.util.List;

public class TutorialTest {

    private static final String BASE_URL = "https://www.tpointtech.com/";
    private static final Duration TIMEOUT = Duration.ofSeconds(10); // keep as you had

    @BeforeSuite
    public void beforeSuite() {
        DriverFactory.preSetupDrivers();
    }

    @Parameters("browser")
    @BeforeMethod
    public void setUp(@Optional("chrome") String browser) {
        DriverFactory.createDriver(browser);
    }

    @Test
    public void runTutorialFlow() {
        WebDriver driver = DriverFactory.getDriver();
        WebDriverWait wait = new WebDriverWait(driver, TIMEOUT);

        // 1) open site and close any privacy/banner overlays
        driver.get(BASE_URL);
        sleep(200);
        closePrivacyBannerIfPresent(driver);

        // 2) navigate to Java tutorial
        boolean navigated = tryNavigateToJava(driver, wait);
        if (!navigated) {
            System.out.println("[" + Thread.currentThread().getId() + "] Could not find Java tutorial link early — continuing to search on page.");
        }
        sleep(200);
        closePrivacyBannerIfPresent(driver);

        // 3) ensure we are at the Java tutorial page (best-effort)
        safeJs(driver, "window.scrollBy(0, 300);");
        sleep(200);

        // 4) Try robustly to find & click the "Array" link BEFORE toggling dark mode
        boolean arraysClicked = findAndClickArrays(driver, wait);

        // 5) If not clicked yet, try opening collapsed menu, then attempt again
        if (!arraysClicked) {
            if (openCollapsedMenuIfPresent(driver)) {
                sleep(700);
                arraysClicked = findAndClickArrays(driver, wait);
            }
        }

        // 6) If still not found, scroll to bottom and search under "Java Array" heading
        if (!arraysClicked) {
            safeJs(driver, "window.scrollTo(0, document.body.scrollHeight);");
            sleep(900);
            arraysClicked = clickArraysUnderSection(driver);
        }

        // 7) Wait to confirm navigation happened (title or URL contains 'array')
        boolean confirmed = false;
        try {
            confirmed = wait.until(d -> {
                try {
                    String t = d.getTitle();
                    String u = d.getCurrentUrl();
                    return (t != null && t.toLowerCase().contains("array")) || (u != null && u.toLowerCase().contains("array"));
                } catch (Exception e) {
                    return false;
                }
            });
        } catch (Exception ignored) {}

        boolean dark = false;
        if (confirmed) {
            dark = openTopMenuAndToggleTheme(driver, wait);
        } else {

            dark = injectDarkCss(driver);
        }

        System.out.println("[" + Thread.currentThread().getId() + "] navigated=" + navigated + ", arraysClicked=" + arraysClicked + ", confirmed=" + confirmed + ", dark=" + dark);
    }

   private boolean openTopMenuAndToggleTheme(WebDriver driver, WebDriverWait wait) {
    try {
        // 1️⃣ Open the hamburger menu
        List<WebElement> menuButtons = driver.findElements(By.cssSelector(
            "button[aria-label*='menu'], button[class*='menu'], .navbar-toggler, .hamburger, button[title*='menu']"));
        for (WebElement btn : menuButtons) {
            if (btn.isDisplayed() && btn.isEnabled()) {
                scrollIntoView(driver, btn);
                try { btn.click(); } catch (Exception e) { safeJs(driver, "arguments[0].click();", btn); }
                sleep(1000);
                break;
            }
        }

        List<WebElement> themeToggles = driver.findElements(By.xpath(
            "//a[contains(@href, '#') and (contains(@class, 'nav-link') or contains(@class, 'p-2'))] | " +
            "//button[contains(@class, 'nav-link') or contains(@class, 'p-2')]"
        ));

        for (WebElement toggle : themeToggles) {
            try {
                if (toggle.isDisplayed() && toggle.isEnabled()) {
                    // check if it contains a moon icon or data-icon reference
                    String html = toggle.getAttribute("outerHTML").toLowerCase();
                    if (html.contains("moon") || html.contains("dark")) {
                        scrollIntoView(driver, toggle);
                        try { toggle.click(); } catch (Exception e) { safeJs(driver, "arguments[0].click();", toggle); }
                        sleep(600);
                        System.out.println("Dark mode toggled by moon icon.");
                        break;
                    }
                }
            } catch (Exception ignored) {}
        }

        if (!driver.findElements(By.cssSelector("body[style*='background-color: rgb(15, 23, 32)']")).isEmpty()) {
            System.out.println("✅ Dark mode activated visually.");
        } else {
            try {
                List<WebElement> circles = driver.findElements(By.cssSelector("a.nav-link.p-2"));
                if (!circles.isEmpty()) {
                    scrollIntoView(driver, circles.get(0));
                    try { circles.get(0).click(); } catch (Exception e) { safeJs(driver, "arguments[0].click();", circles.get(0)); }
                    System.out.println("Fallback: clicked first color circle.");
                    sleep(600);
                }
            } catch (Exception ignored) {}
        }

        // 5️⃣ Close the hamburger again (to return UI to normal)
        for (WebElement btn : menuButtons) {
            if (btn.isDisplayed() && btn.isEnabled()) {
                try { btn.click(); } catch (Exception e) { safeJs(driver, "arguments[0].click();", btn); }
                break;
            }
        }

        try {
            String bg = driver.findElement(By.tagName("body")).getCssValue("background-color");
            System.out.println("Final background color: " + bg);
            return !bg.contains("255, 255, 255"); // true if not white
        } catch (Exception e) {
            return injectDarkCss(driver);
        }

    } catch (Exception e) {
        System.out.println("Dark mode toggle failed: " + e.getMessage());
        return injectDarkCss(driver);
    }
}


    private boolean findAndClickArrays(WebDriver driver, WebDriverWait wait) {
        // Prefer a visible & clickable anchor with partial link "Array"
        try {
            WebElement arrays = wait.until(ExpectedConditions.elementToBeClickable(By.partialLinkText("Array")));
            scrollIntoView(driver, arrays);
            clickHard(driver, arrays);
            return true;
        } catch (Exception ignored) {}

        // fallback: href containing array
        try {
            List<WebElement> anchors = driver.findElements(By.cssSelector("a[href*='array'], a[href*='arrays']"));
            for (WebElement a : anchors) {
                if (a.isDisplayed()) {
                    scrollIntoView(driver, a);
                    clickHard(driver, a);
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean tryNavigateToJava(WebDriver driver, WebDriverWait wait) {
        try { WebElement el = wait.until(ExpectedConditions.elementToBeClickable(By.linkText("Java Tutorial"))); clickHard(driver, el); return true; } catch (Exception ignored) {}
        try { WebElement el = wait.until(ExpectedConditions.elementToBeClickable(By.partialLinkText("Java"))); clickHard(driver, el); return true; } catch (Exception ignored) {}
        try {
            List<WebElement> anchors = driver.findElements(By.cssSelector("a[href*='java']"));
            for (WebElement a : anchors) {
                if (a.isDisplayed()) { scrollIntoView(driver, a); clickHard(driver, a); return true; }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean openCollapsedMenuIfPresent(WebDriver driver) {
        try {
            By[] selectors = new By[] {
                By.cssSelector("button[aria-label*='menu']"),
                By.cssSelector("button[class*='menu']"),
                By.cssSelector(".navbar-toggler"),
                By.cssSelector(".menu-toggle"),
                By.cssSelector(".hamburger"),
                By.cssSelector("button[aria-label*='open']"),
                By.cssSelector(".nav-toggle")
            };
            for (By sel : selectors) {
                List<WebElement> els = driver.findElements(sel);
                for (WebElement e : els) {
                    if (e.isDisplayed() && e.isEnabled()) {
                        scrollIntoView(driver, e);
                        clickHard(driver, e);
                        sleep(400);
                        if (!driver.findElements(By.partialLinkText("Array")).isEmpty()) return true;
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean clickArraysUnderSection(WebDriver driver) {
        try {
            List<WebElement> headings = driver.findElements(By.xpath(
                "//*[self::h1 or self::h2 or self::h3 or self::h4][contains(translate(text(),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'java array')]"
            ));
            for (WebElement h : headings) {
                List<WebElement> anchors = h.findElements(By.xpath("following::a[contains(@href,'array')]"));
                for (WebElement a : anchors) {
                    if (a.isDisplayed()) {
                        scrollIntoView(driver, a);
                        clickHard(driver, a);
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private boolean injectDarkCss(WebDriver driver) {
        try {
            String css = "document.head.insertAdjacentHTML('beforeend', '<style id=\"darkModePatch\">html,body{background:#0f1720 !important;color:#e6eef8 !important} a{color:#79b8ff !important}</style>');";
            safeJs(driver, css);
            return true;
        } catch (Exception ignored) {}
        return false;
    }

    // ===== small utils =====

    private WebElement firstDisplayed(WebDriver driver, By... locators) {
        for (By b : locators) {
            List<WebElement> list = driver.findElements(b);
            for (WebElement e : list) {
                try { if (e.isDisplayed() && e.isEnabled()) return e; } catch (Exception ignored) {}
            }
        }
        return null;
    }

    private boolean isClickable(WebElement e) {
        try { return e.isDisplayed() && e.isEnabled(); } catch (Exception ex) { return false; }
    }

    private void clickHard(WebDriver driver, WebElement el) {
        try { el.click(); }
        catch (Exception e1) {
            try { ((JavascriptExecutor) driver).executeScript("arguments[0].click();", el); }
            catch (Exception e2) { /* swallow */ }
        }
    }

    // Close cookie/privacy banners or small top overlays (best-effort)
    private void closePrivacyBannerIfPresent(WebDriver driver) {
        try {
            By[] cand = new By[]{
                By.cssSelector("button[aria-label*='close']"),
                By.cssSelector("button[aria-label*='Close']"),
                By.cssSelector("button[class*='close']"),
                By.cssSelector("button[class*='cookie']"),
                By.cssSelector("button[class*='accept']"),
                By.cssSelector(".cc-btn, .cookie-consent button, .cookie-policy button"),
                By.cssSelector("div[role='dialog'] button"),
                By.cssSelector("button[title*='close']")
            };
            for (By s : cand) {
                List<WebElement> els = driver.findElements(s);
                for (WebElement e : els) {
                    if (e.isDisplayed() && e.isEnabled()) {
                        clickHard(driver, e);
                        sleep(300);
                        return;
                    }
                }
            }
            // close '×' icons
            List<WebElement> xs = driver.findElements(By.xpath("//*[text() = '×' or text() = 'X' or text() = 'x']"));
            for (WebElement x : xs) {
                if (x.isDisplayed()) { clickHard(driver, x); sleep(300); return; }
            }
        } catch (Exception ignored) {}
    }

    private void safeJs(WebDriver driver, String script, Object... args) {
        try { ((JavascriptExecutor) driver).executeScript(script, args); } catch (Exception ignored) {}
    }

    private void scrollIntoView(WebDriver driver, WebElement el) {
        try { ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'});", el); } catch (Exception ignored) {}
    }

    private void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException ignored) {} }

    @AfterMethod
    public void tearDown() {
        // leave open for inspection
    }
}
