/**********************************************************************
 * 
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 * 
 **********************************************************************/
package de.jost_net.JVerein.Variable;

public enum VeranstaltungVar
{
  ART("veranstaltung_art"),
  DATUM_VON_F("veranstaltung_datum_von_f"),
  DATUM_BIS_F("veranstaltung_datum_bis_f"),
  BETRAG("veranstaltung_betrag"),
  BEZEICHNUNG("veranstaltung_bezeichnung"),
  VERANSTALTER("veranstaltung_veranstalter"),
  KOMMENTAR("veranstaltung_kommentar");

  private String name;

  VeranstaltungVar(String name)
  {
    this.name = name;
  }

  public String getName()
  {
    return name;
  }
}
