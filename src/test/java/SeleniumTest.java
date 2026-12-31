import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.Color;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SeleniumTest {
    private static final String BASE = "https://the-internet.herokuapp.com";
    private WebDriver driver;
    private WebDriverWait wait;

    private void start(PageLoadStrategy strategy) throws Exception {
        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(strategy);
        options.addArguments("--window-size=1440,1000");
        if (!"0".equals(System.getenv("HEADLESS"))) options.addArguments("--headless=new");
        if ("1".equals(System.getenv("CHROME_NO_SANDBOX"))) {
            options.addArguments("--no-sandbox", "--disable-dev-shm-usage");
        }
        if (System.getenv("CHROME_BINARY") != null) options.setBinary(System.getenv("CHROME_BINARY"));
        if (System.getenv("CHROME_PROXY") != null) options.addArguments("--proxy-server=" + System.getenv("CHROME_PROXY"));
        if ("1".equals(System.getenv("CHROME_ACCEPT_INSECURE_CERTS"))) options.setAcceptInsecureCerts(true);
        String remote = System.getenv("WEBDRIVER_URL");
        if (remote != null) {
            driver = new RemoteWebDriver(URI.create(remote).toURL(), options);
        } else {
            if (System.getenv("CHROMEDRIVER") != null) {
                System.setProperty("webdriver.chrome.driver", System.getenv("CHROMEDRIVER"));
            }
            driver = new ChromeDriver(options);
        }
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));
    }

    private void start() throws Exception {
        start(PageLoadStrategy.EAGER);
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) driver.quit();
    }

    private WebElement visible(By locator) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    private void click(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    private WebElement textIs(By locator, String expected) {
        return wait.until(d -> d.findElements(locator).stream()
                .filter(e -> e.isDisplayed() && e.getText().trim().equals(expected))
                .findFirst().orElse(null));
    }

    private String switchToNewTab(By locator) {
        Set<String> old = driver.getWindowHandles();
        String original = driver.getWindowHandle();
        click(locator);
        String next = wait.until(d -> d.getWindowHandles().stream()
                .filter(h -> !old.contains(h)).findFirst().orElse(null));
        driver.switchTo().window(next);
        return original;
    }

    // 1. Список дел
    @Test
    void todo() throws Exception {
        start();
        driver.get(Path.of("fixtures", "sample-to-do-app.html").toAbsolutePath().toUri().toString());
        assertEquals("Sample To-Do App", visible(By.tagName("h1")).getText());
        By rows = By.cssSelector("ul li.todo-item");
        By status = By.cssSelector("header p span");
        textIs(status, "You have 5 of 5 tasks remaining.");
        assertEquals(5, driver.findElements(rows).size());

        for (int i = 1; i <= 5; i++) {
            checkTask(i, false);
            click(By.name("li" + i));
            checkTask(i, true);
            if (i < 5) textIs(status, "You have " + (5 - i) + " of 5 tasks remaining.");
            else checkCompleted(status);
        }

        visible(By.id("sampletodotext")).sendKeys("Prepare Selenium lab");
        click(By.id("addbutton"));
        textIs(taskText(6), "Prepare Selenium lab");
        assertEquals(6, driver.findElements(rows).size());
        checkTask(6, false);
        textIs(status, "You have 1 of 6 tasks remaining.");
        click(By.name("li6"));
        checkTask(6, true);
        checkCompleted(status);
    }

    private By taskText(int i) {
        return By.cssSelector("li:has(input[name='li" + i + "']) > span");
    }

    private void checkTask(int i, boolean checked) {
        WebElement checkbox = visible(By.name("li" + i));
        wait.until(d -> visible(taskText(i)).getCssValue("text-decoration-line").contains("line-through") == checked);
        assertEquals(checked, checkbox.isSelected());
    }

    private void checkCompleted(By status) {
        WebElement message = textIs(status, "All tasks completed! Great work!");
        wait.until(d -> {
            java.awt.Color color = Color.fromString(message.getCssValue("color")).getColor();
            return color.getGreen() > color.getRed() && color.getGreen() > color.getBlue();
        });
    }

    // 2. Авторизация
    private void login(String username, String password) {
        driver.get(BASE + "/login");
        visible(By.id("username")).sendKeys(username);
        visible(By.id("password")).sendKeys(password);
        click(By.cssSelector("button[type='submit']"));
    }

    @Test
    void loginSuccess() throws Exception {
        start();
        login("tomsmith", "SuperSecretPassword!");
        assertTrue(visible(By.id("flash")).getText().contains("You logged into a secure area!"));
        assertTrue(driver.getCurrentUrl().endsWith("/secure"));
    }

    @ParameterizedTest
    @CsvSource({
            "wrong-user, SuperSecretPassword!, Your username is invalid!",
            "tomsmith, WrongPassword!, Your password is invalid!"
    })
    void loginFailure(String username, String password, String message) throws Exception {
        start();
        login(username, password);
        assertTrue(visible(By.id("flash")).getText().contains(message));
        assertTrue(driver.getCurrentUrl().endsWith("/login"));
    }

    // 3. Вкладки
    @Test
    void windows() throws Exception {
        start();
        driver.get(BASE + "/windows");
        textIs(By.tagName("h3"), "Opening a new window");
        String original = switchToNewTab(By.linkText("Click Here"));
        textIs(By.tagName("h3"), "New Window");
        driver.close();
        driver.switchTo().window(original);
        textIs(By.tagName("h3"), "Opening a new window");
        assertEquals(original, driver.getWindowHandle());
        assertEquals(1, driver.getWindowHandles().size());
    }

    // 4. Диалоговые окна
    @Test
    void alerts() throws Exception {
        start();
        driver.get(BASE + "/javascript_alerts");
        click(By.xpath("//button[normalize-space()='Click for JS Alert']"));
        Alert alert = wait.until(ExpectedConditions.alertIsPresent());
        assertEquals("I am a JS Alert", alert.getText());
        alert.accept();
        textIs(By.id("result"), "You successfully clicked an alert");

        click(By.xpath("//button[normalize-space()='Click for JS Confirm']"));
        alert = wait.until(ExpectedConditions.alertIsPresent());
        assertEquals("I am a JS Confirm", alert.getText());
        alert.accept();
        textIs(By.id("result"), "You clicked: Ok");

        click(By.xpath("//button[normalize-space()='Click for JS Confirm']"));
        alert = wait.until(ExpectedConditions.alertIsPresent());
        assertEquals("I am a JS Confirm", alert.getText());
        alert.dismiss();
        textIs(By.id("result"), "You clicked: Cancel");

        click(By.xpath("//button[normalize-space()='Click for JS Prompt']"));
        alert = wait.until(ExpectedConditions.alertIsPresent());
        assertEquals("I am a JS prompt", alert.getText());
        alert.sendKeys("Selenium test");
        alert.accept();
        textIs(By.id("result"), "You entered: Selenium test");
    }

    // 5. Динамические элементы
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void dynamicLoading(int example) throws Exception {
        start();
        driver.get(BASE + "/dynamic_loading");
        click(By.partialLinkText("Example " + example + ":"));
        click(By.cssSelector("#start button"));
        WebElement finish = wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("#finish h4")));
        wait.until(ExpectedConditions.textToBePresentInElement(finish, "Hello World!"));
        assertEquals("Hello World!", finish.getText());
    }

    // 6. Расписание Мосполитеха
    @Test
    void schedule() throws Exception {
        start(PageLoadStrategy.NONE);
        String group = System.getenv().getOrDefault("POLYTECH_GROUP", "251-672");
        driver.get("https://mospolytech.ru/");
        closePromo();
        By nav = By.cssSelector("a.user-nav__item-link[href='/obuchauschimsya/raspisaniya/']");
        try {
            click(nav);
        } catch (ElementClickInterceptedException e) {
            closePromo();
            click(nav);
        }
        wait.until(ExpectedConditions.urlContains("/obuchauschimsya/raspisaniya/"));
        String original = switchToNewTab(By.xpath("//a[@href='https://rasp.dmami.ru/' and normalize-space(.)='Смотрите на сайте']"));
        wait.until(ExpectedConditions.urlContains("rasp.dmami.ru"));

        WebDriverWait longWait = new WebDriverWait(driver, Duration.ofSeconds(60));
        WebElement input = longWait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("input.groups:not(.input-dpo)")));
        input.clear();
        input.sendKeys(group);
        By found = By.cssSelector(".found-groups .group");
        WebElement result = longWait.until(d -> {
            List<WebElement> items = d.findElements(found).stream().filter(WebElement::isDisplayed).toList();
            return items.size() == 1 && items.get(0).getText().trim().equals(group) ? items.get(0) : null;
        });
        assertEquals(group, result.getText().trim());
        result.click();
        longWait.until(ExpectedConditions.titleIs("Расписание " + group));
        assertEquals(group, input.getAttribute("value"));

        WebElement today = longWait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(".schedule .schedule-day_today")));
        WebElement todayTitle = today.findElement(By.cssSelector(".schedule-day__title"));
        int day = ((Number) ((JavascriptExecutor) driver).executeScript("return new Date().getDay()")).intValue();
        String[] days = {"Воскресенье", "Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота"};
        assertTrue(todayTitle.getText().startsWith(days[day]));
        WebElement other = visible(By.cssSelector(".schedule .schedule-day:not(.schedule-day_today)"));
        assertNotEquals(colors(today), colors(other), "Текущий день должен отличаться цветом");
        driver.close();
        driver.switchTo().window(original);
    }

    private void closePromo() {
        try {
            new WebDriverWait(driver, Duration.ofSeconds(5))
                    .until(ExpectedConditions.elementToBeClickable(By.id("mp-max-popup-close"))).click();
            wait.until(ExpectedConditions.invisibilityOfElementLocated(By.id("mp-max-popup-overlay")));
        } catch (TimeoutException ignored) {
            // Всплывающее окно может отсутствовать.
        }
    }

    private List<String> colors(WebElement day) {
        List<String> result = new ArrayList<>();
        for (WebElement e : List.of(day, day.findElement(By.cssSelector(".schedule-day__title")))) {
            for (String css : List.of("color", "background-color", "border-top-color", "border-bottom-color",
                    "border-left-color", "border-right-color")) result.add(e.getCssValue(css));
        }
        return result;
    }

    // 7. Корзина
    @Test
    void cart() throws Exception {
        start();
        driver.get("https://www.demoblaze.com/");
        click(By.linkText("Laptops"));
        visible(By.linkText("Sony vaio i5"));
        click(By.id("next2"));
        WebElement macbook = visible(By.linkText("MacBook air"));
        WebElement card = macbook.findElement(By.xpath("./ancestor::div[contains(@class,'card-block')]"));
        assertEquals("$700", card.findElement(By.tagName("h5")).getText().trim());
        macbook.click();
        textIs(By.cssSelector(".name"), "MacBook air");
        assertTrue(visible(By.cssSelector(".price-container")).getText().matches("^\\$700\\b[\\s\\S]*"));
        click(By.linkText("Add to cart"));
        Alert alert = wait.until(ExpectedConditions.alertIsPresent());
        assertEquals("Product added", alert.getText());
        alert.accept();
        textIs(By.cssSelector(".name"), "MacBook air");
    }
}
