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
import de.jost_net.JVerein.rmi.Kurs;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.SelectInput;

public class KursInput
{

  public Input getKursInput(Input kursInput, Kurs kurs, int auswahl)
      throws RemoteException
  {
    switch (auswahl)
    {
      case AbstractInputAuswahl.ComboBox:
        // Hole alle LehrgäKurse aus Datenbank um sie später anzuzeigen.
        DBIterator<Kurs> it = Einstellungen.getDBService()
            .createList(Kurs.class);
        it.setOrder("order by bezeichnung");
        ArrayList<Kurs> kursList = new ArrayList<>();
        while (it.hasNext())
        {
          kursList.add(it.next());
        }
        // Der erste Kurs wird ausgewählt wenn nichts übergeben
        Kurs selectedKurs = kurs;
        if (selectedKurs == null && !kursList.isEmpty())
        {
          selectedKurs = kursList.get(0);
        }
        kursInput = new SelectInput(kursList.toArray(), selectedKurs);
        break;
      case AbstractInputAuswahl.SearchInput:
      default:
        kursInput = new KursSearchInput();
        ((KursSearchInput) kursInput).setSearchString("Zum Suchen tippen");
        kursInput.setValue(kurs);
    }
    return kursInput;
  }

}
