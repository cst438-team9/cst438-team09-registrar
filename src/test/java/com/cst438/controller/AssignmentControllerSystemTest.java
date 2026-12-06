package com.cst438.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.Wait;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.Random;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class AssignmentControllerSystemTest {

  static final String CHROME_DRIVER_FILE_LOCATION =  "C:/Users/nayen/OneDrive/Documents/School/CSUMB/CST 438/chromedriver-win64/chromedriver.exe";

  static final String URL = "http://localhost:5173";  //dev server

  static final int DELAY = 2000;
  WebDriver driver;

  Wait<WebDriver> wait;

  Random random = new Random();

  @BeforeEach
  public void setUpDriver() throws Exception {

    // set properties required by Chrome Driver
    System.setProperty(
        "webdriver.chrome.driver", CHROME_DRIVER_FILE_LOCATION);
    ChromeOptions ops = new ChromeOptions();
    ops.addArguments("--remote-allow-origins=*");

    // start the driver
    driver = new ChromeDriver(ops);
    driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(2));
    wait = new WebDriverWait(driver, Duration.ofSeconds(2));
    driver.get(URL);
  }

  @AfterEach
  public void quit() {driver.quit();}

  // test instructor login, create assignment, and grade assignment
  @Test
  public void createAndGradeAssignment() throws InterruptedException {

    int randomInt = random.nextInt(100000, 999999);
    String title = "assignment" + randomInt;
    String dueDate = "10/15/2025";

    //login as instructor
    driver.findElement(By.id("email")).sendKeys("ted@csumb.edu");
    driver.findElement(By.id("password")).sendKeys("ted2025");
    driver.findElement(By.id("loginButton")).click();

    // enter year and semester
    driver.findElement(By.id("year")).clear();
    driver.findElement(By.id("year")).sendKeys("2025");
    driver.findElement(By.id("semester")).clear();
    driver.findElement(By.id("semester")).sendKeys("Fall");
    driver.findElement(By.id("selectTermButton")).click();
    Thread.sleep(DELAY);

    // find section CST599
    WebElement we = driver.findElement(By.xpath("//tr[./td[text()='cst599']]"));
    assertNotNull(we);

    // view assignments for CST599
    we.findElement(By.id("assignmentsLink")).click();
    Thread.sleep(DELAY);

    // add a new assignment
    driver.findElement(By.id("addAssignmentButton")).click();

    WebElement dialog = driver.findElement(By.cssSelector("dialog[open]"));

    // enter assignment title and due date
    dialog.findElement(By.id("assignmentTitle")).sendKeys(title);
    dialog.findElement(By.id("assignmentDate")).sendKeys(dueDate);

    // save assignment and close dialog
    dialog.findElement(By.id("saveButton")).click();
    Thread.sleep(DELAY);

    dialog.findElement(By.id("closeButton")).click();
    Thread.sleep(DELAY);

    // verify that the new assignment appears on the page
    we = driver.findElement(By.xpath("//tr[./td[text()='" + title + "']]"));
    assertNotNull(we, "New assignment does not appear on assignments page");

    // select new assignment for grading
    we.findElement(By.id("gradeButton")).click();
    Thread.sleep(DELAY);

    dialog = driver.findElement(By.cssSelector("dialog[open]"));

    // find score inputs for the three students
    List<WebElement> scores = dialog.findElements(By.cssSelector("input[type='number']"));
    assertEquals(3, scores.size());

    // enter scores for each student
    scores.get(0).clear();
    scores.get(0).sendKeys("60");

    scores.get(1).clear();
    scores.get(1).sendKeys("88");

    scores.get(2).clear();
    scores.get(2).sendKeys("98");

    // save grades and close dialog
    dialog.findElement(By.xpath(".//button[text()='Save']")).click();
    Thread.sleep(DELAY);
    dialog.findElement(By.xpath(".//button[text()='Close']")).click();
    Thread.sleep(DELAY);

    // select the assignment for grading again
    we = driver.findElement(By.xpath("//tr[./td[text()='" + title + "']]"));
    we.findElement(By.id("gradeButton")).click();
    Thread.sleep(DELAY);
    dialog = driver.findElement(By.cssSelector("dialog[open]"));

    // retrieve the saved scores
    scores = dialog.findElements(By.cssSelector("input[type='number']"));

    // verify that the grades were saved correctly
    assertEquals(3, scores.size());
    assertEquals("60", scores.get(0).getAttribute("value"));
    assertEquals("88", scores.get(1).getAttribute("value"));
    assertEquals("98", scores.get(2).getAttribute("value"));

    // close the grading dialog
    dialog.findElement(By.xpath(".//button[text()='Close']")).click();
  }
}