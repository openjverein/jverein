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
package de.jost_net.JVerein.gui.action;

import de.jost_net.JVerein.gui.view.AbrechnungslaufDetailView;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Ueberweisung;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.util.ApplicationException;

public class AbrechnungslaufDetailAction implements Action
{

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    Abrechnungslauf abrl = null;
    try
    {
      if (context instanceof Lastschrift)
      {
        Lastschrift l = (Lastschrift) context;
        abrl = l.getAbrechnungslauf();
      }
      if (context instanceof Ueberweisung)
      {
        Ueberweisung l = (Ueberweisung) context;
        abrl = l.getAbrechnungslauf();
      }
      if (abrl != null)
      {
        GUI.startView(new AbrechnungslaufDetailView(), abrl);
      }
      else
      {
        throw new ApplicationException("Kein Eintrag ausgewählt");
      }
    }
    catch (OperationCanceledException oce)
    {
      throw oce;
    }
    catch (Exception e)
    {
      throw new ApplicationException(
          "Fehler bei der Anzeige eines Abrechnungslaufes", e);
    }
  }
}
