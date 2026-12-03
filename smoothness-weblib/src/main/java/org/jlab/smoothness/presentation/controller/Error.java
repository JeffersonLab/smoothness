package org.jlab.smoothness.presentation.controller;

import jakarta.ejb.EJBAccessException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Servlet controller for request errors.
 *
 * @author ryans
 */
@WebServlet(
    name = "Error",
    urlPatterns = {"/error"})
public class Error extends HttpServlet {

  /**
   * Handles the HTTP <code>GET</code> method.
   *
   * @param request servlet request
   * @param response servlet response
   * @throws ServletException if a servlet-specific error occurs
   * @throws IOException if an I/O error occurs
   */
  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    Throwable throwable = (Throwable) request.getAttribute("jakarta.servlet.error.exception");
    Integer statusCode = (Integer) request.getAttribute("jakarta.servlet.error.status_code");
    String errorMessage = (String) request.getAttribute("jakarta.servlet.error.message");

    if (throwable != null) {
      System.err.println("Throwable Class: " + throwable.getClass());
    }

    String message = message(statusCode, throwable, errorMessage);

    request.setAttribute("message", message);
    request.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(request, response);
  }

  /**
   * The message the error page shows. A 400, 401, 403 or 404 gets a fixed message; otherwise an
   * exception's message, or "You are not authorized..." for an EJBAccessException; otherwise the
   * status code with the message the app or container gave, as with sendError(code, message).
   *
   * @param statusCode the response status, or null when there is none, as on a request for /error
   * @param throwable the exception, or null
   * @param errorMessage the error message, or null
   * @return the message
   */
  static String message(Integer statusCode, Throwable throwable, String errorMessage) {
    int code = statusCode == null ? 0 : statusCode;

    switch (code) {
      case 400:
        return "400: Bad Request";
      case 401:
        return "401: Unauthorized";
      case 403:
        return "403: Forbidden - You are not authorized to view this page.";
      case 404:
        return "404: Not Found";
      default:
        break;
    }

    if (throwable != null) {
      if (throwable instanceof EJBAccessException) {
        return "You are not authorized to perform the requested action.";
      }

      return throwable.getMessage();
    }

    if (code > 0 && errorMessage != null && !errorMessage.isBlank()) {
      return code + ": " + errorMessage;
    }

    return "An unknown error has occurred.";
  }

  /**
   * Handles the HTTP <code>POST</code> method.
   *
   * @param request servlet request
   * @param response servlet response
   * @throws ServletException if a servlet-specific error occurs
   * @throws IOException if an I/O error occurs
   */
  @Override
  protected void doPost(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    doGet(request, response);
  }
}
