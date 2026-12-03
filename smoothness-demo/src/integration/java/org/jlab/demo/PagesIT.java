package org.jlab.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jlab.demo.Demo.Session;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Public pages, the weblib's page template and resources, and its error page. */
class PagesIT {

  @BeforeAll
  static void awaitReady() throws Exception {
    Demo.awaitReady();
  }

  @ParameterizedTest
  @CsvSource({
    "/overview, Demo - Overview, true",
    "/help, Demo - Help, true",
    "/reports/report-one, Demo - Reports - Report One, true",
    "/breadcrumbs/crumb-one, Demo - Crumb One, true",
    // s:loose-page, without the tabs and banner
    "/hello, Demo - Hello, false"
  })
  void publicPage(String path, String title, boolean banner) throws Exception {
    HttpResponse<String> page = Session.anonymous().get(path);

    assertEquals(200, page.statusCode(), path);
    assertEquals(title, Demo.title(page));
    // The weblib's page template shows the notification banner from the settings
    assertEquals(banner, page.body().contains(SettingsIT.DEFAULT_MESSAGE), "banner on " + path);
  }

  @Test
  void rootRedirectsToOverview() throws Exception {
    HttpResponse<String> page = Session.anonymous().get("/");

    assertEquals(Demo.URL + "/overview", page.uri().toString());
  }

  @Test
  void reportAddsItsDefaultDateRange() throws Exception {
    HttpResponse<String> response = Session.notFollowingRedirects().get("/reports/report-one");

    assertEquals(302, response.statusCode());
    assertTrue(
        response.headers().firstValue("Location").orElse("").matches(".*\\?start=.+&end=.+"),
        response.headers().toString());
  }

  @Test
  void reportKeepsPrintAndFullscreenThroughItsRedirect() throws Exception {
    HttpResponse<String> page = Session.anonymous().get("/reports/report-one?print=Y&fullscreen=Y");

    assertTrue(
        page.uri().getQuery().matches("start=.+&end=.+&qualified=&print=Y&fullscreen=Y"),
        page.uri().toString());
    assertTrue(
        Pattern.compile("<body class=\"print +fullscreen\">").matcher(page.body()).find(),
        "body not in print and fullscreen");
  }

  @Test
  void versionedResourcesAreServed() throws Exception {
    String overview = Session.anonymous().get("/overview").body();
    Matcher links =
        Pattern.compile(
                "/smoothness-demo(/resources/v[^/\"]+/(css/smoothness\\.css|js/smoothness\\.js))")
            .matcher(overview);

    int found = 0;
    while (links.find()) {
      HttpResponse<String> resource = Session.anonymous().get(links.group(1));
      assertEquals(200, resource.statusCode(), links.group(1));
      assertTrue(resource.body().length() > 1000, links.group(1) + " is nearly empty");
      found++;
    }
    assertEquals(2, found, "links to smoothness.css and smoothness.js");
  }

  @Test
  void cacheFilterCachesStaticFilesForAYearAndPagesNot() throws Exception {
    Session session = Session.anonymous();
    String overview = session.get("/overview").body();
    Matcher css = Pattern.compile("/smoothness-demo(/resources/v[^/\"]+/)css/").matcher(overview);
    assertTrue(css.find(), "no versioned resources on /overview");
    String resources = css.group(1);

    for (String path :
        List.of("css/smoothness.css", "js/smoothness.js", "img/indicator16x16.gif")) {
      HttpResponse<String> file = session.get(resources + path);
      Instant expires =
          ZonedDateTime.parse(
                  file.headers().firstValue("Expires").orElseThrow(),
                  DateTimeFormatter.RFC_1123_DATE_TIME)
              .toInstant();

      assertTrue(
          expires.isAfter(Instant.now().plus(Duration.ofDays(364))), path + " expires " + expires);
      assertEquals(Optional.empty(), file.headers().firstValue("Cache-Control"), path);
    }

    HttpResponse<String> page = session.get("/overview");
    assertEquals(
        "no-store, no-cache, must-revalidate",
        page.headers().firstValue("Cache-Control").orElse(null));
    assertEquals("no-cache", page.headers().firstValue("Pragma").orElse(null));
  }

  @Test
  void helpPageListsTheAdminsFromKeycloaksDirectory() throws Exception {
    String help = Session.loggedIn(Demo.USER).get("/help").body();

    // The members of ADMIN_ROLE_NAME's role, which the weblib looks up with Keycloak's admin API
    assertTrue(
        help.contains("<div class=\"li-value\">jdoe,tbrown</div>"), "admins not listed on /help");
  }

  @Test
  void unknownPageShowsTheErrorPage() throws Exception {
    HttpResponse<String> page = Session.anonymous().get("/no-such-page");

    assertEquals(404, page.statusCode());
    assertEquals("Demo - Error", Demo.title(page));
    assertEquals("404: Not Found", errorMessage(page));
  }

  @Test
  void badRequestShowsItsMessage() throws Exception {
    HttpResponse<String> page = Session.loggedIn(Demo.USER).get("/features/bad-request");

    assertEquals(400, page.statusCode());
    assertEquals("400: Bad Request", errorMessage(page));
  }

  /** A 403 said "An unknown error has occurred.", which reads as a crash (#119). */
  @Test
  void forbiddenSaysTheUserIsNotAuthorized() throws Exception {
    HttpResponse<String> page = Session.loggedIn(Demo.USER).get("/features/forbidden");

    assertEquals(403, page.statusCode());
    assertEquals("Demo - Error", Demo.title(page));
    assertEquals("403: Forbidden - You are not authorized to view this page.", errorMessage(page));
  }

  /** Another status shows the container's message with its code. */
  @Test
  void otherStatusShowsTheContainersMessage() throws Exception {
    HttpResponse<String> page = Session.loggedIn(Demo.USER).post("/features/bad-request", Map.of());

    assertEquals(405, page.statusCode());
    assertTrue(errorMessage(page).startsWith("405: "), errorMessage(page));
  }

  /** A request for /error itself has no status, which threw a NullPointerException. */
  @Test
  void errorPageRequestedDirectlyShowsTheUnknownError() throws Exception {
    HttpResponse<String> page = Session.anonymous().get("/error");

    assertEquals(200, page.statusCode());
    assertEquals("An unknown error has occurred.", errorMessage(page));
  }

  /** The error page's message. */
  private static String errorMessage(HttpResponse<String> page) {
    Matcher m =
        Pattern.compile("<div class=\"message-box error-message\">(.*?)</div>", Pattern.DOTALL)
            .matcher(page.body());
    assertTrue(m.find(), page.body());
    return m.group(1).trim();
  }
}
