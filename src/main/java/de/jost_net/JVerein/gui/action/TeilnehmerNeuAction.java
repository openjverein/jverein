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

import java.rmi.RemoteException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.control.VeranstaltungDetailControl;
import de.jost_net.JVerein.gui.view.TeilnehmerDetailView;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class TeilnehmerNeuAction implements Action
{

  private VeranstaltungDetailControl control;

  public TeilnehmerNeuAction(VeranstaltungDetailControl control)
  {
    this.control = control;
  }

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    try
    {
      Veranstaltung veranstaltung = control.getVeranstaltung();
      if (veranstaltung.isNewObject())
      {
        throw new ApplicationException(
            "Vor dem Anlegen der Teilnehmer muss die Veranstaltung gespeichert werden!");
      }
      Teilnehmer tln = Einstellungen.getDBService()
          .createObject(Teilnehmer.class, null);
      tln.setVeranstaltung(Long.valueOf(veranstaltung.getID()));
      GUI.startView(TeilnehmerDetailView.class, tln);
    }
    catch (RemoteException e)
    {
      Logger.error("Serverfehler", e);
      throw new ApplicationException("Serverfehler", e);
    }
  }
}
