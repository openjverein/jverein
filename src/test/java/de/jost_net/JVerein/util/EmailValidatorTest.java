/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without
 * even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 * the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.util;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import jakarta.mail.internet.AddressException;

class EmailValidatorTest
{

  @ParameterizedTest
  @ValueSource(strings = { "max@example.de", "max.mustermann@verein.example.de",
      "max+info@example.de" })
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
  @ValueSource(strings = { "", "max@@example.de", "max @example.de",
      "@example.de" })
  void ungueltigNachMailStandard(String adresse)
  {
    assertThrows(AddressException.class, () -> EmailValidator.isValid(adresse));
  }

  @Test
  void akzeptiertAdresseMitAnzeigename()
  {
    assertDoesNotThrow(
        () -> EmailValidator.isValid("Max Mustermann <max@example.de>"));
  }

  @Test
  void akzeptiertGruppeMitGueltigenMitgliedern()
  {
    assertDoesNotThrow(() -> EmailValidator
        .isValid("Vorstand: a@example.de, b@example.de;"));
  }

  @Test
  void lehntGruppeMitUngueltigemMitgliedAb()
  {
    assertThrows(AddressException.class, () -> EmailValidator
        .isValid("Vorstand: a@example.de, b@localhost;"));
  }
}
