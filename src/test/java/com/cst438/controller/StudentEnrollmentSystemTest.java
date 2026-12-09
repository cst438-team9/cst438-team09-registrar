
package com.cst438.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

public class StudentEnrollmentSystemTest {

    private WebDriver driver;
    private WebDriverWait wait;

    private static final String BASE_URL = "http://localhost:5173";

    @BeforeEach
    public void setUp() {
        ChromeOptions options = new ChromeOptions();
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(20));
    }

    @AfterEach
    public void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    public void studentEnrollIntoSection() {

        // Log in as Sama and view the Fall 2025 schedule.
        login("sama@csumb.edu", "sama2025");

        click(By.id("scheduleLink"));
        selectFall2025();

        By scheduleRow = By.xpath(
                "//tbody/tr[td[2]='3' and td[3]='cst599']");

        WebElement enrollment = wait.until(
                ExpectedConditions.visibilityOfElementLocated(scheduleRow));

        String oldEnrollmentId = enrollment.findElements(
                By.tagName("td")).get(0).getText();

        // Drop CST599 and confirm the action.
        enrollment.findElement(
                By.xpath(".//button[normalize-space()='Drop']")).click();

        confirmYes();

        waitForMessage("Course dropped successfully.");

        wait.until(ExpectedConditions.invisibilityOfElementLocated(scheduleRow));

        assertTrue(driver.findElements(scheduleRow).isEmpty(),
                "CST599 should no longer appear in Sama's schedule.");

        // Enroll in CST599 again.
        click(By.id("addCourseLink"));

        By openSectionRow = By.xpath(
                "//tbody/tr[td[1]='3' and td[2]='2025' " +
                        "and td[3]='Fall' and td[4]='cst599']");

        WebElement section = wait.until(
                ExpectedConditions.visibilityOfElementLocated(openSectionRow));

        section.findElement(
                By.xpath(".//button[normalize-space()='Add']")).click();

        confirmYes();

        waitForMessage("Course added successfully.");

        // Verify CST599 appears on the transcript without a grade.
        click(By.id("transcriptLink"));

        By transcriptRow = By.xpath(
                "//tbody/tr[td[1]='2025' and td[2]='Fall' " +
                        "and td[3]='cst599' and td[4]='3']");

        WebElement transcript = wait.until(
                ExpectedConditions.visibilityOfElementLocated(transcriptRow));

        assertEquals("", transcript.findElements(By.tagName("td"))
                        .get(6).getText().trim(),
                "The new enrollment should not have a final grade.");



        // Log out as Sama and log in as Ted.
        click(By.id("logoutLink"));

        login("ted@csumb.edu", "ted2025");

        // View the Fall 2025 instructor sections.
        click(By.id("homeLink"));
        selectFall2025();

        By instructorSectionRow = By.xpath(
                "//tbody/tr[td[1]='3' and td[2]='cst599']");

        WebElement instructorSection = wait.until(
                ExpectedConditions.visibilityOfElementLocated(
                        instructorSectionRow));

        instructorSection.findElement(
                By.id("enrollmentsLink")).click();

        // Verify that Gradebook contains exactly one enrollment for Sama.
        By samaRow = By.xpath(
                "//tbody/tr[td[4]='sama@csumb.edu']");

        wait.until(ExpectedConditions.visibilityOfElementLocated(samaRow));

        assertEquals(1, driver.findElements(samaRow).size(),
                "Sama should appear exactly once in the CST599 roster.");

        String newEnrollmentId = driver.findElement(samaRow)
                .findElements(By.tagName("td")).get(0).getText();

        assertNotEquals(oldEnrollmentId, newEnrollmentId,
                "Gradebook should contain the new enrollment.");

        click(By.id("logoutLink"));
    }

    private void login(String email, String password) {
        driver.get(BASE_URL);

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("email"))).sendKeys(email);

        driver.findElement(By.id("password")).sendKeys(password);

        click(By.id("loginButton"));

        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.id("logoutLink")));
    }

    private void selectFall2025() {
        WebElement year = wait.until(
                ExpectedConditions.visibilityOfElementLocated(By.id("year")));

        year.clear();
        year.sendKeys("2025");

        WebElement semester = driver.findElement(By.id("semester"));
        semester.clear();
        semester.sendKeys("Fall");

        click(By.id("selectTermButton"));
    }

    private void confirmYes() {
        click(By.xpath(
                "//div[contains(@class,'react-confirm-alert-button-group')]" +
                        "/button[normalize-space()='Yes']"));
    }

    private void waitForMessage(String message) {
        wait.until(ExpectedConditions.visibilityOfElementLocated(
                By.xpath("//li[normalize-space()='" + message + "']")));
    }

    private void click(By locator) {
        wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
    }
}
