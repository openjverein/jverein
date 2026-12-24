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
package de.jost_net.JVerein.gui.input;

import java.rmi.RemoteException;
import java.util.ArrayList;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.AbstractInputAuswahl;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;

public class VeranstaltungInput
{

  public Input getVeranstaltungInput(Input veranstaltungInput,
      Veranstaltung veranstaltung, int auswahl) throws RemoteException
  {
    switch (auswahl)
    {
      case AbstractInputAuswahl.ComboBox:
        // Hole alle Veranstaltungen aus Datenbank um sie später anzuzeigen.
        DBIterator<Veranstaltung> it = Einstellungen.getDBService()
            .createList(Veranstaltung.class);
        it.setOrder("order by bezeichnung");
        ArrayList<Veranstaltung> veranstaltungList = new ArrayList<>();
        while (it.hasNext())
        {
          veranstaltungList.add(it.next());
        }
        // Die erste Veranstaltung wird ausgewählt wenn nichts übergeben
        Veranstaltung selected = veranstaltung;
        if (selected == null && !veranstaltungList.isEmpty())
        {
          selected = veranstaltungList.get(0);
        }
        veranstaltungInput = new SelectInput(veranstaltungList.toArray(),
            selected);
        break;
      case AbstractInputAuswahl.SearchInput:
      default:
        veranstaltungInput = new VeranstaltungSearchInput();
        ((VeranstaltungSearchInput) veranstaltungInput)
            .setSearchString("Zum Suchen tippen");
        veranstaltungInput.setValue(veranstaltung);
    }
    return veranstaltungInput;
  }
}
