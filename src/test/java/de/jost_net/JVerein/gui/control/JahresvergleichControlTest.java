/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without
 * even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import de.jost_net.JVerein.io.JahresvergleichDaten;
import de.jost_net.JVerein.io.JahresvergleichDaten.Abschnitt;
import de.jost_net.JVerein.io.JahresvergleichDaten.Kennzahl;
import de.jost_net.JVerein.io.JahresvergleichDaten.Vergleichszeile;
import de.jost_net.JVerein.server.PseudoDBObject;

class JahresvergleichControlTest
{
  @Test
  void prozentwertIstMitTabellenschluesselAbrufbar() throws Exception
  {
    Vergleichszeile zeile = new Vergleichszeile(Abschnitt.GESAMT,
        "Gesamt", Kennzahl.EINNAHMEN, new BigDecimal("150.00"),
        new BigDecimal("100.00"));

    PseudoDBObject item = JahresvergleichControl.erstelleVorschauZeile(
        Abschnitt.GESAMT, zeile);

    assertEquals(zeile.getVeraenderungProzent(),
        item.getAttribute("veraenderungprozent"));
  }
}
