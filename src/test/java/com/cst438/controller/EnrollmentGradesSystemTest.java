package com.cst438.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class EnrollmentGradesSystemTest {

    private static final String URL = System.getProperty("frontend.url", "http://localhost:5173");
    private static final By COURSE_ROW = By.xpath("//tbody/tr[td[1]='3' and td[2]='cst599']");
    private static final By TRANSCRIPT_ROW = By.xpath(
            "//tbody/tr[td[1]='2025' and td[2]='Fall' and td[3]='cst599' and td[4]='3']");

    private WebDriver driver;
    private WebDriverWait wait;

    @BeforeEach
    public void setUpDriver() {
        ChromeOptions options = new ChromeOptions();
        if (Boolean.getBoolean("headless")) {
            options.addArguments("--headless=new");
        }
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));
        wait.pollingEvery(Duration.ofSeconds(1));
        wait.ignoring(StaleElementReferenceException.class);
        driver.get(URL);
    }

    @AfterEach
    public void quit() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    public void enterEnrollmentGrades() {
        login("ted@csumb.edu", "ted2025");
        openRoster();

        // clear old grades so an earlier b+ cannot make the transcript check pass
        selectGrade("sama@csumb.edu", "");
        selectGrade("samb@csumb.edu", "");
        selectGrade("samc@csumb.edu", "");
        saveGrades();
        logout();
        login("samb@csumb.edu", "samb2025");
        verifyTranscriptGrade("");
        logout();

        // enter the three grades from the assignment
        login("ted@csumb.edu", "ted2025");
        openRoster();
        selectGrade("sama@csumb.edu", "A");
        selectGrade("samb@csumb.edu", "B+");
        selectGrade("samc@csumb.edu", "C");
        saveGrades();

        // our roster is a page, so home and enrollments reopens it
        openRoster();
        assertEquals("A", selectedGrade("sama@csumb.edu"));
        assertEquals("B+", selectedGrade("samb@csumb.edu"));
        assertEquals("C", selectedGrade("samc@csumb.edu"));
        logout();

        // this checks the gradebook to registrar message through the student ui
        login("samb@csumb.edu", "samb2025");
        verifyTranscriptGrade("B+");
    }

    private void login(String email, String password) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("email"))).sendKeys(email);
        driver.findElement(By.id("password")).sendKeys(password);
        driver.findElement(By.id("loginButton")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("logoutLink")));
    }

    private void logout() {
        driver.findElement(By.id("logoutLink")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("loginButton")));
    }

    private void openRoster() {
        driver.findElement(By.id("homeLink")).click();
        WebElement year = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("year")));
        year.clear();
        year.sendKeys("2025");
        WebElement semester = driver.findElement(By.id("semester"));
        semester.clear();
        semester.sendKeys("Fall");
        driver.findElement(By.id("selectTermButton")).click();
        WebElement section = wait.until(ExpectedConditions.visibilityOfElementLocated(COURSE_ROW));
        section.findElement(By.id("enrollmentsLink")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//tbody/tr[td[4]='samc@csumb.edu']//select")));
    }

    private Select gradeField(String email) {
        WebElement row = driver.findElement(By.xpath("//tbody/tr[td[4]='" + email + "']"));
        return new Select(row.findElement(By.tagName("select")));
    }

    private void selectGrade(String email, String grade) {
        gradeField(email).selectByValue(grade);
    }

    private String selectedGrade(String email) {
        return gradeField(email).getFirstSelectedOption().getAttribute("value");
    }

    private void saveGrades() {
        driver.findElement(By.cssSelector("form button[type='submit']")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.xpath("//li[text()='grades saved']")));
    }

    private void verifyTranscriptGrade(String expectedGrade) {
        driver.findElement(By.id("transcriptLink")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(TRANSCRIPT_ROW));
        // the transcript fetches on navigation, so reload that view while the queue catches up
        wait.until(browser -> {
            List<WebElement> rows = browser.findElements(TRANSCRIPT_ROW);
            if (!rows.isEmpty()
                    && expectedGrade.equals(rows.get(0).findElements(By.tagName("td")).get(6).getText())) {
                return true;
            }
            browser.findElement(By.linkText("Home")).click();
            browser.findElement(By.id("transcriptLink")).click();
            return false;
        });
        assertEquals(expectedGrade,
                driver.findElement(TRANSCRIPT_ROW).findElements(By.tagName("td")).get(6).getText());
    }
}
