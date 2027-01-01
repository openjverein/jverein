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

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.control.VeranstaltungDetailControl;
import de.jost_net.JVerein.gui.dialogs.NichtMitgliedNeuDialog;
import de.jost_net.JVerein.gui.dialogs.PersonenartDialog;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.jost_net.JVerein.rmi.Teilnehmer;
import de.jost_net.JVerein.rmi.Mitglied;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.util.ApplicationException;

public class TeilnehmerMitgliedNeuAction extends DeleteAction
{
  private VeranstaltungDetailControl control;

  public TeilnehmerMitgliedNeuAction(VeranstaltungDetailControl control)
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

      Mitglied nm = Einstellungen.getDBService().createObject(Mitglied.class,
          null);
      if ((Boolean) Einstellungen.getEinstellung(Property.JURISTISCHEPERSONEN))
      {
        PersonenartDialog pad = new PersonenartDialog(
            PersonenartDialog.POSITION_CENTER);
        String pa = pad.open();
        if (pa == null)
        {
          return;
        }
        nm.setPersonenart(pa);
      }
      else
      {
        nm.setPersonenart("n");
      }
      NichtMitgliedNeuDialog dialog = new NichtMitgliedNeuDialog(
          NichtMitgliedNeuDialog.POSITION_CENTER, nm);
      if (!dialog.open())
      {
        if (dialog.getStatus() != null)
        {
          throw new Exception(dialog.getStatus());
        }
        else
        {
          Teilnehmer tln = Einstellungen.getDBService()
              .createObject(Teilnehmer.class, null);
          tln.setVeranstaltung(Long.valueOf(veranstaltung.getID()));
          tln.setMitglied(Integer.valueOf(nm.getID()));
          tln.store();
          control.refreshMitgliederList();
        }
      }
    }
    catch (OperationCanceledException oce)
    {
      throw oce;
    }
    catch (Exception ex)
    {
      throw new ApplicationException(
          "Fehler beim Erzeugen eines Nicht-Mitgliedes: " + ex.getMessage());
    }
  }
}
