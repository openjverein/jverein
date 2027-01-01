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

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StringToolTest
{

  @ParameterizedTest
  @CsvSource({
      // Eingabe, erwartet (leeres Feld = null, '' = Leerstring)
      ", ",
      "'', ",
      "'   ', ",
      "abc, abc",
      "'  abc  ', abc",
      "'a b', 'a b'",
      "'\t abc \n', abc",
      "'\r\n', ",
      "'a\nb', 'a\nb'",
      // String.trim() does not remove non-breaking spaces
      "'\u00A0', '\u00A0'" })
  void trimToNull(String eingabe, String erwartet)
  {
    assertEquals(erwartet, StringTool.trimToNull(eingabe));
  }

  @ParameterizedTest
  @CsvSource({
      // Eingabe, erwartet (leeres Feld = null, '' = Leerstring)
      ", ''",
      "'', ''",
      "'   ', ''",
      "abc, abc",
      "'  abc  ', abc",
      "'\t abc \n', abc" })
  void trimToEmpty(String eingabe, String erwartet)
  {
    assertEquals(erwartet, StringTool.trimToEmpty(eingabe));
  }

  @ParameterizedTest
  @CsvSource({
      // Eingabe, erwartet (leeres Feld = null, '' = Leerstring)
      ", ''",
      "'', ''",
      "abc, abc",
      // no trimming, unlike trimToEmpty
      "'  abc  ', '  abc  '" })
  void toNotNullString(String eingabe, String erwartet)
  {
    assertEquals(erwartet, StringTool.toNotNullString(eingabe));
  }
}
