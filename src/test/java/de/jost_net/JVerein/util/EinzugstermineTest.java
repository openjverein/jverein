/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 *
 **********************************************************************/
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EinzugstermineTest
{
  static Date datum(String tag)
  {
    return Date.from(
        LocalDate.parse(tag).atStartOfDay(ZoneId.systemDefault()).toInstant());
  }

  private static LocalDate tag(Date datum)
  {
    return datum.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
  }

  @ParameterizedTest(name = "heute {0}, Vorlauf {1}, Puffer {2}")
  @CsvSource({
      // Montag: Mittwoch ist der früheste Einzugstag, drei Banktage später
      // ist Montag
      "2026-11-30, 2, 3, 2026-12-02, 2026-12-07",
      // Ohne Puffer endet die Liste am frühesten Einzugstag
      "2026-11-30, 1, 0, 2026-12-01, 2026-12-01",
      // Samstag: gezählt wird ab Montag
      "2026-11-28, 1, 3, 2026-12-01, 2026-12-04",
      // Feiertage zählen nicht: 24. bis 26.12. und das Wochenende
      "2026-12-22, 1, 3, 2026-12-23, 2026-12-30" })
  void fruehesterEinzugstagUndSendehorizont(String heute, int vorlauf,
      int puffer, LocalDate fruehester, LocalDate horizont)
  {
    Einzugstermine termine = new Einzugstermine(datum(heute), vorlauf, puffer);
    assertEquals(fruehester, tag(termine.getFruehesterEinzugstag()));
    assertEquals(horizont, tag(termine.getSendehorizont()));
  }

  @ParameterizedTest(name = "Fälligkeit {0}")
  @CsvSource({
      // Bankarbeitstag ab dem frühesten Einzugstag: die Fälligkeit selbst
      "2026-12-02, 2026-12-02", "2026-12-04, 2026-12-04",
      "2026-12-11, 2026-12-11",
      // Wochenende und Feiertag: der nächste Bankarbeitstag
      "2026-12-05, 2026-12-07", "2026-12-06, 2026-12-07",
      "2026-12-25, 2026-12-28",
      // Zu spät für die Bank oder schon vergangen: frühester Einzugstag
      "2026-12-01, 2026-12-02", "2026-11-30, 2026-12-02",
      "2026-11-08, 2026-12-02", "2026-11-28, 2026-12-02" })
  void einzugstag(String faelligkeit, LocalDate erwartet)
  {
    // Montag, frühester Einzugstag ist Mittwoch, der 2.12.
    Einzugstermine termine = new Einzugstermine(datum("2026-11-30"), 2, 3);
    assertEquals(erwartet, tag(termine.getEinzugstag(datum(faelligkeit))));
  }

  @Test
  @DisplayName("Die Uhrzeit spielt keine Rolle")
  void uhrzeit()
  {
    Date abends = Date.from(LocalDateTime.parse("2026-11-30T23:30:00")
        .atZone(ZoneId.systemDefault()).toInstant());
    Einzugstermine termine = new Einzugstermine(abends, 2, 3);
    assertEquals(datum("2026-12-02"), termine.getFruehesterEinzugstag());
    assertEquals(datum("2026-12-07"), termine.getSendehorizont());
    assertEquals(datum("2026-12-02"),
        termine.getEinzugstag(datum("2026-12-01")));
    assertEquals(datum("2026-12-03"),
        termine.getEinzugstag(datum("2026-12-03")));
  }
}
