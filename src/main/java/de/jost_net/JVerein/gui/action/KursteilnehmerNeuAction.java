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
import de.jost_net.JVerein.gui.control.KursDetailControl;
import de.jost_net.JVerein.gui.view.KursteilnehmerDetailView;
import de.jost_net.JVerein.rmi.Kurs;
import de.jost_net.JVerein.rmi.Kursteilnehmer;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class KursteilnehmerNeuAction implements Action
{

  private KursDetailControl control;

  public KursteilnehmerNeuAction(KursDetailControl control)
  {
    this.control = control;
  }

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    try
    {
      Kurs kurs = control.getKurs();
      if (kurs.isNewObject())
      {
        throw new ApplicationException(
            "Vor dem Anlegen der Kursteilnehmer muss der Kurs gespeichert werden!");
      }
      Kursteilnehmer tln = Einstellungen.getDBService()
          .createObject(Kursteilnehmer.class, null);
      tln.setKurs(Long.valueOf(kurs.getID()));
      GUI.startView(KursteilnehmerDetailView.class, tln);
    }
    catch (RemoteException e)
    {
      Logger.error("Serverfehler", e);
      throw new ApplicationException("Serverfehler", e);
    }
  }
}
