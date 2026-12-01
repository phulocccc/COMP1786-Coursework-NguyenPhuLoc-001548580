package com.example.eventmanager;

import static org.junit.Assert.*;

import org.junit.Test;

public class ValidationTest {
  @Test
  public void rejectsImpossibleAndMalformedDates() {
    for (String v :
        new String[] {
          "31/02/2026", "31/04/2026", "29/02/1900", "04/12/0000", "4/12/2026", "2026-12-04"
        }) assertFalse(v, Validation.date(v));
  }

  @Test
  public void acceptsLeapYearsAndConvertsDates() {
    assertTrue(Validation.date("29/02/2000"));
    assertTrue(Validation.date("29/02/2024"));
    assertEquals("2026-12-04", Validation.iso("04/12/2026"));
  }

  @Test
  public void timeUses24HourClock() {
    assertTrue(Validation.time("00:00"));
    assertTrue(Validation.time("23:59"));
    assertFalse(Validation.time("24:00"));
    assertFalse(Validation.time("09:60"));
    assertFalse(Validation.time("9:30"));
  }

  @Test
  public void emailIsOptionalButMustHaveValidShape() {
    assertTrue(Validation.email(""));
    assertTrue(Validation.email("events@example.com"));
    assertFalse(Validation.email("bad@"));
    assertFalse(Validation.email("a b@example.com"));
  }

  @Test
  public void phoneIsOptionalAndHasDigitBounds() {
    assertTrue(Validation.phone(""));
    assertTrue(Validation.phone("+84 912 345 678"));
    assertFalse(Validation.phone("12"));
    assertFalse(Validation.phone("1234567890123456"));
    assertFalse(Validation.phone("phone 1234567"));
  }

  @Test
  public void canonicalEventNamesIgnoreCaseAndOuterWhitespace() {
    assertEquals("java workshop", Validation.nameKey(" Java Workshop "));
  }

  @Test
  public void csvQuotesCommasAndQuotes() {
    assertEquals("\"A, \"\"B\"\"\"", Validation.csv("A, \"B\""));
  }

  @Test
  public void csvNeutralisesFormulaCells() {
    assertEquals("\"'=1+1\"", Validation.csv("=1+1"));
    assertEquals("\"'@SUM(A1)\"", Validation.csv("@SUM(A1)"));
  }
}
