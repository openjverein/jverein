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
package de.jost_net.JVerein;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EinstellungenTest
{

  /**
   * NODATE wird beim Laden der Klasse aus der aktuellen Uhrzeit gebaut. Mit
   * Calendar.HOUR statt Calendar.HOUR_OF_DAY kam bei einem Start am Nachmittag
   * 12:00 Uhr heraus; der Test schlägt in dem Fall nur nachmittags fehl.
   */
  @Test
  @DisplayName("NODATE ist der 1.1.1900 um Mitternacht")
  void nodateIstMitternacht()
  {
    assertEquals(LocalDateTime.of(1900, 1, 1, 0, 0), LocalDateTime
        .ofInstant(Einstellungen.NODATE.toInstant(), ZoneId.systemDefault()));
  }
}
