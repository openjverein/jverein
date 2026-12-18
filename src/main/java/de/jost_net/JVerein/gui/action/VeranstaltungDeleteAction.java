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

import de.jost_net.JVerein.gui.dialogs.YesNoCancelDialog;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Veranstaltung;
import de.willuhn.util.ApplicationException;

/**
 * Loeschen einer Veranstaltung.
 */
public class VeranstaltungDeleteAction extends DeleteAction
{
  // Speichert, ob eine selektierte Veranstaltung Teilnehmer hat
  private boolean mitTeilnehmer = false;

  @Override
  protected String getText(JVereinDBObject[] object)
      throws RemoteException, ApplicationException
  {
    if (object == null || object.length == 0
        || !(object[0] instanceof Veranstaltung))
    {
      throw new ApplicationException("Keine Veranstaltung ausgewählt");
    }

    // Check ob eine selektierte Veranstaltung Teilnehmer hat
    for (JVereinDBObject o : object)
    {
      if (((Veranstaltung) o).getMitglieder().length > 0)
      {
        mitTeilnehmer = true;
        break;
      }
    }

    if (!mitTeilnehmer)
    {
      return "Wollen Sie " + object.length + " Veranstaltung"
          + (object.length > 1 ? "en" : "") + " wirklich löschen?";
    }
    else
    {
      if (object.length == 1)
      {
        return "Die Veranstaltung hat bereits Teilnehmer.\n"
            + "Soll sie trotzdem gelöscht werden?";
      }
      else
      {
        return "Mindestens eine Veranstaltung hat bereits Teilnehmer.\n"
            + "Auch Veranstaltungen mit Teilnehmer löschen?";
      }
    }
  }

  @Override
  protected void doDelete(JVereinDBObject object, Integer selection)
      throws RemoteException, ApplicationException
  {
    if (!(object instanceof Veranstaltung va))
    {
      return;
    }

    if (va.getMitglieder().length > 0 && selection == YesNoCancelDialog.NO)
    {
      throw new ApplicationException(
          "Übersprungen, da Teilnehmer vorhanden sind.");
    }
    va.delete();
  }

  @Override
  protected boolean getMitNo(JVereinDBObject[] object)
  {
    return mitTeilnehmer && object.length > 1;
  }
}
