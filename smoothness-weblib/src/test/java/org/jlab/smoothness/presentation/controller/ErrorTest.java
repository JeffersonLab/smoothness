package org.jlab.smoothness.presentation.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.ejb.EJBAccessException;
import org.junit.jupiter.api.Test;

/** The message the error page shows for a status, exception and error message. */
class ErrorTest {

  @Test
  void fixedMessagesForBadRequestUnauthorizedAndNotFound() {
    assertEquals("400: Bad Request", Error.message(400, null, "url parameter must not be empty"));
    assertEquals("401: Unauthorized", Error.message(401, null, null));
    assertEquals("404: Not Found", Error.message(404, null, "Not Found"));
  }

  @Test
  void forbiddenSaysTheUserIsNotAuthorized() {
    assertEquals(
        "403: Forbidden - You are not authorized to view this page.",
        Error.message(403, null, null));
    assertEquals(
        "403: Forbidden - You are not authorized to view this page.",
        Error.message(403, null, "Forbidden"));
  }

  @Test
  void exceptionGivesItsMessage() {
    assertEquals("broken", Error.message(500, new IllegalStateException("broken"), "broken"));
  }

  @Test
  void ejbAccessExceptionIsNotAuthorized() {
    assertEquals(
        "You are not authorized to perform the requested action.",
        Error.message(500, new EJBAccessException("denied"), null));
  }

  @Test
  void otherStatusGivesTheErrorMessage() {
    assertEquals(
        "405: HTTP method POST is not supported by this URL",
        Error.message(405, null, "HTTP method POST is not supported by this URL"));
  }

  @Test
  void unknownWithoutAMessage() {
    assertEquals("An unknown error has occurred.", Error.message(500, null, null));
    assertEquals("An unknown error has occurred.", Error.message(500, null, " "));
  }

  /** A request for /error itself has no status; this threw a NullPointerException. */
  @Test
  void unknownWithoutAStatus() {
    assertEquals("An unknown error has occurred.", Error.message(null, null, null));
  }
}
