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
 **********************************************************************/
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.mail.internet.AddressException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class EmailValidatorTest
{

  @ParameterizedTest
  @ValueSource(strings = { "max@example.de", "max.mustermann@verein.example.de",
      "max+info@example.de", "willi.wichtig@jverein.de", "jupp.schmitz@köln.de",
      "name@internetsite.shop", "Max Mustermann <max@example.de>",
      "Vorstand: a@example.de, b@example.de;",
      "Gruppenname: erste.adresse@example-eins.tld, zweite.adresse@example-zwei.tld;" })
  void gueltigeAdresse(String adresse)
  {
    assertDoesNotThrow(() -> EmailValidator.isValid(adresse));
  }

  @Test
  void nullWirdAbgelehnt()
  {
    AddressException e = assertThrows(AddressException.class,
        () -> EmailValidator.isValid(null));
    assertEquals("Mailadresse ist leer", e.getMessage());
  }

  @ParameterizedTest
  @CsvSource({ "max, Missing final '@domain'",
      "max@localhost, Missing final '.tld'" })
  void eigeneRegeln(String adresse, String meldung)
  {
    AddressException e = assertThrows(AddressException.class,
        () -> EmailValidator.isValid(adresse));
    assertEquals(meldung, e.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings = { "", "max@@example.de", "max @example.de", "@example.de",
      "willi wichtig@jverein.de", "willi@wichtig@jverein.de",
      "willi.wichtig.jverein.de", "willi.wichtig@jvereinde",
      "willi.wichtig.@jverein.de", "willi.wichtig",
      "Vorstand: a@example.de, b@localhost;",
      "Gruppenname: erste.adresse@example-eins.tld, zweite.adresse@example-zweitld;",
      "Gruppenname: erste.adresse@example-eins.tld, zweite.adresse;" })
  void ungueltigeAdresse(String adresse)
  {
    assertThrows(AddressException.class, () -> EmailValidator.isValid(adresse));
  }
}
